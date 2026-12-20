# PagePulse

Bootstrapped from AppFlow @ `87d1ba2259e7f554efb2045817e03a3f06f3522f` on 2026-12-20

An on-device website checker for your phone: paste a URL, PagePulse loads it in
a WebView, walks it like a user, screenshots it at four widths (360/390/430/1280),
runs an injected audit, and produces a shareable `report.html` — plus
`findings.json`, a score-card PNG, and a ZIP bundle — that you send into an AI
chat for review. No server, no account, no analytics; works offline after
install (page loads themselves need the network, of course).

## What it does

*Verified in the current build:*

- Boots to a single hello screen (phase 0 bootstrap; CI-built APK).

*Planned per `docs/ROADMAP.md` (not yet in the build):*

- First screen: URL field + Audit button + local history of past audits
- 4-width capture, agent-style walkthrough (scripted walker + watch mode),
  HTTP/SSL record, 200% large-text pass
- Five check groups (layout, motion inventory/v1.8 gate, contract violations,
  a11y, hygiene) aggregated into a six-dimension **Feel Score**
- `report.html` + `findings.json` + score-card PNG + ZIP export + Fix-Diff
  (before/after) + "Copy summary for AI" + Android share intent
- Scheduled re-audit with a "score improved" notification

## Screenshots

Add current screenshots from the released app. Do not show features or claims
that are not present in the current build.

## Privacy and ads

- Privacy policy: [to be added at the release phase — truthful to the shipped build]
- Data Safety: see the Google Play listing when published; it reflects this
  exact build and all included SDKs.
- Ads: **No ads** (owner decision 2026-12-20).
- Ad-free purchase: **Not offered** (no monetization in v1).
- Accounts and backend: **None.** Audits and reports stay on the device;
  the only network use is loading the page you asked to audit.

## Build and test

Requirements: JDK 17, Android SDK, and the checked-in Gradle wrapper.

```sh
./gradlew lintDebug detekt testDebugUnitTest assembleDebug
```

Release artifacts are built by GitHub Actions. Signing credentials are stored
in protected Actions secrets, not in this repository. See
`.github/workflows/ci-build.yml` for the actual workflow.

## Permissions and data

The bootstrap build requests **zero permissions**. Later phases add only
permissions with user-visible justification (share target, notifications for
scheduled re-audit). Page content and audit results are stored in app-private
storage and never uploaded anywhere.

## License and credits

- **App license:** MIT (see `LICENSE`).
- **Third-party code and assets:** see `docs/DECISIONS.md` § Third-party
  licences (generated credits screen comes with the release phase).

## Store listing

- Google Play: not published (record in AppFlow's `APP_LIST.md` only when confirmed)
- Support contact: [owner to add]
- Target API: compileSdk 37 / modern targetSdk — re-check the live Play
  target-API policy before every release (`rule.md` policy checkpoint)

Never add signing keys, service-account JSON, account IDs, private tester
data, or real AdMob IDs to this repository.
