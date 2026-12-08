package dev.alsatianconsulting.tattletale

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import dev.alsatianconsulting.tattletale.Tracking.Low
import dev.alsatianconsulting.tattletale.Tracking.Personal
import java.io.File

/** What each Special App Access switch lets an app see, send or do: the real data when Tattletale has it. */
object SpecialAccessProbes {

    private fun at(ms: Long) = stamp(ms)
    private fun label(c: Context, pkg: String) =
        runCatching { c.packageManager.getApplicationInfo(pkg, 0).loadLabel(c.packageManager).toString() }.getOrDefault(pkg)

    private fun info(what: String, sees: String, uses: String, tracking: Tracking, why: String, revoke: String) =
        Info(what, sees, revoke, uses, tracking, why)

    private fun canGroup(vararg lines: Pair<String, String>) = Group("With this switch on, an app can", lines.map { item(it.first, it.second) })

    private fun off(s: Special) = "${s.title} is off for Tattletale. Turn it on to see exactly what an app with it gets; turn it off again afterwards."

    // ---- notification access ---------------------------------------------------

    private val notifInfo = info(
        "A notification as a notification listener receives it: the app, title, full text, category and its action buttons.",
        "Every notification from every app, as it arrives and when it is dismissed: message previews, sign-in codes, emails, delivery updates, calls.",
        "Smartwatch and car apps, notification history tools; also apps that harvest message contents or one-time codes.",
        Personal, "Message text and codes from every other app, in real time.",
        "Settings › Apps › Special app access › Notification read, reply & control.")

    fun notifications(c: Context): Report {
        val can = canGroup(
            "Read every notification" to "Title and full text of each notification from every app, including private messages and sign-in codes.",
            "Watch them arrive and go" to "When each is posted and dismissed: a log of your messages and calls.",
            "Act on them" to "Press their buttons: reply to messages, mark as read, dismiss, snooze.",
            "Know what you have installed" to "Every app that posts notifications shows itself.",
        )
        if (!Special.Notifications.granted(c)) return Report(listOf(can), off(Special.Notifications))
        val now = NotificationWatcher.active().map {
            item("${label(c, it.pkg)} · ${at(it.at)}", listOfNotNull(it.title, it.text, it.sub?.let { s -> "($s)" },
                it.actions.takeIf { a -> a.isNotEmpty() }?.let { a -> "buttons: ${a.joinToString()}" }).joinToString("\n").ifBlank { "(no text)" }, notifInfo).copy(mono = false)
        }
        val log = NotificationWatcher.seen.toList().take(30).map {
            item("${if (it.removed) "Dismissed" else "Posted"} · ${label(c, it.pkg)} · ${at(it.at)}",
                listOfNotNull(it.title, it.text).joinToString("\n").ifBlank { "(no text)" }, notifInfo).copy(mono = false)
        }
        return Report(listOf(
            Group("In the shade now (${now.size})", now.ifEmpty { listOf(item("Nothing", "No notifications showing.")) }),
            Group("Seen since access was turned on (${log.size})", log.ifEmpty { listOf(item("Nothing yet", "New notifications appear here as they arrive.")) },
                "Kept in memory only, never saved."),
            can,
        ))
    }

    // ---- accessibility ---------------------------------------------------------

    private val a11yInfo = info(
        "What an accessibility service is told: each window change, tap, scroll and text change in whatever app is in front, with the text on screen.",
        "Everything shown in every app: messages, emails, balances, search terms, and text you type (password fields show only as dots).",
        "Screen readers, switch access, password managers and automation; also stalkerware and banking trojans, which rely on it.",
        Personal, "It sees and can operate every app on the phone: the most powerful grant there is.",
        "Settings › Accessibility › (app) › off.")

