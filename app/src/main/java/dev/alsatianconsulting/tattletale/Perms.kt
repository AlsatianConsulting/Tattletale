package dev.alsatianconsulting.tattletale

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import dev.alsatianconsulting.tattletale.Tracking.Fingerprint
import dev.alsatianconsulting.tattletale.Tracking.Identifier
import dev.alsatianconsulting.tattletale.Tracking.Low
import dev.alsatianconsulting.tattletale.Tracking.Personal

/**
 * Every permission this phone defines, read from Android itself, grouped the
 * way Android grants them, with what each lets an app do once granted, and
 * which installed apps ask for it and hold it.
 *
 * The explanations for the permissions people meet are written here; every
 * other permission is shown with the description Android itself gives.
 */
object Perms {

    /** A group of permissions and what granting it means. */
    data class PermGroup(
        val id: String,
        val title: String,
        val subtitle: String,
        /** How an app gets these. */
        val how: String,
        /** What an app can do once granted, point by point. */
        val grants: List<Pair<String, String>>,
        /** The permissions, with a line each on what it allows. */
        val members: List<Pair<String, String>>,
        val tracking: Tracking,
        val trackingWhy: String,
        val resets: String = REVOKE_RUNTIME,
    )

    private const val REVOKE_RUNTIME = "Revoking it in Settings › Apps › (app) › Permissions. Android also takes runtime permissions back from apps you have not opened for a few months."
    private const val REVOKE_SPECIAL = "Turning the app's switch off in Settings › Apps › Special app access."
    private const val P = "android.permission."

