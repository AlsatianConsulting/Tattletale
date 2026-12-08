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
