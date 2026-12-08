package dev.alsatianconsulting.tattletale

import android.Manifest
import android.accounts.AccountManager
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.GnssStatus
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Telephony
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellIdentityNr
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId

/** Values behind a runtime permission prompt. Each reads only what its permission allows. */
@SuppressLint("MissingPermission")
object PermissionProbes {

    fun granted(c: Context, p: String) = c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun at(ms: Long) = stamp(ms)

    // ---- location ----------------------------------------------------------

    suspend fun location(c: Context): Report {
        val lm = c.getSystemService(LocationManager::class.java)
        val fine = granted(c, Manifest.permission.ACCESS_FINE_LOCATION)
        val fixes = lm.getProviders(true).mapNotNull { p ->
            runCatching { lm.getLastKnownLocation(p) }.getOrNull()?.let { l ->
                item("Last fix ($p)", "%.6f, %.6f ± %.0f m\naltitude %.0f m · speed %.1f m/s · %s".format(
                    l.latitude, l.longitude, l.accuracy, l.altitude, l.speed, at(l.time)), Infos.location)
            }
        }.ifEmpty { listOf(item("Last fix", "none kept by the system", Infos.location)) }
        val sats = mutableListOf<Item>()
        if (fine) {
            val h = Handler(Looper.getMainLooper())
            val cb = object : GnssStatus.Callback() {
                override fun onSatelliteStatusChanged(s: GnssStatus) {
                    if (sats.isNotEmpty()) return
                    val systems = mapOf(1 to "GPS", 3 to "GLONASS", 5 to "BeiDou", 6 to "Galileo", 4 to "QZSS", 7 to "NavIC", 2 to "SBAS")
                    val by = (0 until s.satelliteCount).groupBy { systems[s.getConstellationType(it)] ?: "other" }
                    by.forEach { (sys, idx) ->
                        sats += item(sys, "${idx.size} in view, ${idx.count { s.usedInFix(it) }} used · best %.0f dB-Hz".format(idx.maxOf { s.getCn0DbHz(it) }), Infos.gnss)
                    }
                }
            }
            runCatching { lm.registerGnssStatusCallback(cb, h) }
            delay(4000)
            runCatching { lm.unregisterGnssStatusCallback(cb) }
        }
        val wifi = wifiNow(c)
        val cells = cells(c)
        return Report(listOf(
            Group("Position", fixes),
            Group("Satellites", sats.ifEmpty { listOf(item("Satellites", if (fine) "none heard in 4 s (indoors?)" else "needs precise location", Infos.gnss)) }),
            Group("Wi-Fi with location", wifi, "Location unlocks the network name, the router's address and scans of nearby networks."),
            Group("Cell towers", cells),
        ), notice = if (!fine) "With approximate location only, positions are rounded to about 2 km and Wi-Fi and towers stay hidden." else null)
    }

    @Suppress("DEPRECATION")
    private fun wifiNow(c: Context): List<Item> {
        val wm = c.getSystemService(WifiManager::class.java)
        val w = wm.connectionInfo
        val out = mutableListOf(
            item("Connected network", w?.ssid, Infos.bssid),
            item("Router address (BSSID)", w?.bssid, Infos.bssid),
        )
        val scan = runCatching { wm.scanResults }.getOrDefault(emptyList())
            .sortedByDescending { it.level }
            .take(25)
            .map { item(it.SSID.ifBlank { "(hidden)" }, "${it.BSSID} · ${it.level} dBm · ${it.frequency} MHz", Infos.bssid) }
        return out + scan
    }

    private fun cells(c: Context): List<Item> {
        val tm = c.getSystemService(TelephonyManager::class.java)
        val all = runCatching { tm.allCellInfo }.getOrNull().orEmpty()
        return all.map { ci ->
            val reg = if (ci.isRegistered) "serving" else "neighbour"
            when (ci) {
                is CellInfoLte -> item("LTE ($reg)", "MCC ${ci.cellIdentity.mccString} MNC ${ci.cellIdentity.mncString} · TAC ${ci.cellIdentity.tac} · CI ${ci.cellIdentity.ci} · PCI ${ci.cellIdentity.pci} · ${ci.cellSignalStrength.dbm} dBm", Infos.cells)
                is CellInfoNr -> (ci.cellIdentity as CellIdentityNr).let { id -> item("5G NR ($reg)", "MCC ${id.mccString} MNC ${id.mncString} · TAC ${id.tac} · NCI ${id.nci} · PCI ${id.pci} · ${ci.cellSignalStrength.dbm} dBm", Infos.cells) }
                is CellInfoWcdma -> item("WCDMA ($reg)", "LAC ${ci.cellIdentity.lac} · CID ${ci.cellIdentity.cid} · ${ci.cellSignalStrength.dbm} dBm", Infos.cells)
                is CellInfoGsm -> item("GSM ($reg)", "LAC ${ci.cellIdentity.lac} · CID ${ci.cellIdentity.cid} · ${ci.cellSignalStrength.dbm} dBm", Infos.cells)
                else -> item(ci.javaClass.simpleName, ci.toString().take(160), Infos.cells)
            }
        }.ifEmpty { listOf(item("Towers", "none returned", Infos.cells)) }
    }