    val runtime: List<PermGroup> = listOf(
        PermGroup("perm_location", "Location", "Precise, approximate and background", "A runtime prompt. Since Android 12 you choose precise or approximate; background location is a separate, later step in Settings.",
            listOf(
                "Your position" to "GPS, Wi-Fi and cell-tower fixes, to a few metres (precise) or about 2 km (approximate).",
                "Places around you" to "The connected Wi-Fi network's name and router address, nearby Wi-Fi scans and cell tower IDs: each is a place in public databases.",
                "All the time, with background" to "With background location the app can record where you are while you are not using it: home, work, every stop.",
                "Bluetooth scanning (older apps)" to "Before Android 12 location also allowed Bluetooth scans, which find beacons and other people's devices.",
            ),
            listOf(
                "${P}ACCESS_FINE_LOCATION" to "Precise location from GPS, Wi-Fi and cells.",
                "${P}ACCESS_COARSE_LOCATION" to "Approximate location, rounded to about 2 km.",
                "${P}ACCESS_BACKGROUND_LOCATION" to "Location while the app is closed or in the background.",
                "${P}ACCESS_LOCATION_EXTRA_COMMANDS" to "Extra location-provider commands (install-time, no prompt).",
            ), Identifier, "Where you sleep and work identifies most people, and a background grant records it continuously."),
        PermGroup("perm_camera", "Camera", "Photos and video", "A runtime prompt; Android shows a green dot while the camera is in use and lets you turn camera access off for every app at once.",
            listOf(
                "Take photos and video" to "Whenever the app is open in front (or running a camera foreground service), without a shutter sound being required.",
                "See what is in front of the phone" to "Faces, rooms, documents, screens, barcodes; and with machine learning, who and where.",
            ),
            listOf("${P}CAMERA" to "Open any camera and capture images and video."),
            Personal, "Images of you and your surroundings reveal identity, home and company."),
        PermGroup("perm_microphone", "Microphone", "Recording audio", "A runtime prompt; a green dot shows while the microphone is in use, and a quick setting turns it off for every app.",
            listOf(
                "Record audio" to "Conversations, the room, the TV: anything within earshot while the app is in front or running a microphone foreground service.",
                "Listen for signals" to "Ultrasonic beacons in TV ads and shops have been used to link a phone to what its owner watches and where they are.",
            ),
            listOf("${P}RECORD_AUDIO" to "Record from the microphones."),
            Personal, "Your voice identifies you, and what is said around you is often private."),
        PermGroup("perm_contacts", "Contacts", "Address book and accounts", "A runtime prompt covering the whole address book.",
            listOf(
                "Read every contact" to "Names, numbers, emails, addresses, notes, photos, and when each changed.",
                "Change and delete contacts" to "With write access.",
                "See your accounts" to "With GET_ACCOUNTS, the accounts on the phone, usually email addresses.",
                "Map your social graph" to "Uploaded, your contacts link you to everyone you know and give the service data on people who never joined.",
            ),
            listOf(
                "${P}READ_CONTACTS" to "Read the whole address book.",
                "${P}WRITE_CONTACTS" to "Add, change and delete contacts.",
                "${P}GET_ACCOUNTS" to "List accounts on the phone (limited since Android 8 to accounts that are shared with the app).",
            ), Personal, "Exposes other people as much as you, and is how services build shadow profiles."),
        PermGroup("perm_calendar", "Calendar", "Calendars and events", "A runtime prompt covering every calendar on the phone.",
            listOf(
                "Read every event" to "Titles, times, places, attendees and notes, past and future.",
                "See calendar accounts" to "Each calendar's account name, usually an email address.",
                "Add and change events" to "With write access, including invitations to other people.",
            ),
            listOf("${P}READ_CALENDAR" to "Read calendars and events.", "${P}WRITE_CALENDAR" to "Add, change and delete events."),
            Personal, "Your routine, plans and contacts, with your email addresses."),
        PermGroup("perm_phone", "Phone", "SIM, number and calls", "A runtime prompt. The phone number needs its own permission since Android 11; IMEI, ICCID and IMSI are refused to ordinary apps since Android 10.",
            listOf(
                "Phone and SIM state" to "Your subscriptions, carrier, network type, whether you are on a call.",
                "Your phone number" to "With READ_PHONE_NUMBERS: one of the most lasting identifiers a person has.",
                "Make and answer calls" to "Call numbers without you dialling, answer or end calls.",
            ),
            listOf(
                "${P}READ_PHONE_STATE" to "Subscriptions, network type, call state, voicemail number.",
                "${P}READ_PHONE_NUMBERS" to "The phone numbers of the SIMs.",
                "${P}CALL_PHONE" to "Call any number without the dialler.",
                "${P}ANSWER_PHONE_CALLS" to "Answer or end incoming calls.",
                "${P}ADD_VOICEMAIL" to "Add voicemails to the system.",
                "${P}USE_SIP" to "Make internet (SIP) calls.",
                "${P}ACCEPT_HANDOVER" to "Continue a call started in another app.",
                "${P}PROCESS_OUTGOING_CALLS" to "See and redirect outgoing calls (deprecated).",
            ), Identifier, "The phone number links you to every account and contact list that holds it."),
        PermGroup("perm_calllog", "Call Logs", "Who you called, and when", "A runtime prompt. Google Play allows it only to default dialler and similar apps; sideloaded apps can still ask.",
            listOf("Read your call history" to "Every call: number, name, time, length, direction.", "Change it" to "With write access, add or delete entries."),
            listOf("${P}READ_CALL_LOG" to "Read the call log.", "${P}WRITE_CALL_LOG" to "Change the call log."),
            Personal, "Who you talk to and when is among the most revealing data there is."),
        PermGroup("perm_sms", "SMS", "Text messages", "A runtime prompt. Play allows it only to default messaging apps and a few exceptions; sideloaded apps can still ask.",
            listOf(
                "Read every text" to "Including one-time sign-in codes, which lets an app take over accounts that use SMS codes.",
                "Send texts" to "Including to premium-rate numbers, at your cost.",
                "Receive texts as they arrive" to "Before you see them.",
            ),
            listOf(
                "${P}READ_SMS" to "Read stored text messages.",
                "${P}SEND_SMS" to "Send text messages.",
                "${P}RECEIVE_SMS" to "Receive incoming texts.",
                "${P}RECEIVE_MMS" to "Receive incoming MMS.",
                "${P}RECEIVE_WAP_PUSH" to "Receive WAP push messages.",
            ), Personal, "Messages and sign-in codes: privacy and account security both."),
        PermGroup("perm_media", "Photos, Video & Music", "Media and files", "A runtime prompt. Since Android 14 you can allow only selected photos. Photo locations need a further permission.",
            listOf(
                "See your photos and videos" to "Every image and video, with dates and the cameras that took them.",
                "Where each photo was taken" to "With ACCESS_MEDIA_LOCATION, the GPS position stored in each photo: years of places.",
                "Your music and recordings" to "With audio access.",
                "Older apps: all shared files" to "Before Android 13, storage permission covered documents and downloads too.",
            ),
            listOf(
                "${P}READ_MEDIA_IMAGES" to "Read photos.",
                "${P}READ_MEDIA_VIDEO" to "Read videos.",
                "${P}READ_MEDIA_AUDIO" to "Read music and audio files.",
                "${P}READ_MEDIA_VISUAL_USER_SELECTED" to "Read only the photos and videos you pick.",
                "${P}ACCESS_MEDIA_LOCATION" to "Read the location stored in photos.",
                "${P}READ_EXTERNAL_STORAGE" to "Read shared storage (Android 12 and earlier).",
                "${P}WRITE_EXTERNAL_STORAGE" to "Write shared storage (Android 9 and earlier).",
            ), Personal, "Photo locations rebuild where you have been; the photos show who you are with."),
        PermGroup("perm_nearby", "Nearby Devices", "Bluetooth, Wi-Fi and UWB", "A runtime prompt since Android 12. Apps may promise not to derive location from it; if they don't, it is treated like location.",
            listOf(
                "Find devices around you" to "Bluetooth and Wi-Fi scans: beacons, headphones, watches, other people's phones, trackers.",
                "Connect to your devices" to "Paired cars, headphones, watches; and read the phone's own Bluetooth name.",
                "Measure distance" to "Ultra-wideband ranging to other devices, to centimetres.",
                "Advertise" to "Make the phone discoverable to other devices.",
            ),
            listOf(
                "${P}BLUETOOTH_SCAN" to "Scan for Bluetooth devices.",
                "${P}BLUETOOTH_CONNECT" to "Connect to paired devices; read their names and addresses.",
                "${P}BLUETOOTH_ADVERTISE" to "Advertise to nearby Bluetooth devices.",
                "${P}NEARBY_WIFI_DEVICES" to "Find and connect to Wi-Fi devices without location.",
                "${P}UWB_RANGING" to "Range to ultra-wideband devices.",
            ), Identifier, "Beacons are fixed places, and the devices around you show who you are near."),
        PermGroup("perm_body", "Body Sensors & Health", "Heart rate and health data", "A runtime prompt; reading in the background is a separate grant. Health Connect data has its own per-type permissions.",
            listOf(
                "Heart rate and other body sensors" to "From the phone or a connected watch.",
                "Health records" to "Through Health Connect: steps, sleep, weight, cycles, blood pressure, each type separately.",
            ),
            listOf(
                "${P}BODY_SENSORS" to "Read body sensors such as heart rate while in use.",
                "${P}BODY_SENSORS_BACKGROUND" to "Read body sensors in the background.",
            ), Personal, "Health data is among the most sensitive there is."),
        PermGroup("perm_activity", "Physical Activity", "Steps and movement", "A runtime prompt.",
            listOf("Steps and activity" to "The step counter, and whether you are walking, running, cycling or driving."),
            listOf("${P}ACTIVITY_RECOGNITION" to "Recognise physical activity and count steps."),
            Personal, "Your routine and health."),
        PermGroup("perm_notifications", "Notifications", "Showing notifications", "A runtime prompt since Android 13.",
            listOf("Post notifications" to "Show alerts and badges. It does not let an app read other apps' notifications; that is special access."),
            listOf("${P}POST_NOTIFICATIONS" to "Show notifications."),
            Low, "Lets an app reach you, not read you."),
    )

