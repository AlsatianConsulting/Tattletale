package dev.alsatianconsulting.tattletale

import dev.alsatianconsulting.tattletale.Tracking.Fingerprint
import dev.alsatianconsulting.tattletale.Tracking.Identifier
import dev.alsatianconsulting.tattletale.Tracking.Low
import dev.alsatianconsulting.tattletale.Tracking.Personal

/**
 * What each value is, what it links to, what resets it, what it is used for
 * and how far it tracks you: the text behind every (i). Kept in one place so
 * the same value reads the same wherever it appears.
 */
object Infos {

    // ---- identifiers -------------------------------------------------------

    val androidId = Info(
        what = "Settings.Secure.ANDROID_ID (the SSAID): a 64-bit number Android gives each app.",
        correlates = "Since Android 8 it is one value per app-signing key, per user, per phone: every app from the same developer sees the same value, so they can join what each knows about you.",
        resets = "A factory reset. Uninstalling and reinstalling the app gives it back the same value.",
        uses = "Fraud and abuse checks, counting devices, recognising a phone after a reinstall, linking a developer's apps.",
        tracking = Identifier,
        why = "Survives reinstalls and is shared across a developer's apps; only a factory reset changes it.",
    )
    val adId = Info(
        what = "The Google advertising ID, from Google Play services. Apps declare AD_ID to read it; there is no prompt.",
        correlates = "The same value in every app on the phone, and in ad networks' records of those apps.",
        resets = "You can reset or delete it in Settings › Privacy › Ads. Deleted, apps read all zeros.",
        uses = "Ad targeting, measuring which ad led to an install, building cross-app profiles.",
        tracking = Identifier,
        why = "Built for cross-app tracking: one value, every app, until you reset it.",
    )
    val drmId = Info(
        what = "The Widevine DRM device ID (MediaDrm deviceUniqueId), used for licensed video playback.",
        correlates = "Tied to the phone's DRM keys. Older Android versions gave every app the same value, linking them all; on Android 16 (checked on a Pixel 7) each app gets its own, which still comes back unchanged after a reinstall.",
        resets = "A factory reset, on most phones; on some, nothing short of re-provisioning the DRM keys.",
        uses = "Streaming apps' licence checks, and fingerprinting SDKs that want an ID ads settings cannot reset.",
        tracking = Identifier,
        why = "Hardware-backed, unaffected by ad settings or reinstalling, and needs no permission; on older Android it also links every app.",
    )
    val serial = Info(
        what = "The hardware serial number and IMEI. Since Android 10 ordinary apps are refused both.",
        correlates = "The phone itself, in carrier, warranty and theft records.",
        resets = "Never.",
        uses = "Device management by employers; nothing an ordinary app can do now.",
        tracking = Identifier,
        why = "Permanent, but Android refuses it to apps; shown so you can see the refusal.",
    )
    val bootTime = Info(
        what = "When the phone last started, worked out from the time since boot.",
        correlates = "Every app on the phone computes the same instant, to the second.",
        resets = "Each reboot.",
        uses = "Joining sessions from different apps on the same phone until it next restarts; spotting emulators.",
        tracking = Fingerprint,
        why = "Shared by every app until a reboot, so it links them for days or weeks; it does not last.",
    )
    val bootCount = Info(
        what = "Settings.Global.BOOT_COUNT: how many times the phone has started since setup.",
        correlates = "The same in every app; with the boot time it nearly singles out the phone.",
        resets = "Factory reset; otherwise it only goes up.",
        uses = "Device fingerprinting, emulator detection.",
        tracking = Fingerprint,
        why = "Readable by any app and rarely shared by two phones.",
    )
    val deviceName = Info(
        what = "The phone's name, as set in Settings › About phone, and used for Bluetooth and hotspot.",
        correlates = "Often your own name (\"Alex's Pixel\"); the same name nearby devices see over Bluetooth.",
        resets = "When you rename the phone.",
        uses = "Few legitimate ones in an app; it reveals the owner's name.",
        tracking = Personal,
        why = "Frequently contains a real name, and any app can read it.",
    )
    val buildModel = Info(
        what = "What the system says the phone is: maker, brand, model, codename, board.",
        correlates = "Every phone of the same model; narrows you from all phones to one model.",
        resets = "Never (a different ROM can change it).",
        uses = "Crash reports, compatibility, ad targeting by device price, fingerprinting.",
        tracking = Fingerprint,
        why = "Shared by everyone with the same model; one piece of a fingerprint.",
    )
    val buildFingerprint = Info(
        what = "Build.FINGERPRINT and its parts: the exact firmware build, its date and security patch.",
        correlates = "Everyone on the same model running the same update.",
        resets = "Each system update.",
        uses = "Bug reports, vulnerability checks, fingerprinting, spotting rooted or custom ROMs.",
        tracking = Fingerprint,
        why = "Narrows a model down to people on one update; changes monthly.",
    )
    val kernel = Info(
        what = "The Linux kernel's version string, with the build host and date.",
        correlates = "The firmware build; custom kernels are near-unique.",
        resets = "System updates.",
        uses = "Exploit targeting, root detection, fingerprinting.",
        tracking = Fingerprint,
        why = "Mostly identifies the firmware; a custom kernel identifies its user.",
    )
    val devSettings = Info(
        what = "Whether developer options, USB debugging, or wireless debugging are on.",
        correlates = "Your habits: few people enable them.",
        resets = "When you turn them off.",
        uses = "Banking and game anti-tamper checks, fraud scoring.",
        tracking = Fingerprint,
        why = "A rare setting narrows a fingerprint; it also gets you treated as suspect.",
    )