    // ---- nearby devices ------------------------------------------------------

    suspend fun bluetooth(c: Context): Report {
        val bt = c.getSystemService(BluetoothManager::class.java)?.adapter
            ?: return Report(emptyList(), "This phone has no Bluetooth.")
        val canConnect = Build.VERSION.SDK_INT < 31 || granted(c, Manifest.permission.BLUETOOTH_CONNECT)
        val canScan = Build.VERSION.SDK_INT < 31 || granted(c, Manifest.permission.BLUETOOTH_SCAN)
        val adapter = listOf(
            item("Bluetooth on", bt.isEnabled, Infos.btBonded),
            item("Phone's Bluetooth name", if (canConnect) runCatching { bt.name }.getOrNull() else "needs Nearby devices", Infos.deviceName),
            item("Phone's Bluetooth address", if (canConnect) runCatching { bt.address }.getOrNull() else "needs Nearby devices", Infos.mac),
        )
        val bonded = if (canConnect) runCatching { bt.bondedDevices }.getOrNull().orEmpty().map {
            item(it.name ?: "(no name)", "${it.address} · ${listOf("unknown", "classic", "LE", "dual").getOrElse(it.type) { "?" }}", Infos.btBonded)
        } else emptyList()
        val seen = linkedMapOf<String, Item>()
        if (canScan && bt.isEnabled) {
            val cb = object : ScanCallback() {
                override fun onScanResult(type: Int, r: ScanResult) {
                    val name = runCatching { r.device.name }.getOrNull() ?: r.scanRecord?.deviceName ?: "(no name)"
                    val maker = r.scanRecord?.manufacturerSpecificData?.let { m -> if (m.size() > 0) " · maker 0x%04x".format(m.keyAt(0)) else "" } ?: ""
                    seen[r.device.address] = item(name, "${r.device.address} · ${r.rssi} dBm$maker", Infos.btScan)
                }
            }
            runCatching { bt.bluetoothLeScanner?.startScan(cb) }
            delay(6000)
            runCatching { bt.bluetoothLeScanner?.stopScan(cb) }
        }
        return Report(listOf(
            Group("This phone", adapter),
            Group("Paired (${bonded.size})", bonded.ifEmpty { listOf(item("Paired devices", if (canConnect) "none" else "needs Nearby devices", Infos.btBonded)) }),
            Group("Nearby, 6 s scan (${seen.size})", seen.values.toList().ifEmpty { listOf(item("Nearby", if (canScan) "none heard" else "needs Nearby devices", Infos.btScan)) }),
        ))
    }

    // ---- phone -----------------------------------------------------------------

    fun phone(c: Context): Report {
        val tm = c.getSystemService(TelephonyManager::class.java)
        val sm = c.getSystemService(SubscriptionManager::class.java)
        val nets = mapOf(13 to "LTE", 20 to "5G NR", 3 to "UMTS", 15 to "HSPA+", 1 to "GPRS", 2 to "EDGE", 0 to "unknown", 18 to "IWLAN (Wi-Fi calling)")
        val radio = listOf(
            item("Data network", runCatching { nets[tm.dataNetworkType] ?: "${tm.dataNetworkType}" }.getOrElse { "refused" }, Infos.carrier),
            item("Voice network", runCatching { nets[tm.voiceNetworkType] ?: "${tm.voiceNetworkType}" }.getOrElse { "refused" }, Infos.carrier),
            item("IMEI", runCatching { tm.imei }.fold({ it }, { "refused (Android 10 and later)" }), Infos.serial),
            item("SIM serial (ICCID)", runCatching { tm.simSerialNumber }.fold({ it }, { "refused (Android 10 and later)" }), Infos.serial),
            item("Subscriber ID (IMSI)", runCatching { tm.subscriberId }.fold({ it }, { "refused (Android 10 and later)" }), Infos.serial),
            item("Voicemail number", runCatching { tm.voiceMailNumber }.getOrElse { "refused" }, Infos.phoneState),
        )
        val subs = runCatching { sm.activeSubscriptionInfoList }.getOrNull().orEmpty().map { s ->
            val number = runCatching {
                if (Build.VERSION.SDK_INT >= 33) sm.getPhoneNumber(s.subscriptionId) else @Suppress("DEPRECATION") s.number
            }.getOrElse { "needs Phone numbers" }
            Group("SIM ${s.simSlotIndex + 1}: ${s.displayName}", listOf(
                item("Carrier", s.carrierName, Infos.carrier),
                item("Phone number", number, Infos.phoneState),
                item("Country", s.countryIso, Infos.carrier),
                item("MCC/MNC", "${s.mccString}/${s.mncString}", Infos.carrier),
                item("eSIM", s.isEmbedded, Infos.phoneState),
                item("Subscription ID", s.subscriptionId, Infos.phoneState),
                item("Card ID", s.cardId, Infos.phoneState),
            ))
        }
        return Report(listOf(Group("Radio", radio)) + subs.ifEmpty { listOf(Group("SIMs", listOf(item("Subscriptions", "none, or refused", Infos.phoneState)))) })
    }

