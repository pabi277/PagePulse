# PagePulse — Privacy Policy

_Last updated: 2026-12-21 · Status: draft for owner review before Play
submission._

PagePulse is a **local-only** website auditor. There is no backend, no
account, and no analytics.

## What the app accesses

- **The page you ask it to audit.** PagePulse loads the URL you enter (or
  share into the app) in an on-device WebView, exactly like a browser,
  and reads what a browser reads: layout, styles, images, headings,
  console output. It never submits forms, never types, never logs in
  (enforced in code and unit tests).
- **Your audit history** — the URLs you tested, scores, screenshots and
  reports — stored **only on your device** (`filesDir/audits`). Cloud
  backup and adb backup are disabled (`android:allowBackup="false"`).
- **Notification permission** (optional): only so a scheduled re-audit can
  tell you the score result. Denying it never blocks the app.

## What it does NOT collect

- No accounts, no identifiers, no usage analytics, no crash reporters.
- No data leaves the device except: (a) the page loads themselves, and
  (b) reports **you** explicitly share via the Android share sheet.
- No advertising SDKs, no trackers, no third-party SDKs that transmit
  data.

## Sharing

"Share report" opens the system share sheet with a ZIP you chose to send.
Whatever happens after the share sheet is between you and the app you
share to.

## Children

Not directed at children under 13; no data is collected from anyone,
including children.

## Changes

Policy changes ship with the app version that changes them and are
recorded in this file's history.

## Contact

Via the project repository: `pabi277/PagePulse` (GitHub).