    fun accessibility(c: Context): Report {
        val can = canGroup(
            "Read the screen" to "All text and controls in the app in front, as you use it.",
            "Watch what you do" to "Each tap, scroll, window change and text change, with the text involved.",
            "Act as you" to "Tap, swipe, type, press back and home, and open notifications on your behalf.",
            "Read what you type" to "Text entered in fields (Android hides password fields' contents).",
        )
        if (!Special.Accessibility.granted(c)) return Report(listOf(can), off(Special.Accessibility) +
            " Settings › Accessibility › Tattletale. Then use another app for a moment and come back.")
        val screen = ScreenWatcher.screen
        val shown = screen?.let { (pkg, lines) ->
            Group("The last screen read: ${label(c, pkg)}", listOf(item("On screen, top to bottom", lines.joinToString("\n"), a11yInfo).copy(mono = false)))
        } ?: Group("The last screen read", listOf(item("Nothing yet", "Open another app, then come back.")))
        val events = ScreenWatcher.seen.toList().take(40).map {
            item("${label(c, it.pkg)} · ${it.type} · ${at(it.at)}", it.text.ifBlank { it.cls ?: "" }, a11yInfo).copy(mono = false)
        }
        return Report(listOf(shown, Group("Events (${events.size})", events, "Kept in memory only, never saved. Turn the service off when you're done."), can))
    }

    // ---- all files -------------------------------------------------------------

    private val filesInfo = info(
        "Files in shared storage: documents, downloads, photos, screenshots, recordings, other apps' exports.",
        "Everything you or your apps saved outside their private folders: scans of IDs, PDFs, chat exports, backups.",
        "File managers, backup and antivirus apps.",
        Personal, "Documents and exports often hold the most private things on a phone.",
        "Settings › Apps › Special app access › All files access.")

    fun allFiles(c: Context): Report {
        val can = canGroup(
            "Read every file in shared storage" to "Documents, downloads, screenshots, recordings, other apps' exports, in every folder.",
            "Change and delete them" to "Write, rename and delete any of them.",
            "Send them anywhere" to "With INTERNET, upload what it finds.",
        )
        if (!Special.AllFiles.granted(c)) return Report(listOf(can), off(Special.AllFiles))
        val root = Environment.getExternalStorageDirectory()
        val kinds = sortedMapOf<String, Pair<Int, Long>>()
        val recent = java.util.PriorityQueue<File>(compareBy { it.lastModified() })
        var total = 0
        fun kind(f: File) = when (f.extension.lowercase()) {
            "jpg", "jpeg", "png", "heic", "webp", "gif", "dng" -> "Pictures"
            "mp4", "mov", "mkv", "webm", "3gp" -> "Video"
            "mp3", "m4a", "aac", "ogg", "opus", "wav", "amr", "flac" -> "Audio"
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "txt", "rtf", "csv" -> "Documents"
            "zip", "7z", "rar", "tar", "gz" -> "Archives"
            "apk", "apks", "xapk" -> "Apps"
            "json", "db", "sqlite", "bak", "backup", "vcf", "ics", "kdbx" -> "Data and backups"
            else -> "Other"
        }
        root.walkTopDown().maxDepth(8).onEnter { it.name != "Android" || it.parentFile != root }.filter { it.isFile }.take(200_000).forEach { f ->
            total++
            val k = kind(f)
            val (n, b) = kinds[k] ?: (0 to 0L)
            kinds[k] = (n + 1) to (b + f.length())
            recent.add(f); if (recent.size > 15) recent.poll()
        }
        val byKind = kinds.map { (k, v) -> item(k, "%,d files · %,.1f MB".format(v.first, v.second / 1e6), filesInfo) }
        val newest = recent.sortedByDescending { it.lastModified() }.map {
            item(it.name, "${it.parentFile?.relativeTo(root)?.path?.ifBlank { "/" }} · ${at(it.lastModified())} · %,d bytes".format(it.length()), filesInfo).copy(mono = false)
        }
        return Report(listOf(
            Group("Shared storage: %,d files".format(total), byKind),
            Group("Most recently changed", newest),
            can,
        ))
    }

    // ---- Do Not Disturb --------------------------------------------------------