    // ---- hardware and state ------------------------------------------------

    val battery = Info(
        what = "Battery level, charge in microampere-hours, temperature, voltage, health and charge cycles.",
        correlates = "Every app reading at the same moment sees the same level and charge to the unit.",
        resets = "Continuously; cycles only go up.",
        uses = "Power-saving behaviour; linking two apps' sessions that happen at the same moment; device age from cycles.",
        tracking = Fingerprint,
        why = "The exact charge counter links apps over minutes; cycle count says how old and used the phone is.",
    )
    val storageTotal = Info(
        what = "Storage capacity and free space, to the byte.",
        correlates = "Free space to the byte is the same in every app at that moment, and changes slowly.",
        resets = "Free space changes as files come and go.",
        uses = "Warning before a large download; fingerprinting.",
        tracking = Fingerprint,
        why = "Exact free bytes link apps over hours; total bytes narrows the model.",
    )
    val volumes = Info(
        what = "Storage volumes: internal, SD cards, USB drives, with their labels and IDs.",
        correlates = "An SD card's volume ID follows the card between phones.",
        resets = "Reformatting the card.",
        uses = "File pickers; fingerprinting via the card's ID.",
        tracking = Fingerprint,
        why = "A removable card's ID is near-unique and needs no permission.",
    )
    val display = Info(
        what = "Screen size in pixels, density, refresh rates, HDR support, the notch, brightness and dark mode.",
        correlates = "The model; brightness and font scale add your settings.",
        resets = "When you change those settings.",
        uses = "Layout, and browser-style fingerprinting.",
        tracking = Fingerprint,
        why = "Mostly the model; personal settings narrow it.",
    )
    val audioDevices = Info(
        what = "Audio inputs and outputs the phone knows: speakers, mics, and connected headphones by product name.",
        correlates = "Your Bluetooth headphones' name, often a product name and sometimes your own name.",
        resets = "When the device disconnects.",
        uses = "Routing audio; detecting that you use particular headphones or a car.",
        tracking = Personal,
        why = "Reveals the gear you own and when it is connected, without the Bluetooth permission.",
    )
    val volume = Info(
        what = "Ringer mode and volume per stream.",
        correlates = "Your habits; the same in every app.",
        resets = "When you change them.",
        uses = "Adjusting sounds; a small fingerprint signal.",
        tracking = Low,
        why = "Changes often and many people share values.",
    )
    val locale = Info(
        what = "Your languages in order, region, time zone, 12/24-hour clock and units.",
        correlates = "Where you live and what you speak; the same in every app.",
        resets = "When you change them, or travel.",
        uses = "Showing the right language and time; ad targeting; fingerprinting.",
        tracking = Personal,
        why = "Narrows you to a region and language group, and an unusual list narrows a lot.",
    )
    val keyboards = Info(
        what = "Keyboards installed and enabled, the default one, and their languages.",
        correlates = "Third-party keyboards and extra languages are personal and rare.",
        resets = "When you change keyboards.",
        uses = "Fingerprinting; inferring languages you type in.",
        tracking = Personal,
        why = "An unusual keyboard or language is rare and reveals background.",
    )
    val accessibility = Info(
        what = "Accessibility services turned on, and settings like font size, contrast and animations.",
        correlates = "Disabilities or needs: screen readers, switch access, magnification.",
        resets = "When you change them.",
        uses = "Adapting the interface; also, sadly, profiling and detecting automation.",
        tracking = Personal,
        why = "Can reveal a disability, which is sensitive, and is rare enough to fingerprint.",
    )
    val sensors = Info(
        what = "Every sensor the phone has: its name, maker, resolution, range and power.",
        correlates = "The model; the exact sensor parts can tell variants apart.",
        resets = "Never.",
        uses = "Motion features; fingerprinting.",
        tracking = Fingerprint,
        why = "A sensor list narrows the model and variant.",
    )
    val sensorLive = Info(
        what = "Live motion sensor readings. No permission is needed for motion sensors at normal rates.",
        correlates = "Each phone's factory calibration leaves a tiny, fixed error; research (SensorID, 2019) showed it singles out a phone.",
        resets = "Not even a factory reset.",
        uses = "Games and step counting; inferring what you do, and even taps on the screen.",
        tracking = Identifier,
        why = "Calibration error is a hardware fingerprint that survives everything.",
    )
    val camera = Info(
        what = "Cameras and their specs: which way each faces, resolution, focal lengths, sensor size. No permission needed to list them.",
        correlates = "The model, very precisely.",
        resets = "Never.",
        uses = "Picking a camera; fingerprinting.",
        tracking = Fingerprint,
        why = "Narrows the exact model and variant without asking.",
    )
    val gpu = Info(
        what = "The graphics chip and driver: OpenGL renderer, vendor, version, and the system's feature list.",
        correlates = "The model and its firmware.",
        resets = "Driver updates.",
        uses = "Graphics settings; fingerprinting.",
        tracking = Fingerprint,
        why = "Shared by a model, so one piece of a fingerprint.",
    )
    val features = Info(
        what = "Hardware and software features the system declares (NFC, UWB, fingerprint reader…).",
        correlates = "The model.",
        resets = "Never.",
        uses = "Turning features on; fingerprinting.",
        tracking = Fingerprint,
        why = "The list is long and model-specific.",
    )
    val fonts = Info(
        what = "Fonts installed on the system.",
        correlates = "The firmware, plus any fonts you or your apps added.",
        resets = "System updates.",
        uses = "Text rendering; browser fingerprinting has long used the font list.",
        tracking = Fingerprint,
        why = "Usually the firmware's, but any addition is rare.",
    )
    val voices = Info(
        what = "Text-to-speech engines and their installed voices and languages.",
        correlates = "Languages you downloaded voices for.",
        resets = "When you add or remove voices.",
        uses = "Reading text aloud; fingerprinting.",
        tracking = Fingerprint,
        why = "Extra voices are rare and point to languages.",
    )