    /** Health Connect: one permission per data type, read and write, filled from what the phone defines. */
    val health = PermGroup("perm_health", "Health Connect", "Per-type health records", "A runtime prompt in Health Connect, one switch per data type; apps must link a privacy policy, and history beyond 30 days and background reads are separate grants.",
        listOf(
            "Read your health records" to "Each type separately: steps, heart rate, sleep, weight, blood pressure, glucose, menstruation and ovulation, nutrition, exercise routes with locations.",
            "Write records" to "Add data that other health apps will then read and trust.",
            "History and background" to "With the history permission, everything before the last 30 days; with background, reads while closed.",
        ),
        emptyList(), Personal, "Health data is among the most sensitive there is, and much of it is regulated.")

    val special = PermGroup("perm_special", "Special Access", "Switches in Settings", "Not a prompt: you turn each on in Settings › Apps › Special app access (or in the system screen the app sends you to).",
        listOf(
            "Read every notification" to "A notification listener sees every notification from every app: messages, codes, emails.",
            "Read and control the screen" to "An accessibility service sees everything on screen and can tap and type for you: the most powerful grant there is.",
            "Draw over other apps" to "Show windows on top of anything, which overlays and some scams use.",
            "All your files" to "All-files access reads every file in shared storage.",
            "App usage" to "Which apps you use, when and for how long.",
            "Install apps" to "Install other apps from outside a store.",
            "Device admin" to "Lock or wipe the phone and enforce password rules.",
            "VPN" to "Route all the phone's traffic through the app.",
        ),
        listOf(
            "${P}BIND_NOTIFICATION_LISTENER_SERVICE" to "Read and dismiss every notification.",
            "${P}BIND_ACCESSIBILITY_SERVICE" to "See the screen's contents and act on them.",
            "${P}SYSTEM_ALERT_WINDOW" to "Draw over other apps.",
            "${P}MANAGE_EXTERNAL_STORAGE" to "Read and write all files in shared storage.",
            "${P}PACKAGE_USAGE_STATS" to "Read app usage history.",
            "${P}REQUEST_INSTALL_PACKAGES" to "Install apps.",
            "${P}BIND_DEVICE_ADMIN" to "Act as a device administrator.",
            "${P}BIND_VPN_SERVICE" to "Run a VPN that sees all traffic.",
            "${P}WRITE_SETTINGS" to "Change system settings.",
            "${P}ACCESS_NOTIFICATION_POLICY" to "Lets the app ask for Do Not Disturb access; the access itself is a switch you approve in Settings, so holding this permission does not mean it is on.",
            "${P}SCHEDULE_EXACT_ALARM" to "Wake the phone at exact times.",
            "${P}REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" to "Lets the app ask to run without battery limits; the exemption itself is a prompt you answer, so holding this permission does not mean it is exempt.",
            "${P}USE_FULL_SCREEN_INTENT" to "Show full-screen alerts over the lock screen.",
            "${P}BIND_INPUT_METHOD" to "Be a keyboard, seeing everything you type.",
            "${P}BIND_AUTOFILL_SERVICE" to "Fill in forms, seeing fields across apps.",
            "${P}MANAGE_MEDIA" to "Change and delete media without asking each time.",
        ), Personal, "These grants see across apps: what you read, type and do.", REVOKE_SPECIAL)