    fun dnd(c: Context): Report {
        val nm = c.getSystemService(NotificationManager::class.java)
        val info = info("Your Do Not Disturb state and rules.", "When you do not want to be disturbed, and who may still reach you.",
            "Bedtime and focus apps; car apps.", Personal, "Reveals your routine (sleep, meetings) and lets the app change who can reach you.",
            "Settings › Apps › Special app access › Do Not Disturb access.")
        val filter = listOf("unknown", "off (all)", "priority only", "total silence", "alarms only").getOrElse(nm.currentInterruptionFilter) { "${nm.currentInterruptionFilter}" }
        val can = canGroup(
            "See your Do Not Disturb state" to "Readable by any app.",
            "Change it" to "Turn Do Not Disturb on or off, and change who may break through.",
            "Add schedules" to "Create its own automatic rules.",
        )
        val now = mutableListOf(item("Do Not Disturb", filter, info))
        if (Special.Dnd.granted(c)) {
            val p = nm.notificationPolicy
            val cats = mapOf(1 to "reminders", 2 to "events", 4 to "messages", 8 to "calls", 16 to "repeat callers", 32 to "alarms", 64 to "media", 128 to "system", 256 to "conversations")
                .filterKeys { p.priorityCategories and it != 0 }.values
            now += item("Who may break through", cats.joinToString().ifBlank { "nobody" }, info)
            now += item("Calls allowed from", listOf("anyone", "contacts", "starred contacts").getOrElse(p.priorityCallSenders) { "?" }, info)
            now += item("Messages allowed from", listOf("anyone", "contacts", "starred contacts").getOrElse(p.priorityMessageSenders) { "?" }, info)
        }
        return Report(listOf(Group("Now", now), can), if (!Special.Dnd.granted(c)) off(Special.Dnd) else null)
    }

    // ---- device admin -----------------------------------------------------------

    fun deviceAdmin(c: Context): Report {
        val dpm = c.getSystemService(DevicePolicyManager::class.java)
        val info = info("What a device administrator app can see and enforce.", "Your unlock attempts, lock policy and encryption; and the power to lock or erase the phone.",
            "Work profiles and company phones, anti-theft apps; also stalkerware, which uses it to resist removal.",
            Personal, "An admin app can wipe the phone and resists being uninstalled.", "Settings › Security › Device admin apps.")
        val can = canGroup(
            "Watch unlock attempts" to "Be told every time a wrong PIN, pattern or password is entered, and when the phone is unlocked.",
            "Lock and wipe" to "Lock the screen at once, or erase everything (factory reset).",
            "Set rules" to "Require a stronger lock, expire it, disable the camera, set how long before the screen locks.",
            "Resist removal" to "It cannot be uninstalled until it is deactivated.",
        )
        val enc = listOf("unsupported", "inactive", "activating", "active", "active (default key)", "active (per user)").getOrElse(dpm.storageEncryptionStatus) { "?" }
        val items = mutableListOf(item("Storage encryption", enc, info))
        val admins = dpm.activeAdmins.orEmpty().map { label(c, it.packageName) }
        items += item("Active admin apps", admins.joinToString().ifBlank { "none" }, info)
        if (Special.DeviceAdmin.granted(c)) {
            items += item("Failed unlock attempts", runCatching { dpm.currentFailedPasswordAttempts }.getOrElse { "refused: ${it.javaClass.simpleName}" }, info)
            items += item("Screen lock meets policy", runCatching { dpm.isActivePasswordSufficient }.getOrElse { "refused" }, info)
        }
        return Report(listOf(Group("This phone", items), can), if (!Special.DeviceAdmin.granted(c)) off(Special.DeviceAdmin) else null)
    }

    // ---- the simpler switches -----------------------------------------------------

    fun overlay(c: Context) = Report(listOf(
        Group("State", listOf(item("Tattletale may draw over apps", Special.Overlay.granted(c), info(
            "Whether the app may show windows on top of other apps.", "Nothing to read: the risk is what it can show.", "Chat heads, screen dimmers, floating video; also fake login screens over banking apps.",
            Low, "Not a way to read data, but a classic way to trick you into typing it.", "Settings › Apps › Special app access › Display over other apps.")))),
        canGroup(
            "Draw over anything" to "Show windows above every app, including over sign-in screens.",
            "Hide what is underneath" to "Cover a button with something else so you tap what you don't mean to (tapjacking); Android blocks taps through overlays on sensitive screens.",
        ),
    ), if (!Special.Overlay.granted(c)) off(Special.Overlay) else null)