    // ---- personal data -------------------------------------------------------

    fun contacts(c: Context): Report {
        val r = c.contentResolver
        val total = r.query(ContactsContract.Contacts.CONTENT_URI, arrayOf(ContactsContract.Contacts._ID), null, null, null)?.use { it.count } ?: 0
        val starred = r.query(ContactsContract.Contacts.CONTENT_URI, arrayOf(ContactsContract.Contacts._ID), "${ContactsContract.Contacts.STARRED}=1", null, null)?.use { it.count } ?: 0
        val accounts = r.query(ContactsContract.RawContacts.CONTENT_URI, arrayOf(ContactsContract.RawContacts.ACCOUNT_TYPE, ContactsContract.RawContacts.ACCOUNT_NAME), null, null, null)?.use { cur ->
            val m = sortedMapOf<String, Int>()
            while (cur.moveToNext()) {
                val k = "${cur.getString(1) ?: "on the phone"} (${cur.getString(0) ?: "local"})"
                m[k] = (m[k] ?: 0) + 1
            }
            m.map { (k, n) -> item(k, "$n contacts", Infos.accounts) }
        }.orEmpty()
        val recent = r.query(ContactsContract.Contacts.CONTENT_URI, arrayOf(ContactsContract.Contacts.DISPLAY_NAME, ContactsContract.Contacts.CONTACT_LAST_UPDATED_TIMESTAMP), null, null,
            "${ContactsContract.Contacts.CONTACT_LAST_UPDATED_TIMESTAMP} DESC LIMIT 5")?.use { cur ->
            buildList { while (cur.moveToNext()) add(item(cur.getString(0) ?: "(no name)", "changed ${at(cur.getLong(1))}", Infos.contacts)) }
        }.orEmpty()
        return Report(listOf(
            Group("Counts", listOf(item("Contacts", total, Infos.contacts), item("Favourites", starred, Infos.contacts))),
            Group("Synced to", accounts, "The accounts contacts sync to are usually email addresses."),
            Group("Most recently changed", recent, "An app reads every name, number and email; five are shown."),
        ))
    }

    fun calendar(c: Context): Report {
        val r = c.contentResolver
        val cals = r.query(CalendarContract.Calendars.CONTENT_URI, arrayOf(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.ACCOUNT_TYPE), null, null, null)?.use { cur ->
            buildList { while (cur.moveToNext()) add(item(cur.getString(0) ?: "(no name)", "${cur.getString(1)} · ${cur.getString(2)}", Infos.calendar)) }
        }.orEmpty()
        val now = System.currentTimeMillis()
        val events = r.query(CalendarContract.Events.CONTENT_URI, arrayOf(CalendarContract.Events._ID), null, null, null)?.use { it.count } ?: 0
        val next = r.query(CalendarContract.Events.CONTENT_URI, arrayOf(CalendarContract.Events.TITLE, CalendarContract.Events.DTSTART, CalendarContract.Events.EVENT_LOCATION),
            "${CalendarContract.Events.DTSTART} > ?", arrayOf("$now"), "${CalendarContract.Events.DTSTART} ASC LIMIT 3")?.use { cur ->
            buildList { while (cur.moveToNext()) add(item(cur.getString(0) ?: "(no title)", at(cur.getLong(1)) + (cur.getString(2)?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), Infos.calendar)) }
        }.orEmpty()
        return Report(listOf(
            Group("Calendars (${cals.size})", cals),
            Group("Events", listOf(item("Events on the phone", events, Infos.calendar)) + next, "The next three are shown."),
        ))
    }

