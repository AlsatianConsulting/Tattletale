# Release notes

## 1.0.0 (2026-12-08)

The first release. Tattletale shows what any app on an Android phone can learn about you: the real values this phone hands over, grouped by what an app needs to get them, and how far each one can follow you.

### What it shows

- **Passive** (no prompt, nothing to approve): the Android ID, the advertising ID, the Widevine DRM ID; the exact firmware, when the phone last started and how many times; battery charge to the microampere-hour; storage to the byte; connected headphones by name; camera specs; keyboards and their languages; accessibility services in use; live motion sensors; network addresses and VPN state; carrier and country; the GPU and feature list; fonts; how the app was installed; whether the clipboard holds something.
- **Needs Permission** (a runtime prompt): location, with the Wi-Fi networks and cell towers it unlocks; nearby and paired Bluetooth devices; SIMs and phone number; contacts; calendars; photos, the cameras that took them and where; calls and texts; steps; accounts; a camera frame and three seconds of sound (measured, then discarded); body sensors; Health Connect data by type for the last 30 days.
- **Special App Access** (switches in Settings): notification access (every notification as it arrives), accessibility (the text of other apps' screens and what you tap), all files, app usage, Do Not Disturb, device admin (including failed unlock attempts), alarms (your next alarm, which any app can read), unrestricted battery, drawing over apps, installing apps, modifying system settings. Each with a Turn off button.
- **Advanced**: the full installed-apps list with install times; an installed-apps probe (what an app learns with no permission by naming apps in its manifest); what a web page inside an app sees (user agent, canvas, WebGL and audio fingerprints); the values an app gets back after you delete and reinstall it.
- **Android Permissions**: every permission the phone defines (about 2,000 on a Pixel 7), grouped the way Android grants them, each with what an app can do once it is granted, its protection level, and which installed apps ask for it and hold it.

Every value has an **(i)**: what it is, what it links to, what resets it, what it is commonly used for, and a tracking verdict (a lasting identifier, adds to a fingerprint, reveals something about you, or little use for tracking).

### Checked on

A Pixel 7 on Android 16: every screen, with each permission and switch turned on and off again. Reinstall survivors were confirmed by uninstalling and reinstalling (the Android ID, ad ID, Widevine ID, boot time and count and build fingerprint came back identical). On Android 16 the Widevine ID differs between apps (checked with a second copy).

### Privacy

No internet permission. Nothing is sent anywhere; a JSON report is made only when you tap Share. Camera and microphone captures are measured and discarded; what the notification and accessibility services see is kept in memory only.

### Install

Android 10 or later. `Tattletale-release-1.0.0-*.apk`, signed with the Alsatian Consulting release key (certificate SHA-256 `ae:be:54:0c:a2:d6:3a:7a:47:e5:ad:ef:d3:a9:be:4c:06:45:92:46:2e:3e:a1:82:dd:98:7d:12:69:b8:a2:03`). Check the file against `SHA256SUMS.txt`.