    val installTime = PermGroup("perm_install", "Install-Time", "Granted silently at install", "Granted when the app is installed, with no prompt. Shown on the store listing at most.",
        listOf(
            "Use the internet" to "Send anything it reads anywhere. Every permission elsewhere matters because of this one.",
            "See networks" to "Whether you are on Wi-Fi or mobile data, and network details.",
            "Run at startup and stay awake" to "Start when the phone boots, keep the CPU awake, run foreground services.",
            "Advertising ID" to "Read the ad ID (AD_ID) that is the same in every app.",
            "See all apps" to "QUERY_ALL_PACKAGES lists every installed app; Play limits it, others do not.",
        ),
        listOf(
            "${P}INTERNET" to "Open network connections.",
            "${P}ACCESS_NETWORK_STATE" to "See networks and connectivity.",
            "${P}ACCESS_WIFI_STATE" to "See Wi-Fi state and connection details.",
            "${P}CHANGE_WIFI_STATE" to "Turn Wi-Fi on or off and change networks.",
            "${P}CHANGE_NETWORK_STATE" to "Change network connectivity.",
            "com.google.android.gms.permission.AD_ID" to "Read the Google advertising ID.",
            "${P}QUERY_ALL_PACKAGES" to "See every installed app.",
            "${P}RECEIVE_BOOT_COMPLETED" to "Start when the phone boots.",
            "${P}WAKE_LOCK" to "Keep the phone from sleeping.",
            "${P}FOREGROUND_SERVICE" to "Run work in the foreground with a notification.",
            "${P}NFC" to "Use NFC.",
            "${P}VIBRATE" to "Vibrate the phone.",
            "${P}USE_BIOMETRIC" to "Use the fingerprint or face unlock prompt.",
            "${P}HIGH_SAMPLING_RATE_SENSORS" to "Read motion sensors faster than 200 Hz.",
            "${P}MODIFY_AUDIO_SETTINGS" to "Change audio settings.",
            "${P}TRANSMIT_IR" to "Use the infrared transmitter.",
            "${P}USE_EXACT_ALARM" to "Exact alarms (alarm and calendar apps).",
            "${P}DETECT_SCREEN_CAPTURE" to "Be told when you take a screenshot of it.",
            "${P}READ_BASIC_PHONE_STATE" to "Basic telephony state without the Phone permission.",
            "${P}REQUEST_DELETE_PACKAGES" to "Ask to uninstall apps.",
        ), Fingerprint, "Most are harmless alone; INTERNET is what lets everything else leave the phone.", "Uninstalling the app; install-time permissions cannot be revoked.")

