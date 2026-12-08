package dev.alsatianconsulting.tattletale

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Recycling
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.SettingsCell
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.SettingsSuggest
import androidx.compose.ui.graphics.vector.ImageVector

/** One row on the main screen. */
data class Category(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tier: Tier,
    /** Runtime permissions that unlock it (any granted is enough to read something). */
    val permissions: List<String> = emptyList(),
    /** A switch in Settings rather than a prompt. */
    val special: Special? = null,
    /** What the screen says above the values. */
    val blurb: String,
    val collect: suspend (Context) -> Report,
)


object Catalog {

    private val mediaPermissions = if (Build.VERSION.SDK_INT >= 33)
        listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.ACCESS_MEDIA_LOCATION)
    else listOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.ACCESS_MEDIA_LOCATION)

    private val nearbyPermissions = if (Build.VERSION.SDK_INT >= 31)
        listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    else listOf(Manifest.permission.ACCESS_FINE_LOCATION)

    val all: List<Category> = listOf(
        // ---- passive
        Category("identity", "Device Identity", "Android ID, ad ID, DRM ID and model", Icons.Outlined.PhoneAndroid, Tier.Passive,
            blurb = "The identifiers any app reads without asking, and the ones Android now refuses.",
            collect = { PassiveProbes.identity(it) }),
        Category("system", "System Info", "Build, kernel, boot time and settings", Icons.Outlined.Memory, Tier.Passive,
            blurb = "The exact firmware, when the phone last started, and settings any app can read.",
            collect = { PassiveProbes.system(it) }),
        Category("battery", "Battery & Power", "Charge, health, cycles and thermal state", Icons.Outlined.BatteryChargingFull, Tier.Passive,
            blurb = "Battery state, to the microampere-hour.", collect = { PassiveProbes.battery(it) }),
        Category("storage", "Storage", "Capacity, free space and volumes", Icons.Outlined.SdStorage, Tier.Passive,
            blurb = "Space to the byte, and every volume with its ID.", collect = { PassiveProbes.storage(it) }),
        Category("display", "Display", "Screen, density, refresh, brightness", Icons.Outlined.Tv, Tier.Passive,
            blurb = "The screen and how you have it set.", collect = { PassiveProbes.display(it) }),
        Category("audio", "Audio", "Connected headphones by name, and volumes", Icons.Outlined.Speaker, Tier.Passive,
            blurb = "Audio devices, including Bluetooth headphones by product name, with no Bluetooth permission.",
            collect = { PassiveProbes.audio(it) }),
        Category("cameras", "Cameras", "Camera lineup and specs", Icons.Outlined.CameraAlt, Tier.Passive,
            blurb = "Every camera and its specs. Listing them needs no permission on Android; only opening one does.",
            collect = { PassiveProbes.cameras(it) }),
        Category("locale", "Locale & Region", "Languages, region and time zone", Icons.Outlined.Language, Tier.Passive,
            blurb = "Where you are from and what you speak.", collect = { PassiveProbes.locale(it) }),
        Category("keyboards", "Keyboards", "Installed keyboards and their languages", Icons.Outlined.Keyboard, Tier.Passive,
            blurb = "Every keyboard and the languages you type in.", collect = { PassiveProbes.keyboards(it) }),
        Category("accessibility", "Accessibility", "Services on, and display settings", Icons.Outlined.AccessibilityNew, Tier.Passive,
            blurb = "Assistive services you use and how you set the screen.", collect = { PassiveProbes.accessibility(it) }),
        Category("motion", "Device Motion", "Live accelerometer, gyro and more", Icons.Outlined.ScreenRotation, Tier.Passive,
            blurb = "Two seconds of motion sensors, which need no permission at normal rates.", collect = { SpecialProbes.motion(it) }),
        Category("sensors", "Sensors", "Every sensor and its maker", Icons.Outlined.ViewInAr, Tier.Passive,
            blurb = "The full sensor list.", collect = { PassiveProbes.sensors(it) }),
        Category("network", "Network", "Interfaces, addresses, VPN and DNS", Icons.Outlined.Public, Tier.Passive,
            blurb = "Your addresses on every network, whether a VPN is up, and what Wi-Fi gives without location.",
            collect = { PassiveProbes.network(it) }),
        Category("telephony", "Telephony", "Carrier, country and SIM state", Icons.Outlined.SettingsCell, Tier.Passive,
            blurb = "Your carrier and where you are, with no Phone permission.", collect = { PassiveProbes.telephony(it) }),
        Category("graphics", "Graphics & Features", "GPU and the system's feature list", Icons.Outlined.DeveloperBoard, Tier.Passive,
            blurb = "The GPU and every feature the system declares.", collect = { PassiveProbes.graphics(it) }),
        Category("fonts", "Fonts", "Installed fonts", Icons.Outlined.TextFields, Tier.Passive,
            blurb = "Fonts on the system.", collect = { PassiveProbes.fonts(it) }),
        Category("install", "This App's Install", "When and where it came from", Icons.Outlined.Timer, Tier.Passive,
            blurb = "What every SDK inside an app learns about how it was installed.", collect = { PassiveProbes.ownInstall(it) }),
        Category("clipboard", "Clipboard", "Whether it holds something, and what kind", Icons.Outlined.ContentPaste, Tier.Passive,
            blurb = "Clipboard checks that show nothing to you.", collect = { SpecialProbes.clipboard(it) }),

        // ---- permission
        Category("location", "Location", "Position, Wi-Fi networks and cell towers", Icons.Outlined.MyLocation, Tier.Permission,
            permissions = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            blurb = "Location also unlocks the Wi-Fi network's name, nearby routers and cell tower IDs: each is a place.",
            collect = { PermissionProbes.location(it) }),
        Category("bluetooth", "Nearby Devices", "Paired and nearby Bluetooth devices", Icons.Outlined.Bluetooth, Tier.Permission,
            permissions = nearbyPermissions,
            blurb = "Your paired car, headphones and watch, and everything broadcasting nearby.", collect = { PermissionProbes.bluetooth(it) }),
        Category("phone", "Phone", "SIMs, phone number and network type", Icons.Outlined.SimCard, Tier.Permission,
            permissions = listOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_PHONE_NUMBERS),
            blurb = "Your subscriptions and, with Phone numbers, the number itself.", collect = { PermissionProbes.phone(it) }),
        Category("contacts", "Contacts", "Address book counts and accounts", Icons.Outlined.Contacts, Tier.Permission,
            permissions = listOf(Manifest.permission.READ_CONTACTS),
            blurb = "Everyone you know, and the accounts they sync to.", collect = { PermissionProbes.contacts(it) }),
        Category("calendar", "Calendar", "Calendars, accounts and events", Icons.Outlined.CalendarMonth, Tier.Permission,
            permissions = listOf(Manifest.permission.READ_CALENDAR),
            blurb = "Your calendars, their accounts, and your plans.", collect = { PermissionProbes.calendar(it) }),
        Category("photos", "Photos & Videos", "Library, cameras used, and where", Icons.Outlined.Photo, Tier.Permission,
            permissions = mediaPermissions,
            blurb = "Your library, the cameras that took it, and with media location, where each photo was taken.",
            collect = { PermissionProbes.media(it) }),
        Category("calls", "Calls & Messages", "Call log and text message counts", Icons.Outlined.Call, Tier.Permission,
            permissions = listOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_SMS),
            blurb = "Who you call and text, and since when.", collect = { PermissionProbes.callsAndMessages(it) }),
        Category("activity", "Physical Activity", "Steps since the phone started", Icons.Outlined.DirectionsWalk, Tier.Permission,
            permissions = listOf(Manifest.permission.ACTIVITY_RECOGNITION),
            blurb = "The step counter.", collect = { PermissionProbes.activity(it) }),
        Category("accounts", "Accounts", "Accounts and the services behind them", Icons.Outlined.Person, Tier.Permission,
            permissions = listOf(Manifest.permission.GET_ACCOUNTS),
            blurb = "Accounts on the phone. The account types are readable without asking.", collect = { PermissionProbes.accounts(it) }),

        Category("camera", "Camera", "A photo taken without you seeing it", Icons.Outlined.CameraAlt, Tier.Permission,
            permissions = listOf(Manifest.permission.CAMERA),
            blurb = "Camera access lets an app take a picture whenever it is open. Tattletale takes one frame, measures it and discards it.",
            collect = { CaptureProbes.camera(it) }),
        Category("microphone", "Microphone", "Sound recorded without a prompt each time", Icons.Outlined.Mic, Tier.Permission,
            permissions = listOf(Manifest.permission.RECORD_AUDIO),
            blurb = "Microphone access lets an app record whenever it is open. Tattletale records three seconds, measures them and discards them.",
            collect = { CaptureProbes.microphone(it) }),
        Category("bodysensors", "Body Sensors", "Heart rate", Icons.Outlined.MonitorHeart, Tier.Permission,
            permissions = listOf(Manifest.permission.BODY_SENSORS),
            blurb = "Heart rate and other body sensors.", collect = { CaptureProbes.bodySensors(it) }),
        Category("health", "Health Data", "What Health Connect hands over", Icons.Outlined.HealthAndSafety, Tier.Permission,
            special = Special.Health,
            blurb = "Each health record type is its own switch in Health Connect. Allow some to see exactly what an app with them reads.",
            collect = { HealthProbe.report(it) }),
        // ---- special app access (switches in Settings)
        Category("notifaccess", "Notification Access", "Every notification from every app", Icons.Outlined.NotificationsActive, Tier.SpecialAccess,
            special = Special.Notifications,
            blurb = "A notification listener reads every notification as it arrives: messages, codes, emails.",
            collect = { SpecialAccessProbes.notifications(it) }),
        Category("a11y", "Accessibility", "The screen of every app, and every tap", Icons.Outlined.AccessibilityNew, Tier.SpecialAccess,
            special = Special.Accessibility,
            blurb = "An accessibility service reads what is on screen in every app and can act for you.",
            collect = { SpecialAccessProbes.accessibility(it) }),
        Category("allfiles", "All Files Access", "Every file in shared storage", Icons.Outlined.FolderOpen, Tier.SpecialAccess,
            special = Special.AllFiles,
            blurb = "All-files access reads documents, downloads and every app's exports.",
            collect = { SpecialAccessProbes.allFiles(it) }),
        Category("dnd", "Do Not Disturb Access", "Your quiet hours and who gets through", Icons.Outlined.DoNotDisturbOn, Tier.SpecialAccess,
            special = Special.Dnd,
            blurb = "Do Not Disturb access reads and changes your interruption rules.",
            collect = { SpecialAccessProbes.dnd(it) }),
        Category("admin", "Device Admin", "Unlock attempts, lock and wipe", Icons.Outlined.AdminPanelSettings, Tier.SpecialAccess,
            special = Special.DeviceAdmin,
            blurb = "A device admin app sees failed unlocks and can lock or erase the phone.",
            collect = { SpecialAccessProbes.deviceAdmin(it) }),
        Category("alarms", "Alarms & Reminders", "Your next alarm, and exact wake-ups", Icons.Outlined.Alarm, Tier.SpecialAccess,
            special = Special.ExactAlarms,
            blurb = "Your next alarm is readable by any app; this switch lets an app wake the phone at exact times.",
            collect = { SpecialAccessProbes.exactAlarms(it) }),
        Category("batteryopt", "Unrestricted Battery", "Which apps run in the background", Icons.Outlined.BatteryAlert, Tier.SpecialAccess,
            special = Special.Battery,
            blurb = "Apps exempt from battery limits keep running, and collecting, all day.",
            collect = { SpecialAccessProbes.battery(it) }),
        Category("overlay", "Display Over Other Apps", "Windows on top of anything", Icons.Outlined.Layers, Tier.SpecialAccess,
            special = Special.Overlay,
            blurb = "Drawing over other apps: chat heads, and fake sign-in screens.", collect = { SpecialAccessProbes.overlay(it) }),
        Category("installapps", "Install Unknown Apps", "Installing apps from outside a store", Icons.Outlined.InstallMobile, Tier.SpecialAccess,
            special = Special.InstallApps,
            blurb = "Installing other apps.", collect = { SpecialAccessProbes.installApps(it) }),
        Category("writesettings", "Modify System Settings", "Brightness, timeout, ringtones", Icons.Outlined.SettingsSuggest, Tier.SpecialAccess,
            special = Special.WriteSettings,
            blurb = "Changing system settings.", collect = { SpecialAccessProbes.writeSettings(it) }),

        // ---- special and clever
        Category("apps", "Installed Apps", "Every app, its source and install time", Icons.Outlined.Apps, Tier.Special,
            blurb = "The full app list, which an app gets at install with no prompt.", collect = { SpecialProbes.apps(it) }),
        Category("appprobe", "Installed Apps Probe", "What naming apps in a manifest reveals", Icons.Outlined.ManageSearch, Tier.Special,
            blurb = "No permission needed: an app names other apps and learns which you have.", collect = { AppProbe.report(it) }),
        Category("usage", "App Usage", "Time in each app this week", Icons.Outlined.History, Tier.SpecialAccess,
            special = Special.Usage,
            blurb = "What an app with Usage access learns about your days.", collect = { SpecialProbes.usage(it) }),
        Category("webview", "WebView Fingerprint", "What a page inside an app sees", Icons.Outlined.Fingerprint, Tier.Special,
            blurb = "Browser-style fingerprinting from inside an app.", collect = { SpecialProbes.webview(it) }),
        Category("survivors", "Reinstall Survivors", "What stays when you delete an app", Icons.Outlined.Recycling, Tier.Special,
            blurb = "Values an app gets back after you delete and reinstall it.", collect = { SpecialProbes.survivors(it) }),

        // ---- Android permissions
        Category("perm_how", "How Permissions Work", "Install-time, runtime, special, system", Icons.Outlined.HelpOutline, Tier.Permissions,
            blurb = "What each kind of permission is, and what granting one means.", collect = { Perms.explainer() }),
        Perms.all.first { it.id == "perm_location" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.MyLocation, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_camera" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.CameraAlt, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_microphone" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.Mic, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_contacts" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.Contacts, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_calendar" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.CalendarMonth, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_phone" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.SimCard, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_calllog" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.Call, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_sms" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.Sms, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_media" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.Photo, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_nearby" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.Bluetooth, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_body" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.MonitorHeart, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_activity" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.DirectionsWalk, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_notifications" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.Notifications, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_health" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.HealthAndSafety, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_special" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.AdminPanelSettings, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Perms.all.first { it.id == "perm_install" }.let { g -> Category(g.id, g.title, g.subtitle, Icons.Outlined.InstallMobile, Tier.Permissions,
            blurb = g.how, collect = { Perms.report(it, g) }) },
        Category("perm_all", "Every Other Permission", "All the rest this phone defines", Icons.Outlined.List, Tier.Permissions,
            blurb = "Hundreds more, with Android's own descriptions, grouped by who can hold them.", collect = { Perms.everything(it) }),
    )

    fun byId(id: String) = all.first { it.id == id }

}
