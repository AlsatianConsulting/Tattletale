package dev.alsatianconsulting.tattletale

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaDrm
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.opengl.EGL14
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.Settings
import android.telephony.TelephonyManager
import android.text.format.DateFormat
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import java.io.File
import java.net.NetworkInterface
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/** The values an app reads with no permission and no prompt. */
object PassiveProbes {

    fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
    fun sha256(text: String) = hex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray())).take(16)
    private fun at(ms: Long) = stamp(ms)

    @SuppressLint("HardwareIds")
    fun identity(c: Context): Report {
        val ids = mutableListOf(
            item("Android ID (SSAID)", Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID), Infos.androidId),
            item("Advertising ID", AdId.read(c), Infos.adId),
        )
        ids += drm()
        val refused = listOf(
            item("Serial number", runCatching { Build.getSerial() }.fold({ it }, { "refused: ${it.javaClass.simpleName}" }), Infos.serial),
            item("IMEI", runCatching {
                (c.getSystemService(TelephonyManager::class.java)).imei
            }.fold({ it ?: "none" }, { "refused: ${it.javaClass.simpleName}" }), Infos.serial),
        )
        val model = listOf(
            item("Manufacturer", Build.MANUFACTURER, Infos.buildModel),
            item("Brand", Build.BRAND, Infos.buildModel),
            item("Model", Build.MODEL, Infos.buildModel),
            item("Device codename", Build.DEVICE, Infos.buildModel),
            item("Product", Build.PRODUCT, Infos.buildModel),
            item("Hardware", Build.HARDWARE, Infos.buildModel),
            item("Board", Build.BOARD, Infos.buildModel),
            item("Chip", if (Build.VERSION.SDK_INT >= 31) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}" else null, Infos.buildModel),
            item("Phone name", Settings.Global.getString(c.contentResolver, Settings.Global.DEVICE_NAME), Infos.deviceName),
        )
        return Report(listOf(
            Group("Identifiers", ids, "Values that stay with this phone or this app."),
            Group("Refused to apps", refused, "Android withholds these from ordinary apps since Android 10."),
            Group("Model", model),
        ))
    }

    private fun drm(): List<Item> {
        val widevine = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)
        return runCatching {
            val d = MediaDrm(widevine)
            try {
                listOf(
                    item("Widevine device ID", hex(d.getPropertyByteArray(MediaDrm.PROPERTY_DEVICE_UNIQUE_ID)), Infos.drmId),
                    item("Widevine security level", d.getPropertyString("securityLevel"), Infos.buildModel),
                    item("Widevine version", d.getPropertyString(MediaDrm.PROPERTY_VERSION), Infos.buildModel),
                )
            } finally {
                d.close()
            }
        }.getOrElse { listOf(item("Widevine device ID", "unavailable: ${it.javaClass.simpleName}", Infos.drmId)) }
    }

    fun system(c: Context): Report {
        val r = c.contentResolver
        val up = SystemClock.elapsedRealtime()
        val build = listOf(
            item("Android version", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", Infos.buildFingerprint),
            item("Security patch", Build.VERSION.SECURITY_PATCH, Infos.buildFingerprint),
            item("Build fingerprint", Build.FINGERPRINT, Infos.buildFingerprint),
            item("Build ID", Build.ID, Infos.buildFingerprint),
            item("Built", at(Build.TIME), Infos.buildFingerprint),
            item("Build type and tags", "${Build.TYPE} / ${Build.TAGS}", Infos.buildFingerprint),
            item("Bootloader", Build.BOOTLOADER, Infos.buildFingerprint),
            item("Baseband", Build.getRadioVersion(), Infos.buildFingerprint),
            item("Kernel", runCatching { File("/proc/version").readText().trim() }.getOrNull()
                ?: System.getProperty("os.version")?.let { "$it (release only: /proc/version is refused)" }, Infos.kernel),
            item("Java VM", System.getProperty("java.vm.version"), Infos.buildFingerprint),
        )
        val boot = listOf(
            item("Last started", at(bootTime()), Infos.bootTime),
            item("Up for", "%d d %02d:%02d".format(up / 86_400_000, up / 3_600_000 % 24, up / 60_000 % 60), Infos.bootTime),
            item("Times started", Settings.Global.getString(r, Settings.Global.BOOT_COUNT), Infos.bootCount),
        )
        val settings = listOf(
            item("Developer options", Settings.Global.getString(r, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED) ?: "0", Infos.devSettings),
            item("USB debugging", Settings.Global.getString(r, Settings.Global.ADB_ENABLED) ?: "0", Infos.devSettings),
            item("Wireless debugging", Settings.Global.getString(r, "adb_wifi_enabled") ?: "0", Infos.devSettings),
            item("Stay awake while charging", Settings.Global.getString(r, Settings.Global.STAY_ON_WHILE_PLUGGED_IN), Infos.devSettings),
            item("Automatic time", Settings.Global.getString(r, Settings.Global.AUTO_TIME), Infos.locale),
            item("Location mode", runCatching { Settings.Secure.getInt(r, Settings.Secure.LOCATION_MODE) }.getOrNull()?.let {
                mapOf(0 to "off", 3 to "on").getOrElse(it) { "mode $it" }
            }, Infos.devSettings),
            item("Airplane mode", Settings.Global.getString(r, Settings.Global.AIRPLANE_MODE_ON), Infos.volume),
        )
        return Report(listOf(Group("Build", build), Group("Since it started", boot), Group("Settings any app can read", settings)))
    }

    /** When the phone started, to the second: what every app computes alike. */
    fun bootTime(): Long = Math.round((System.currentTimeMillis() - SystemClock.elapsedRealtime()) / 1000.0) * 1000

    fun battery(c: Context): Report {
        val s = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = c.getSystemService(BatteryManager::class.java)
        val pm = c.getSystemService(PowerManager::class.java)
        fun extra(k: String) = s?.getIntExtra(k, -1)?.takeIf { it >= 0 }
        val status = mapOf(2 to "charging", 3 to "discharging", 4 to "not charging", 5 to "full")
        val plugged = mapOf(0 to "unplugged", 1 to "AC", 2 to "USB", 4 to "wireless", 8 to "dock")
        val health = mapOf(2 to "good", 3 to "overheat", 4 to "dead", 5 to "over voltage", 7 to "cold")
        val items = listOf(
            item("Level", extra(BatteryManager.EXTRA_LEVEL)?.let { "$it%" }, Infos.battery),
            item("Charge", bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER).takeIf { it > 0 }?.let { "$it µAh" }, Infos.battery),
            item("Current now", bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW).let { "$it µA" }, Infos.battery),
            item("Status", extra(BatteryManager.EXTRA_STATUS)?.let { status[it] ?: "$it" }, Infos.battery),
            item("Plugged into", extra(BatteryManager.EXTRA_PLUGGED)?.let { plugged[it] ?: "$it" }, Infos.battery),
            item("Health", extra(BatteryManager.EXTRA_HEALTH)?.let { health[it] ?: "$it" }, Infos.battery),
            item("Temperature", extra(BatteryManager.EXTRA_TEMPERATURE)?.let { "%.1f °C".format(it / 10.0) }, Infos.battery),
            item("Voltage", extra(BatteryManager.EXTRA_VOLTAGE)?.let { "$it mV" }, Infos.battery),
            item("Technology", s?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY), Infos.battery),
            item("Charge cycles", if (Build.VERSION.SDK_INT >= 34) extra(BatteryManager.EXTRA_CYCLE_COUNT) else "Android 14 and later", Infos.battery),
            item("Battery saver", pm.isPowerSaveMode, Infos.volume),
            item("Thermal state", pm.currentThermalStatus.let { listOf("none", "light", "moderate", "severe", "critical", "emergency", "shutdown").getOrElse(it) { "$it" } }, Infos.volume),
        )
        return Report(listOf(Group("Battery", items)))
    }

    fun storage(c: Context): Report {
        val data = StatFs(Environment.getDataDirectory().path)
        val sm = c.getSystemService(StorageManager::class.java)
        val vols = sm.storageVolumes.map { v ->
            item(v.getDescription(c), listOfNotNull(
                if (v.isPrimary) "primary" else null,
                if (v.isRemovable) "removable" else "built in",
                v.state,
                v.uuid?.let { "ID $it" },
            ).joinToString(" · "), Infos.volumes)
        }
        val space = listOf(
            item("Capacity", "%,d bytes".format(data.totalBytes), Infos.storageTotal),
            item("Free", "%,d bytes".format(data.availableBytes), Infos.storageTotal),
        )
        return Report(listOf(Group("Internal storage", space), Group("Volumes", vols)))
    }

    @Suppress("DEPRECATION")
    fun display(c: Context): Report {
        val wm = c.getSystemService(WindowManager::class.java)
        val d = wm.defaultDisplay
        val m = c.resources.displayMetrics
        val bounds = wm.maximumWindowMetrics.bounds
        val r = c.contentResolver
        val hdr = d.hdrCapabilities?.supportedHdrTypes?.joinToString { listOf("", "Dolby Vision", "HDR10", "HLG", "HDR10+").getOrElse(it) { "$it" } }
        val items = listOf(
            item("Resolution", "${bounds.width()} × ${bounds.height()}", Infos.display),
            item("Density", "${m.densityDpi} dpi (${m.xdpi.toInt()} × ${m.ydpi.toInt()} physical)", Infos.display),
            item("Refresh rates", d.supportedModes.map { "%.0f".format(it.refreshRate) }.distinct().joinToString(" / ") + " Hz", Infos.display),
            item("HDR", hdr?.ifBlank { null } ?: "none", Infos.display),
            item("Cutout", d.cutout?.boundingRects?.joinToString { it.toShortString() } ?: "none", Infos.display),
            item("Font scale", c.resources.configuration.fontScale, Infos.accessibility),
            item("Dark mode", (c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES, Infos.display),
            item("Brightness", Settings.System.getString(r, Settings.System.SCREEN_BRIGHTNESS), Infos.display),
            item("Adaptive brightness", Settings.System.getString(r, Settings.System.SCREEN_BRIGHTNESS_MODE), Infos.display),
            item("Screen timeout", Settings.System.getString(r, Settings.System.SCREEN_OFF_TIMEOUT)?.let { "${it.toLong() / 1000} s" }, Infos.display),
        )
        return Report(listOf(Group("Display", items)))
    }

    fun audio(c: Context): Report {
        val am = c.getSystemService(AudioManager::class.java)
        fun type(t: Int) = mapOf(
            1 to "earpiece", 2 to "speaker", 3 to "wired headset", 4 to "wired headphones", 7 to "Bluetooth call",
            8 to "Bluetooth audio", 11 to "USB device", 15 to "built-in mic", 22 to "USB headset", 26 to "Bluetooth LE headset",
            27 to "Bluetooth LE speaker", 30 to "Bluetooth LE broadcast", 18 to "telephony",
            24 to "speaker (safe)", 9 to "HDMI", 13 to "dock", 5 to "line out", 25 to "remote submix", 20 to "IP",
        )[t] ?: "type $t"
        val devices = am.getDevices(AudioManager.GET_DEVICES_ALL).map {
            item("${if (it.isSource) "In" else "Out"}: ${type(it.type)}", it.productName.toString() +
                (it.address.takeIf { a -> a.isNotBlank() }?.let { a -> " · $a" } ?: ""), Infos.audioDevices)
        }
        val ringer = listOf("silent", "vibrate", "normal").getOrElse(am.ringerMode) { "${am.ringerMode}" }
        val levels = listOf(
            item("Ringer", ringer, Infos.volume),
            item("Media volume", "${am.getStreamVolume(AudioManager.STREAM_MUSIC)} / ${am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}", Infos.volume),
            item("Ring volume", "${am.getStreamVolume(AudioManager.STREAM_RING)} / ${am.getStreamMaxVolume(AudioManager.STREAM_RING)}", Infos.volume),
            item("Music playing", am.isMusicActive, Infos.volume),
            item("Headphones connected", am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
                it.type in setOf(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
            }, Infos.audioDevices),
        )
        return Report(listOf(Group("Devices", devices, "Connected headphones and cars show by name, with no Bluetooth permission."), Group("Levels", levels)))
    }

    fun locale(c: Context): Report {
        val cfg = c.resources.configuration
        val tz = TimeZone.getDefault()
        val items = listOf(
            item("Languages", (0 until cfg.locales.size()).joinToString { cfg.locales[it].toLanguageTag() }, Infos.locale),
            item("Region", Locale.getDefault().country, Infos.locale),
            item("Time zone", "${tz.id} (UTC${"%+.1f".format(tz.rawOffset / 3_600_000.0)})", Infos.locale),
            item("24-hour clock", DateFormat.is24HourFormat(c), Infos.locale),
            item("Measurement", if (Locale.getDefault().country in setOf("US", "LR", "MM")) "imperial" else "metric", Infos.locale),
        )
        return Report(listOf(Group("Language and region", items)))
    }

    fun keyboards(c: Context): Report {
        val imm = c.getSystemService(InputMethodManager::class.java)
        val pm = c.packageManager
        val default = Settings.Secure.getString(c.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        val enabled = imm.enabledInputMethodList.map { im ->
            val langs = imm.getEnabledInputMethodSubtypeList(im, true).mapNotNull { it.languageTag.ifBlank { null } }.distinct()
            item(im.loadLabel(pm).toString(), im.packageName + (if (langs.isNotEmpty()) " · " + langs.joinToString() else ""), Infos.keyboards)
        }
        val installed = imm.inputMethodList.map { item(it.loadLabel(pm).toString(), it.packageName, Infos.keyboards) }
        return Report(listOf(
            Group("Enabled", enabled + item("Default", default, Infos.keyboards)),
            Group("Installed", installed),
        ))
    }

    fun accessibility(c: Context): Report {
        val am = c.getSystemService(AccessibilityManager::class.java)
        val r = c.contentResolver
        val services = am.getEnabledAccessibilityServiceList(-1).map {
            item(it.resolveInfo.loadLabel(c.packageManager).toString(), it.id, Infos.accessibility)
        }.ifEmpty { listOf(item("Services on", "none", Infos.accessibility)) }
        val flags = listOf(
            item("Touch exploration (TalkBack)", am.isTouchExplorationEnabled, Infos.accessibility),
            item("Font scale", c.resources.configuration.fontScale, Infos.accessibility),
            item("Bold text", if (Build.VERSION.SDK_INT >= 31) c.resources.configuration.fontWeightAdjustment else "—", Infos.accessibility),
            item("Animations", Settings.Global.getString(r, Settings.Global.ANIMATOR_DURATION_SCALE) ?: "1", Infos.accessibility),
            item("High-contrast text", Settings.Secure.getString(r, "high_text_contrast_enabled") ?: "0", Infos.accessibility),
            item("Colour inversion", Settings.Secure.getString(r, "accessibility_display_inversion_enabled") ?: "0", Infos.accessibility),
        )
        return Report(listOf(Group("Services turned on", services), Group("Settings", flags)))
    }

    fun sensors(c: Context): Report {
        val sm = c.getSystemService(SensorManager::class.java)
        val list = sm.getSensorList(Sensor.TYPE_ALL).map {
            item(it.name, "${it.vendor} · res ${it.resolution} · max ${it.maximumRange} · ${it.power} mA", Infos.sensors)
        }
        return Report(listOf(Group("Sensors (${list.size})", list, "Live readings are on the Motion screen.")))
    }

    fun cameras(c: Context): Report {
        val cm = c.getSystemService(CameraManager::class.java)
        val groups = cm.cameraIdList.map { id ->
            val ch = cm.getCameraCharacteristics(id)
            val facing = when (ch.get(CameraCharacteristics.LENS_FACING)) { 0 -> "front"; 1 -> "back"; 2 -> "external"; else -> "?" }
            val px = ch.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
            val size = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
            val focal = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.joinToString { "%.2f".format(it) }
            Group("Camera $id ($facing)", listOf(
                item("Pixels", px?.let { "${it.width} × ${it.height} (%.1f MP)".format(it.width * it.height / 1e6) }, Infos.camera),
                item("Sensor size", size?.let { "%.2f × %.2f mm".format(it.width, it.height) }, Infos.camera),
                item("Focal lengths", focal?.let { "$it mm" }, Infos.camera),
                item("Flash", ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE), Infos.camera),
                item("Hardware level", ch.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL), Infos.camera),
            ))
        }
        return Report(groups, "Android lets any app list the cameras and their specs. Only opening one needs permission.")
    }

    fun graphics(c: Context): Report {
        val gl = runCatching { glStrings() }.getOrElse { listOf(item("OpenGL", "unavailable: ${it.message}", Infos.gpu)) }
        val feats = c.packageManager.systemAvailableFeatures.mapNotNull { it.name }.sorted()
        return Report(listOf(
            Group("GPU", gl),
            Group("System features (${feats.size})", listOf(item("Feature list", feats.joinToString("\n"), Infos.features),
                item("Feature list hash", sha256(feats.joinToString()), Infos.features))),
        ))
    }

    private fun glStrings(): List<Item> {
        val dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val v = IntArray(2)
        EGL14.eglInitialize(dpy, v, 0, v, 1)
        val cfgs = arrayOfNulls<android.opengl.EGLConfig>(1)
        val n = IntArray(1)
        EGL14.eglChooseConfig(dpy, intArrayOf(EGL14.EGL_RENDERABLE_TYPE, 4, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE), 0, cfgs, 0, 1, n, 0)
        val ctx = EGL14.eglCreateContext(dpy, cfgs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(0x3098, 2, EGL14.EGL_NONE), 0)
        val surf = EGL14.eglCreatePbufferSurface(dpy, cfgs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        EGL14.eglMakeCurrent(dpy, surf, surf, ctx)
        val out = listOf(
            item("Renderer", GLES20.glGetString(GLES20.GL_RENDERER), Infos.gpu),
            item("Vendor", GLES20.glGetString(GLES20.GL_VENDOR), Infos.gpu),
            item("Version", GLES20.glGetString(GLES20.GL_VERSION), Infos.gpu),
            item("Extensions", GLES20.glGetString(GLES20.GL_EXTENSIONS)?.split(' ')?.size?.let { "$it" }, Infos.gpu),
        )
        EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(dpy, surf)
        EGL14.eglDestroyContext(dpy, ctx)
        EGL14.eglTerminate(dpy)
        return out
    }

    fun fonts(c: Context): Report {
        val sys = File("/system/fonts").list()?.sorted().orEmpty()
        val product = File("/product/fonts").list()?.sorted().orEmpty()
        return Report(listOf(Group("Fonts", listOf(
            item("System fonts", "${sys.size}", Infos.fonts),
            item("Product fonts", "${product.size}", Infos.fonts),
            item("Font list hash", sha256((sys + product).joinToString()), Infos.fonts),
            item("Font files", (sys + product).joinToString("\n"), Infos.fonts),
        ))))
    }

    @SuppressLint("MissingPermission")
    fun network(c: Context): Report {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        val net = cm.activeNetwork
        val caps = net?.let { cm.getNetworkCapabilities(it) }
        val link = net?.let { cm.getLinkProperties(it) }
        val transports = listOfNotNull(
            caps?.takeIf { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) }?.let { "Wi-Fi" },
            caps?.takeIf { it.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) }?.let { "mobile" },
            caps?.takeIf { it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) }?.let { "VPN" },
            caps?.takeIf { it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) }?.let { "Ethernet" },
        )
        val active = listOf(
            item("Connected by", transports.joinToString().ifBlank { "nothing" }, Infos.vpn),
            item("VPN up", cm.allNetworks.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }, Infos.vpn),
            item("Metered", cm.isActiveNetworkMetered, Infos.vpn),
            item("DNS servers", link?.dnsServers?.joinToString { it.hostAddress ?: "" }, Infos.vpn),
            item("Private DNS", if (link?.isPrivateDnsActive == true) link.privateDnsServerName ?: "automatic" else "off", Infos.vpn),
            item("Search domains", link?.domains, Infos.vpn),
            item("Proxy", link?.httpProxy?.toString() ?: "none", Infos.vpn),
            item("Downlink estimate", caps?.linkDownstreamBandwidthKbps?.let { "$it kbps" }, Infos.wifiPassive),
        )
        val ifaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList().orEmpty() }.getOrDefault(emptyList())
            .filter { it.isUp && !it.isLoopback }
            .map { ni ->
                val addrs = ni.interfaceAddresses.joinToString("\n") { "${it.address.hostAddress}/${it.networkPrefixLength}" }
                val mac = runCatching { ni.hardwareAddress }.getOrNull()?.joinToString(":") { "%02x".format(it) } ?: "refused"
                item(ni.name, "$addrs\nMAC: $mac", Infos.ip)
            }
        val wm = c.getSystemService(WifiManager::class.java)
        @Suppress("DEPRECATION") val w = wm.connectionInfo
        val wifi = listOf(
            item("Network name", w?.ssid, Infos.bssid),
            item("Router address (BSSID)", w?.bssid, Infos.bssid),
            item("Signal", w?.rssi?.let { "$it dBm" }, Infos.wifiPassive),
            item("Link speed", w?.linkSpeed?.let { "$it Mbps" }, Infos.wifiPassive),
            item("Frequency", w?.frequency?.let { "$it MHz" }, Infos.wifiPassive),
            item("Wi-Fi MAC", w?.macAddress, Infos.mac),
        )
        return Report(listOf(
            Group("Active network", active),
            Group("Interfaces and addresses", ifaces, "MAC addresses are withheld; addresses are not."),
            Group("Wi-Fi", wifi, "Without location the name and router are hidden: Android returns <unknown ssid> and 02:00:00:00:00:00."),
        ))
    }

    fun telephony(c: Context): Report {
        val tm = c.getSystemService(TelephonyManager::class.java)
        val phoneType = listOf("none", "GSM", "CDMA", "SIP").getOrElse(tm.phoneType) { "${tm.phoneType}" }
        val simState = listOf("unknown", "absent", "PIN required", "PUK required", "network locked", "ready", "not ready", "disabled", "card IO error", "restricted").getOrElse(tm.simState) { "${tm.simState}" }
        val items = listOf(
            item("Carrier (SIM)", tm.simOperatorName, Infos.carrier),
            item("SIM MCC/MNC", tm.simOperator, Infos.carrier),
            item("SIM country", tm.simCountryIso, Infos.carrier),
            item("Network", tm.networkOperatorName, Infos.carrier),
            item("Network MCC/MNC", tm.networkOperator, Infos.carrier),
            item("Network country", tm.networkCountryIso, Infos.carrier),
            item("Roaming", tm.isNetworkRoaming, Infos.carrier),
            item("SIM state", simState, Infos.carrier),
            item("Phone type", phoneType, Infos.buildModel),
            item("SIM slots", tm.activeModemCount, Infos.buildModel),
            item("Data enabled", runCatching { tm.isDataEnabled }.getOrNull(), Infos.volume),
        )
        return Report(listOf(Group("Mobile network", items, "The network type, the phone number and the subscriptions need the Phone permission.")))
    }

    fun ownInstall(c: Context): Report {
        val pm = c.packageManager
        val p = pm.getPackageInfo(c.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
        val src = runCatching { pm.getInstallSourceInfo(c.packageName) }.getOrNull()
        val signer = p.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        val items = listOf(
            item("Package", p.packageName, Infos.ownInstall),
            item("Version", "${p.versionName} (${p.longVersionCode})", Infos.ownInstall),
            item("First installed", at(p.firstInstallTime), Infos.ownInstall),
            item("Last updated", at(p.lastUpdateTime), Infos.ownInstall),
            item("Installed by", src?.installingPackageName ?: "unknown (sideloaded or adb)", Infos.ownInstall),
            item("Initiated by", src?.initiatingPackageName, Infos.ownInstall),
            item("Signing certificate SHA-256", signer?.let { hex(MessageDigest.getInstance("SHA-256").digest(it)) }, Infos.ownInstall),
            item("Target SDK", c.applicationInfo.targetSdkVersion, Infos.ownInstall),
        )
        return Report(listOf(Group("This install", items)))
    }
}