    val all: List<PermGroup> get() = runtime + health + special + installTime

    private const val HEALTH = "android.permission.health."

    /** Service grants: an app offers the service and you switch it on; the permission guards the binding. */
    private val serviceActions = mapOf(
        "${P}BIND_NOTIFICATION_LISTENER_SERVICE" to "android.service.notification.NotificationListenerService",
        "${P}BIND_ACCESSIBILITY_SERVICE" to "android.accessibilityservice.AccessibilityService",
        "${P}BIND_INPUT_METHOD" to "android.view.InputMethod",
        "${P}BIND_AUTOFILL_SERVICE" to "android.service.autofill.AutofillService",
        "${P}BIND_VPN_SERVICE" to "android.net.VpnService",
    )

    // ---------------------------------------------------------------- reading

    private fun protection(p: PermissionInfo): String {
        val base = when (p.protection) {
            PermissionInfo.PROTECTION_NORMAL -> "install-time"
            PermissionInfo.PROTECTION_DANGEROUS -> "runtime (prompt)"
            PermissionInfo.PROTECTION_SIGNATURE -> "signature"
            PermissionInfo.PROTECTION_SIGNATURE_OR_SYSTEM -> "signature or system"
            4 -> "internal"
            else -> "level ${p.protection}"
        }
        val f = p.protectionFlags
        val flags = listOfNotNull(
            "privileged".takeIf { f and PermissionInfo.PROTECTION_FLAG_PRIVILEGED != 0 },
            "app op".takeIf { f and PermissionInfo.PROTECTION_FLAG_APPOP != 0 },
            "development".takeIf { f and PermissionInfo.PROTECTION_FLAG_DEVELOPMENT != 0 },
            "installer".takeIf { f and PermissionInfo.PROTECTION_FLAG_INSTALLER != 0 },
            "pre-23".takeIf { f and PermissionInfo.PROTECTION_FLAG_PRE23 != 0 },
        )
        return (listOf(base) + flags).joinToString(", ")
    }

    /** Which apps ask for each permission, and which hold it. */
    private class Holders(c: Context) {
        val asks = HashMap<String, MutableList<String>>()
        val has = HashMap<String, MutableList<String>>()
        init {
            val pm = c.packageManager
            val ops = c.getSystemService(AppOpsManager::class.java)
            val pkgs: List<PackageInfo> = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            for (p in pkgs) {
                val names = p.requestedPermissions ?: continue
                val flags = p.requestedPermissionsFlags
                val label by lazy { p.applicationInfo?.loadLabel(pm)?.toString() ?: p.packageName }
                names.forEachIndexed { i, n ->
                    asks.getOrPut(n) { mutableListOf() } += label
                    var granted = flags != null && flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
                    // A special-access permission is granted by its app op, not the flag.
                    AppOpsManager.permissionToOp(n)?.let { op ->
                        val uid = p.applicationInfo?.uid ?: return@let
                        runCatching { ops.unsafeCheckOpNoThrow(op, uid, p.packageName) }.getOrNull()?.let { mode ->
                            if (n in specialNames) granted = mode == AppOpsManager.MODE_ALLOWED
                        }
                    }
                    if (granted) has.getOrPut(n) { mutableListOf() } += label
                }
            }
        }

        private val ctx = c

        private fun list(h: Collection<String>) = h.sorted().take(12).joinToString().let { if (h.size > 12) "$it, +${h.size - 12} more" else it }
        private fun apps(n: Int) = if (n == 1) "1 app" else "$n apps"

        fun line(name: String): String {
            serviceActions[name]?.let { return serviceLine(name, it) }
            if (name == "${P}BIND_DEVICE_ADMIN") return adminLine()
            val a = asks[name].orEmpty()
            val h = has[name].orEmpty()
            if (a.isEmpty()) return "No installed app asks for it."
            return "${apps(a.size)} ${if (a.size == 1) "asks" else "ask"} · ${h.size} hold it" + if (h.isNotEmpty()) "\nHeld by: ${list(h)}" else ""
        }