    fun media(c: Context): Report {
        val r = c.contentResolver
        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val cols = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DATE_TAKEN)
        var oldest = Long.MAX_VALUE
        var newest = 0L
        val ids = mutableListOf<Long>()
        val count = r.query(uri, cols, null, null, "${MediaStore.Images.Media.DATE_TAKEN} DESC")?.use { cur ->
            while (cur.moveToNext()) {
                val t = cur.getLong(1)
                if (t > 0) { oldest = minOf(oldest, t); newest = maxOf(newest, t) }
                if (ids.size < 200) ids += cur.getLong(0)
            }
            cur.count
        } ?: 0
        val videos = r.query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Video.Media._ID), null, null, null)?.use { it.count } ?: 0
        val withLocation = granted(c, Manifest.permission.ACCESS_MEDIA_LOCATION)
        val cameras = sortedMapOf<String, Int>()
        val places = mutableListOf<Item>()
        for (id in ids) {
            var u = android.content.ContentUris.withAppendedId(uri, id)
            if (withLocation) u = MediaStore.setRequireOriginal(u)
            runCatching {
                r.openInputStream(u)?.use { s ->
                    val e = ExifInterface(s)
                    val cam = listOfNotNull(e.getAttribute(ExifInterface.TAG_MAKE), e.getAttribute(ExifInterface.TAG_MODEL)).joinToString(" ")
                    if (cam.isNotBlank()) cameras[cam] = (cameras[cam] ?: 0) + 1
                    e.latLong?.let { ll ->
                        if (places.size < 10) places += item(e.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: "photo $id", "%.5f, %.5f".format(ll[0], ll[1]), Infos.media)
                    }
                }
            }
        }
        val summary = listOf(
            item("Photos", count, Infos.media),
            item("Videos", videos, Infos.media),
            item("Oldest", if (oldest < Long.MAX_VALUE) at(oldest) else null, Infos.media),
            item("Newest", if (newest > 0) at(newest) else null, Infos.media),
        )
        return Report(listOf(
            Group("Library", summary),
            Group("Taken with (newest ${ids.size})", cameras.map { (k, n) -> item(k, "$n photos", Infos.media) }, "Photos from other phones reveal devices you have owned."),
            Group("Where (newest ${ids.size})", places.ifEmpty { listOf(item("Locations", if (withLocation) "none in the newest photos" else "needs media location", Infos.media)) }),
        ))
    }

    fun callsAndMessages(c: Context): Report {
        val r = c.contentResolver
        val calls = if (granted(c, Manifest.permission.READ_CALL_LOG)) r.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.DATE), null, null, "${CallLog.Calls.DATE} ASC")?.use { cur ->
            val n = cur.count
            val first = if (cur.moveToFirst()) at(cur.getLong(0)) else null
            listOf(item("Calls", n, Infos.callLog), item("Since", first, Infos.callLog))
        }.orEmpty() else listOf(item("Calls", "needs Call logs", Infos.callLog))
        val sms = if (granted(c, Manifest.permission.READ_SMS)) r.query(Telephony.Sms.CONTENT_URI, arrayOf(Telephony.Sms.DATE, Telephony.Sms.ADDRESS), null, null, "${Telephony.Sms.DATE} ASC")?.use { cur ->
            val people = mutableSetOf<String>()
            var first: String? = null
            while (cur.moveToNext()) { if (first == null) first = at(cur.getLong(0)); cur.getString(1)?.let { people += it } }
            listOf(item("Messages", cur.count, Infos.callLog), item("With", "${people.size} numbers", Infos.callLog), item("Since", first, Infos.callLog))
        }.orEmpty() else listOf(item("Messages", "needs SMS", Infos.callLog))
        return Report(listOf(Group("Call log", calls), Group("Text messages", sms)),
            "Play allows these only for default dialer and messaging apps; any sideloaded app can ask.")
    }

    suspend fun activity(c: Context): Report {
        val sm = c.getSystemService(SensorManager::class.java)
        val steps = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        var value: Float? = null
        if (steps != null && granted(c, Manifest.permission.ACTIVITY_RECOGNITION)) {
            val l = object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) { value = e.values[0] }
                override fun onAccuracyChanged(s: Sensor?, a: Int) {}
            }
            sm.registerListener(l, steps, SensorManager.SENSOR_DELAY_NORMAL)
            delay(2500)
            sm.unregisterListener(l)
        }
        return Report(listOf(Group("Activity", listOf(
            item("Step counter", steps?.name ?: "none", Infos.sensors),
            item("Steps since the phone started", value?.toLong() ?: if (steps == null) "no sensor" else "no reading in 2.5 s", Infos.activity),
        ))))
    }

    fun accounts(c: Context): Report {
        val am = AccountManager.get(c)
        val list = am.accounts.map { item(it.name, it.type, Infos.accounts) }
        val types = am.authenticatorTypes.map { item(it.type, it.packageName, Infos.accounts) }
        return Report(listOf(
            Group("Accounts this app can see (${list.size})", list.ifEmpty { listOf(item("Accounts", "none visible", Infos.accounts)) }),
            Group("Account types on the phone (${types.size})", types, "Readable by any app: which services you have accounts with."),
        ))
    }
}