    // ---- network and phone -------------------------------------------------

    val ip = Info(
        what = "The phone's addresses on each network interface: Wi-Fi, mobile, VPN.",
        correlates = "The local network; an IPv6 address on mobile data is often public and stays for a while.",
        resets = "Reconnecting, or the network's lease ending.",
        uses = "Networking; linking apps' traffic and placing you on a network.",
        tracking = Fingerprint,
        why = "A public IPv6 address can identify the phone to every server for hours or days.",
    )
    val mac = Info(
        what = "Hardware (MAC) addresses. Android has returned 02:00:00:00:00:00 or nothing to apps since 6.0 and 11.",
        correlates = "The radio itself.",
        resets = "Never (and Wi-Fi uses a random one per network).",
        uses = "Nothing an app can do now.",
        tracking = Identifier,
        why = "Permanent, but refused to apps; shown so you can see the refusal.",
    )
    val vpn = Info(
        what = "Whether a VPN is up, the network type, whether it is metered, its DNS servers and proxy.",
        correlates = "Your network setup; a VPN or private DNS is a choice few make.",
        resets = "When you connect elsewhere.",
        uses = "Avoiding large downloads on mobile data; detecting VPNs to block or flag them.",
        tracking = Fingerprint,
        why = "Reveals privacy tools you use and narrows a fingerprint.",
    )
    val wifiPassive = Info(
        what = "What Wi-Fi tells an app without location: signal strength, link speed, frequency. Network name and BSSID are hidden.",
        correlates = "Roughly where you sit relative to the router.",
        resets = "Continuously.",
        uses = "Network quality checks.",
        tracking = Low,
        why = "Changes constantly; the identifying parts are hidden without location.",
    )
    val carrier = Info(
        what = "Your carrier and SIM country, and the network you are on, by name and code (MCC/MNC).",
        correlates = "Your carrier and country; when it differs from the SIM's, you are roaming.",
        resets = "Changing SIM or travelling.",
        uses = "Carrier-specific features, fraud checks, travel detection, ad targeting.",
        tracking = Personal,
        why = "Reveals where you live and when you travel, without asking.",
    )