        private fun serviceLine(name: String, action: String): String {
            val pm = ctx.packageManager
            val offered = pm.queryIntentServices(android.content.Intent(action), PackageManager.GET_META_DATA)
                .filter { it.serviceInfo.permission == name }
            val labels = offered.associate { it.serviceInfo.packageName to it.loadLabel(pm).toString() }
            val on: Set<String> = when (action) {
                "android.accessibilityservice.AccessibilityService" ->
                    ctx.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
                        .getEnabledAccessibilityServiceList(-1).map { it.resolveInfo.serviceInfo.packageName }.toSet()
                "android.view.InputMethod" ->
                    ctx.getSystemService(android.view.inputmethod.InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }.toSet()
                "android.service.notification.NotificationListenerService" ->
                    runCatching { android.provider.Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") }.getOrNull()
                        ?.split(':')?.mapNotNull { it.substringBefore('/').ifBlank { null } }?.toSet() ?: emptySet()
                "android.service.autofill.AutofillService" ->
                    runCatching { android.provider.Settings.Secure.getString(ctx.contentResolver, "autofill_service") }.getOrNull()
                        ?.substringBefore('/')?.let { setOf(it) } ?: emptySet()
                else -> emptySet()
            }
            val onLabels = on.mapNotNull { labels[it] ?: it.takeIf { _ -> action != "android.net.VpnService" } }
            return "${apps(labels.size)} ${if (labels.size == 1) "offers" else "offer"} one · ${on.size} turned on" +
                (if (onLabels.isNotEmpty()) "\nOn: ${list(onLabels)}" else "") +
                (if (labels.isNotEmpty()) "\nOffered by: ${list(labels.values)}" else "")
        }

        private fun adminLine(): String {
            val pm = ctx.packageManager
            val offered = pm.queryBroadcastReceivers(android.content.Intent("android.app.action.DEVICE_ADMIN_ENABLED"), 0)
            val active = ctx.getSystemService(android.app.admin.DevicePolicyManager::class.java).activeAdmins.orEmpty()
            val activeLabels = active.map { cn -> runCatching { pm.getApplicationInfo(cn.packageName, 0).loadLabel(pm).toString() }.getOrDefault(cn.packageName) }
            return "${apps(offered.size)} ${if (offered.size == 1) "offers" else "offer"} one · ${active.size} active" + if (activeLabels.isNotEmpty()) "\nActive: ${list(activeLabels)}" else ""
        }
    }

    private val specialNames by lazy { special.members.map { it.first }.toSet() }

    private fun infoFor(g: PermGroup, what: String, systemText: String?) = Info(
        what = what + (systemText?.takeIf { it.isNotBlank() && !what.contains(it, ignoreCase = true) }?.let { " Android describes it as: \"${it.trim().trimEnd('.')}.\"" } ?: ""),
        correlates = g.grants.joinToString(" ") { "${it.first}: ${it.second}" },
        resets = g.resets,
        uses = g.how,
        tracking = g.tracking,
        why = g.trackingWhy,
    )

    /** The screen for one group: what granting allows, then each permission with its holders. */
    fun report(c: Context, g: PermGroup): Report {
        val pm = c.packageManager
        val holders = Holders(c)
        val grants = Group("When granted, an app can", g.grants.map { item(it.first, it.second) }, g.how)
        val members = if (g.id == "perm_health") healthMembers(c) else g.members
        val perms = members.map { (name, line) ->
            val info = runCatching { pm.getPermissionInfo(name, 0) }.getOrNull()
            val label = (info?.loadLabel(pm)?.toString()?.takeIf { it != name } ?: name.substringAfterLast('.')).replaceFirstChar { it.uppercase() }
            val desc = info?.loadDescription(pm)?.toString()
            val level = info?.let { protection(it) } ?: "not defined on this phone"
            item("$label · ${name.substringAfterLast('.')}", "$line\n$level · ${holders.line(name)}", infoFor(g, line, desc)).copy(mono = false)
        }
        return Report(listOf(grants, Group("Permissions (${perms.size})", perms)))
    }

    private val curated by lazy { all.flatMap { g -> g.members.map { it.first } }.toSet() }

    private fun healthMembers(c: Context): List<Pair<String, String>> {
        val pm = c.packageManager
        return pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            .flatMap { it.permissions.orEmpty().toList() }
            .filter { it.name.startsWith(HEALTH) }
            .distinctBy { it.name }
            .sortedBy { it.name }
            .map { p ->
                val type = p.name.removePrefix(HEALTH)
                val verb = when {
                    type.startsWith("READ_") -> "Read"
                    type.startsWith("WRITE_") -> "Write"
                    else -> "Use"
                }
                p.name to "$verb ${type.substringAfter('_').lowercase().replace('_', ' ')} records in Health Connect."
            }
    }