    fun installApps(c: Context) = Report(listOf(
        Group("State", listOf(item("Tattletale may install apps", Special.InstallApps.granted(c), info(
            "Whether the app may install other apps.", "Nothing to read: the risk is what it installs.", "App stores, browsers and file managers; also droppers that install malware.",
            Low, "Not a way to read data, but a way in for apps that can.", "Settings › Apps › Special app access › Install unknown apps.")))),
        canGroup("Install other apps" to "Ask Android to install any APK it downloads or carries; you still confirm each install."),
    ), if (!Special.InstallApps.granted(c)) off(Special.InstallApps) else null)

    fun writeSettings(c: Context): Report {
        val r = c.contentResolver
        val info = info("System settings an app with this switch can change.", "Your display and sound preferences.", "Brightness and ringtone apps.",
            Low, "Changes settings rather than reading data.", "Settings › Apps › Special app access › Modify system settings.")
        val now = listOf(
            "Screen brightness" to Settings.System.SCREEN_BRIGHTNESS, "Adaptive brightness" to Settings.System.SCREEN_BRIGHTNESS_MODE,
            "Screen timeout (ms)" to Settings.System.SCREEN_OFF_TIMEOUT, "Auto-rotate" to Settings.System.ACCELEROMETER_ROTATION,
            "Ringtone" to Settings.System.RINGTONE, "Haptic feedback" to Settings.System.HAPTIC_FEEDBACK_ENABLED,
        ).map { (k, v) -> item(k, Settings.System.getString(r, v), info) }
        return Report(listOf(Group("Settings it could change (current values)", now),
            canGroup("Change system settings" to "Brightness, timeout, rotation, ringtones, sounds; it cannot change secure settings.")),
            if (!Special.WriteSettings.granted(c)) off(Special.WriteSettings) else null)
    }

    fun exactAlarms(c: Context): Report {
        val am = c.getSystemService(AlarmManager::class.java)
        val next = am.nextAlarmClock
        val info = info("Your next alarm, which any app can read, and whether this app can wake the phone at exact times.",
            "When you wake up.", "Alarm, calendar and reminder apps; also apps that want to run on a precise schedule.",
            Personal, "Your next alarm reveals when you get up, and needs no permission at all.", "Settings › Apps › Special app access › Alarms & reminders.")
        return Report(listOf(
            Group("Readable by any app", listOf(item("Your next alarm", next?.let { at(it.triggerTime) } ?: "none set", info),
                item("Set by", next?.showIntent?.creatorPackage?.let { label(c, it) } ?: "—", info))),
            Group("State", listOf(item("Tattletale may set exact alarms", am.canScheduleExactAlarms(), info))),
            canGroup("Wake the phone at an exact time" to "Run at a precise moment even in Doze, to ring or remind; or to do anything else then."),
        ))
    }

    fun battery(c: Context): Report {
        val pm = c.getSystemService(PowerManager::class.java)
        val info = info("Whether the app is exempt from battery optimisation.", "Nothing to read: it changes how long the app may run.",
            "Messaging, navigation and fitness apps; also trackers that want to run all day.", Low,
            "Lets an app keep running, and collecting, in the background.", "Settings › Apps › (app) › Battery › Optimised.")
        val exempt = c.packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { pm.isIgnoringBatteryOptimizations(it.packageName) }
            .map { it.loadLabel(c.packageManager).toString() }.sorted()
        return Report(listOf(
            Group("Apps running without battery limits (${exempt.size})", listOf(item("Exempt", exempt.joinToString("\n").ifBlank { "none" }, info).copy(mono = false))),
            canGroup("Run in the background" to "Skip Doze and App Standby limits: keep syncing, tracking and listening while the screen is off."),
        ))
    }

}