    // ---- permission-gated ----------------------------------------------------

    val location = Info(
        what = "Your position from GPS, Wi-Fi and cell towers, with accuracy, altitude, speed and heading.",
        correlates = "Your home, work and everywhere you go; a few points identify most people.",
        resets = "Never: places stay yours.",
        uses = "Maps and weather; sold location data feeds ad and data brokers.",
        tracking = Identifier,
        why = "Home and work locations alone single out most people.",
    )
    val bssid = Info(
        what = "The connected Wi-Fi network's name (SSID) and router address (BSSID), and nearby networks from a scan.",
        correlates = "Router addresses are in public databases (WiGLE, Google, Apple) with their location.",
        resets = "Moving.",
        uses = "Locating you without GPS; recognising home and work.",
        tracking = Identifier,
        why = "A router's address is a location, and your home router is your home.",
    )
    val cells = Info(
        what = "Cell towers in view: their IDs, the area code, the radio type, and signal strength.",
        correlates = "Tower IDs are in public databases (OpenCellID) with their location.",
        resets = "Moving.",
        uses = "Locating you without GPS; network diagnostics.",
        tracking = Identifier,
        why = "Each tower ID is a place.",
    )
    val gnss = Info(
        what = "Satellites the GPS receiver sees, by system, with signal strength.",
        correlates = "Where you are and whether you are indoors.",
        resets = "Continuously.",
        uses = "GPS status displays; indoor detection.",
        tracking = Low,
        why = "Satellite views say little on their own.",
    )
    val btBonded = Info(
        what = "Bluetooth devices paired with the phone, by name and address, and the phone's own Bluetooth name.",
        correlates = "Your car, headphones, watch, and their addresses, which other phones near you also see.",
        resets = "Unpairing.",
        uses = "Connecting accessories; recognising you by your gear; linking you to people whose devices you paired.",
        tracking = Identifier,
        why = "Paired devices' addresses are stable and seen in the street by any scanner.",
    )
    val btScan = Info(
        what = "Bluetooth devices near you, from a scan: their addresses, names and signal strength.",
        correlates = "Beacons in shops, other people's devices, trackers.",
        resets = "Moving.",
        uses = "Finding accessories; location by retail beacons; proximity to other people.",
        tracking = Identifier,
        why = "Beacons are fixed places, and devices around you show who you are near.",
    )
    val phoneState = Info(
        what = "Subscriptions (SIMs and eSIMs), their carrier and display names, the radio technology, and with a further permission the phone number.",
        correlates = "Your phone number links you to every account and contact list that holds it.",
        resets = "Changing number.",
        uses = "Telephony apps; verifying you; linking you to your number.",
        tracking = Identifier,
        why = "A phone number is one of the most stable identifiers a person has.",
    )
    val contacts = Info(
        what = "Your contacts: names, numbers, emails, the accounts they sync to, and when they changed.",
        correlates = "Your social graph: uploaded, it links you to everyone you know and them to you.",
        resets = "Never.",
        uses = "Finding friends on a service; building shadow profiles of people who never joined.",
        tracking = Personal,
        why = "Exposes other people as much as you.",
    )
    val calendar = Info(
        what = "Calendars, the accounts they belong to (often email addresses), and events with times and places.",
        correlates = "Your email accounts, routine and plans.",
        resets = "Never.",
        uses = "Scheduling features; inferring your routine.",
        tracking = Identifier,
        why = "Calendar account names are usually your email addresses.",
    )
    val media = Info(
        what = "Photos and videos: counts, dates, the cameras that took them, and with media location, where.",
        correlates = "Your history of places and the devices you have owned.",
        resets = "Never.",
        uses = "Galleries and editors; location history from photos.",
        tracking = Personal,
        why = "Photo locations rebuild years of where you have been.",
    )
    val callLog = Info(
        what = "Calls and messages: who, when, how long.",
        correlates = "Your relationships and their timing.",
        resets = "Never.",
        uses = "Dialers and backup apps; profiling.",
        tracking = Personal,
        why = "Reveals who you talk to and when.",
    )
    val activity = Info(
        what = "Steps since the phone started, and other activity-recognition data.",
        correlates = "Your routine and health.",
        resets = "Each reboot.",
        uses = "Fitness tracking; insurance and health profiling.",
        tracking = Personal,
        why = "Health and routine data is sensitive.",
    )
    val accounts = Info(
        what = "Accounts on the phone (Google, work, apps). Since Android 8 an app sees only its own unless you grant it.",
        correlates = "Your email addresses and services.",
        resets = "Removing the account.",
        uses = "Sign-in; linking you across services.",
        tracking = Identifier,
        why = "Account names are usually email addresses.",
    )