    private val generic = PermGroup("", "", "", "", emptyList(), emptyList(), Fingerprint, "")

    /** Every other permission the phone defines, by who can hold it. */
    fun everything(c: Context): Report {
        val pm = c.packageManager
        val holders = Holders(c)
        val defined = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS).flatMap { p ->
            p.permissions.orEmpty().map { it to p }
        }
        val byKind = sortedMapOf<String, MutableList<Item>>()
        for ((perm, owner) in defined) {
            if (perm.name in curated || perm.name.startsWith(HEALTH)) continue
            val system = owner.applicationInfo?.flags?.and(android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
            val kind = when {
                !system -> "4 · Defined by installed apps"
                perm.protection == PermissionInfo.PROTECTION_DANGEROUS -> "1 · Runtime (prompt)"
                perm.protectionFlags and PermissionInfo.PROTECTION_FLAG_APPOP != 0 -> "2 · Special access (app op)"
                perm.protection == PermissionInfo.PROTECTION_NORMAL -> "3 · Install-time"
                else -> "5 · System only (signature or privileged)"
            }
            val desc = perm.loadDescription(pm)?.toString()?.trim().orEmpty()
            val label = (perm.loadLabel(pm).toString().takeIf { it != perm.name } ?: perm.name.substringAfterLast('.')).replaceFirstChar { it.uppercase() }
            val tracking = when {
                kind.startsWith("5") -> Low
                kind.startsWith("1") || kind.startsWith("2") -> Personal
                else -> Fingerprint
            }
            val info = Info(
                what = desc.ifBlank { "Android gives no description for this permission." },
                correlates = "Defined by ${owner.packageName}. ${holders.line(perm.name).substringBefore('\n')}",
                resets = if (kind.startsWith("1")) REVOKE_RUNTIME else if (kind.startsWith("2")) REVOKE_SPECIAL else "Not revocable by you; it comes with the app or the system.",
                uses = when {
                    kind.startsWith("5") -> "Only apps signed by the platform or built into the system image can hold it; ordinary apps are refused."
                    kind.startsWith("4") -> "An app's own permission, guarding its data or services from other apps."
                    else -> "Granted as its kind says: ${protection(perm)}."
                },
                tracking = tracking,
                why = if (tracking == Low) "Ordinary apps cannot get it." else "Judged by how it is granted; see the description.",
            )
            byKind.getOrPut(kind) { mutableListOf() } += item(label, "${perm.name}\n${protection(perm)} · ${holders.line(perm.name)}", info).copy(mono = false)
        }
        return Report(byKind.map { (k, v) -> Group("${k.substringAfter("· ")} (${v.size})", v.sortedBy { it.label.lowercase() }) },
            "Every permission defined on this phone that the other screens do not cover, with Android's own description. ${defined.size} are defined in all.")
    }

    /** How permissions work: the explainer. */
    fun explainer(): Report {
        return Report(listOf(
            Group("The four kinds", listOf(
                item("Install-time", "Granted silently when you install the app. You never see a prompt; you cannot revoke them. INTERNET is one."),
                item("Runtime", "Android asks you the first time the app wants it. You can allow once, while in use, or deny, and revoke later. Location, camera, contacts and the rest."),
                item("Special access", "Not a prompt: a switch in Settings the app sends you to. Usage access, notification access, accessibility, all files, draw over apps."),
                item("System only", "Signature and privileged permissions only the system and apps it signs can hold. Ordinary apps ask in vain."),
            )),
            Group("What \"granted\" means", listOf(
                item("For as long as the app is installed", "A grant lasts until you revoke it, or until Android revokes it from an app unused for months. \"Only this time\" ends when you leave the app."),
                item("Every part of the app gets it", "Advertising and analytics SDKs inside the app share every permission the app holds."),
                item("Grouped prompts", "One prompt can cover several permissions in a group, such as reading and writing contacts."),
                item("Indicators", "A green dot shows while the camera or microphone is in use; the privacy dashboard lists location, camera and microphone use for the last 24 hours."),
                item("Not everything needs one", "The Passive section shows what any app reads with no permission at all."),
            )),
        ))
    }
}
