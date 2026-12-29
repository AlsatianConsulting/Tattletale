# Tattletale

<img src="branding/icon-512.png" width="128" alt="Tattletale icon">

Tattletale shows what any app on your Android phone can learn about you: the real identifiers and values this phone hands over, grouped by what an app needs to get them, and how far each one can follow you.

<img src="docs/screenshots/01-home.png" width="200"> <img src="docs/screenshots/10-device-identity.png" width="200"> <img src="docs/screenshots/11-info-sheet.png" width="200"> <img src="docs/screenshots/30-notification-access.png" width="200"> <img src="docs/screenshots/51-perm-special-access.png" width="200">

Screenshots are from Android's emulator, with made-up contacts and a public landmark as the location. More in the [wiki](https://github.com/AlsatianConsulting/Tattletale/wiki).

## What it does

The main screen lists 32 categories in three tiers, then a fourth section on Android's permissions:

- **Passive** (green): read by any app with no prompt and nothing for you to approve. The Android ID, the advertising ID, the Widevine DRM ID, the exact firmware, when the phone last started and how many times, battery charge to the microampere-hour, storage to the byte, connected headphones by name, cameras and their specs, keyboards and their languages, accessibility services, live motion sensors, network addresses and VPN state, carrier and country, the GPU, fonts, how this app was installed, and whether the clipboard holds something.
- **Needs Permission** (orange): behind a runtime prompt. Location (with the Wi-Fi network, nearby routers and cell tower IDs it unlocks), nearby and paired Bluetooth devices, SIMs and phone number, contacts, calendars, photos (the cameras that took them, and with media location, where), calls and messages, steps, accounts, **camera** (one frame taken and measured, then discarded), **microphone** (three seconds recorded and measured, then discarded), body sensors, and **health data** (every Health Connect type you allow, for the last 30 days: how many records, the latest value, and which apps wrote them).
- **Special App Access** (purple): each switch in Settings › Apps › Special app access, with what an app that has it can see, send and do, and the real data once you turn it on for Tattletale: **Notification Access** (every notification in the shade, and each one as it arrives or is dismissed, with its text and buttons), **Accessibility** (the text of the last screen read in another app, and each window change, tap and text change), **All Files Access** (every file in shared storage by kind, the most recently changed), **App Usage**, **Do Not Disturb Access** (your quiet-hours rules and who gets through), **Device Admin** (encryption, active admins, failed unlock attempts), **Alarms & Reminders** (your next alarm, which any app can read), **Unrestricted Battery** (every app exempt from battery limits), **Display Over Other Apps**, **Install Unknown Apps**, **Modify System Settings**. Each has a Turn off button. What the notification and accessibility services see is kept in memory only, never saved.
- **Advanced** (pink): special access and clever uses of public APIs. Every installed app with its source and install time, an installed-apps probe (what an app learns with no permission by naming apps in its manifest: dating, health, religion, money, privacy tools, rooting tools, social, work), app usage this week, what a web page inside an app sees (user agent, canvas, WebGL and audio fingerprints), and the values an app gets back after you delete and reinstall it.

- **Android Permissions** (blue): every permission this phone defines, read from Android itself and grouped the way it is granted. **How Permissions Work** explains install-time, runtime, special-access and system-only permissions and what "granted" means. Then a screen per runtime group (Location, Camera, Microphone, Contacts, Calendar, Phone, Call Logs, SMS, Photos/Video/Music, Nearby Devices, Body Sensors, Physical Activity, Notifications), Health Connect (one permission per data type, read and write), Special Access (notification listener, accessibility, keyboards, autofill, VPN, device admin, all files, usage, overlay, install apps…), Install-Time (INTERNET, AD_ID, QUERY_ALL_PACKAGES…), and **Every Other Permission** (the rest, with Android's own descriptions, grouped by who can hold them: about 2,000 on a Pixel 7). Each screen opens with what an app can do once the permission is granted; each permission shows its protection level and which installed apps ask for it and hold it. Service grants (notification listener, accessibility, keyboard, autofill, VPN, device admin) show which apps offer one and which are switched on.

Each category opens a screen of the actual values. Every value has an **(i)** that says:

- what it is;
- what it links to (the same value in other apps, your account, the hardware);
- what resets it;
- what apps and SDKs commonly use it for;
- how far it tracks you: **a lasting identifier**, **adds to a fingerprint**, **reveals something about you**, or **little use for tracking**, with why.

A coloured dot beside each value shows the same at a glance.

The share button builds a JSON report of everything Tattletale can read right now and hands it to the share sheet. Nothing is sent otherwise: Tattletale has no internet permission. Captures (a camera frame, three seconds of sound) are measured and discarded; notification and accessibility events are kept in memory only.

## How to use it

Open it and tap any row. A row with a lock needs a permission or a setting: open it and tap **Allow** (or **Open Settings** for Usage access) to see exactly what an app gets once you say yes. Revoke it again in Settings › Apps › Tattletale. Tap **(i)** on any value for what it means. **Read again** (top right) reads the values afresh.

## Install

Requires Android 10 (API 29) or later. Download the APK and `SHA256SUMS.txt` from the [latest release](https://github.com/AlsatianConsulting/Tattletale/releases/latest), or build it:

```
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/Tattletale-debug-*.apk
```

### If the install fails

- `INSTALL_FAILED_UPDATE_INCOMPATIBLE`: a build signed with another key is installed. `adb uninstall dev.alsatianconsulting.tattletale`, then install again.
- `INSTALL_FAILED_OLDER_SDK`: the phone is older than Android 10.
- The build cannot find the Android SDK: put `sdk.dir=/path/to/Android/sdk` in `local.properties`.

## Limits

- Values are what this phone gives this app. Some differ per app by design (the Android ID differs between developers; on Android 16 the Widevine ID differs between apps, checked by installing a second copy with `-PidSuffix=.second`).
- The hardware serial, IMEI, ICCID and IMSI are refused to ordinary apps since Android 10; Tattletale shows the refusal.
- Bluetooth scans for 6 s and satellites are listened for 4 s; more may be around.
- Photo cameras and locations are read from the newest 200 photos.

## Privacy

Everything is read on the phone and shown on the phone. Tattletale has no internet permission, keeps nothing between runs, and makes a report only when you tap Share.

## License

Apache-2.0. © Alsatian Consulting, LLC.