    // ---- special access ----------------------------------------------------

    val apps = Info(
        what = "Every app installed, with who installed it and when, and when it last updated.",
        correlates = "Install times across dozens of apps are unique to you; the apps themselves reveal religion, health, sexuality, money.",
        resets = "Factory reset.",
        uses = "Launchers and antivirus; ad targeting; fingerprinting; spotting rivals' apps.",
        tracking = Identifier,
        why = "The list with its install times is near-unique and very revealing.",
    )
    /** An app found by naming it: what having it suggests. */
    fun appProbe(means: String) = Info(
        what = "Whether this app is installed, learned by naming its package in the manifest's <queries>. No permission and no prompt.",
        correlates = means,
        resets = "Uninstalling the app.",
        uses = "Ad SDKs and data brokers profile people by their apps; banks and games check for rooting tools; apps check for rivals.",
        tracking = Personal,
        why = "Which apps you have says what you do, believe and want, and the check is invisible.",
    )

    val usage = Info(
        what = "How long and when you used each app.",
        correlates = "Your daily routine and interests.",
        resets = "Kept by Android for days to years.",
        uses = "Screen time tools; profiling.",
        tracking = Personal,
        why = "A detailed record of your behaviour.",
    )
    val webview = Info(
        what = "What a web page shown inside an app learns: the user agent (with model and build), screen, languages, time zone, cores, memory, and canvas and WebGL rendering hashes.",
        correlates = "The same values a website sees in the phone's browser; canvas and WebGL hashes differ subtly between devices.",
        resets = "System and WebView updates.",
        uses = "Ad and analytics SDKs fingerprinting inside apps; fraud checks.",
        tracking = Fingerprint,
        why = "Together these narrow the phone to a small crowd, without any permission.",
    )
    val clipboard = Info(
        what = "Whether the clipboard holds something, and its type. Reading it shows a notice on Android 12 and later, and only the app in front can read it.",
        correlates = "Whatever you copied: passwords, addresses, codes.",
        resets = "When you copy something else.",
        uses = "Paste; some apps have read it on every launch.",
        tracking = Personal,
        why = "May hold anything, including passwords.",
    )
    val ownInstall = Info(
        what = "This app's own install: when, from where (Play Store, sideload, another store), and with what signature.",
        correlates = "The install source and first-install time are the same for every SDK in the app.",
        resets = "Reinstalling.",
        uses = "Attribution (which ad led to the install), piracy checks.",
        tracking = Fingerprint,
        why = "The install time is to the millisecond, and SDKs report it.",
    )
}
