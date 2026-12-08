# Continuity

## 2026-12-08: first build (0.1.0)

Geoff asked for an Android counterpart to the iOS app Loupe (screenshots he shared 2026-12-02): the
same style of display (tiers of rows with coloured icon tiles, a detail screen per row), showing the
data available at each permission and the actual values the phone gives, each with an (i) saying
what it correlates to, common uses, and whether it can track you. Named Tattletale (Geoff, 2 Dec).

Built: 31 categories (18 passive, 9 permission, 4 advanced), the (i) text for ~45 kinds of value in
`Infos.kt` (one place, so a value reads the same wherever it appears), a JSON report via Share, no
INTERNET permission. Own name, colours and icon; no Loupe or Mysk branding.

Checked on the test Pixel 7 (Android 16): every category reads without error (debug-only
`am start ... --ez dump true` writes `files/report.json`); the (i) sheet; Reinstall Survivors
verified by uninstalling and reinstalling: Android ID, ad ID, Widevine ID, boot time and count,
build fingerprint and their combined hash came back identical. `/proc/version` is refused on
Android 16, so the kernel release comes from `os.version`.

Widevine ID on Android 16: a second copy (`-PidSuffix=.second`, same signing key) got a different
Widevine ID but the same Android ID and ad ID: Widevine is per app there; the Infos text says so.

Not done / next:
- Release signing and a repo on GitHub (none created; Geoff to say).
- Screenshots for the README come from the test Pixel with no identifiers shown.

Later 2026-12-08: GitHub repo AlsatianConsulting/tattletale-dev created private (Geoff), main pushed.
Added the Installed Apps Probe (`AppProbe.kt`): 58 named packages in 8 sensitive groups, checked the
way an app with `<queries>` would, plus the launcher and web-link intent counts. Checked on the Pixel.
Package names were chosen from well-known apps; one unknown to Android just reads as not installed.

2026-12-08, later: Android Permissions section (Geoff: "go through all of the android app permissions
possible, group them, and … explain what the android app permissions do when it's granted"). `Perms.kt`:
curated groups (13 runtime groups, Health Connect built from the phone's `android.permission.health.*`,
special access, install-time) with what granting allows; every other permission the phone defines
(~1,800 on the Pixel 7) listed with Android's own description, grouped runtime / app op / install-time /
defined by apps / system only. Holders from `requestedPermissionsFlags`, app ops for special access, and
for service grants the apps offering the service plus which are on (accessibility and IME by their
managers; notification listeners and autofill from Settings.Secure; device admins from
DevicePolicyManager). Checked on the Pixel 7.

Icon (2026-12-08): Geoff picked option C of four (a loupe over the permission list) in the house
style. `branding/icon.svg`, `icon-512.png`, `icon-1024.png`; `branding/make_icons.py` draws all four
options (run with an output folder; render with headless Chrome). Launcher: adaptive layers
`mipmap-*/ic_launcher_fg.png` (art scaled into the safe zone), background #0B0C0E, monochrome layer
`ic_launcher_mono.png`, and a legacy `ic_launcher.png`.

2026-12-08, later: Special App Access tier and live data for every user-grantable switch (Geoff: "data
for all of the permissions that the user can grant and disable through the standard settings options").
- `SpecialAccess.kt` (enum: granted() and the Settings intent for each), `Watchers.kt`
  (NotificationWatcher listener, ScreenWatcher accessibility service, AdminReceiver with watch-login
  only), `SpecialAccessProbes.kt`, `HealthProbe.kt` (connect-client 1.1.0, 20 read types, 30 days),
  `CaptureProbes.kt` (camera frame, 3 s of audio, heart-rate sensor), `HealthRationaleActivity`.
- Checked on the Pixel 7 with each turned on from adb (pm grant, cmd notification allow_listener /
  allow_dnd, appops, settings put secure enabled_accessibility_services, dpm set-active-admin): every
  screen read real data. Then all of it was turned off again. adb cannot remove a non-test device
  admin: the app removes itself (Device Admin › Turn off; debug `--ez unadmin true`).
- The debug dump now also runs on a running activity (`singleTop`, onNewIntent), so the services stay
  bound while it runs. Reports holding notification or screen text were deleted after checking.
