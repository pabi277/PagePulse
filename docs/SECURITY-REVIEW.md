# Pre-launch security review — safe summary (phase 8)

Date: 2026-12-21 · Scope: full tree + manifest + CI gate ·
**Safe summary only** — no exploit details, remediation recorded inline.
Result: **no open Critical/high findings**; two hardening changes landed
with this review; two known limitations documented (owner-visible).

## Method

Static review of manifest, WebView/Intent/FileProvider surfaces, storage,
dependencies and CI gates, plus the automated `scripts/security-scan.sh`
(secret material, ad IDs, manifest hardening, backup/export) run on every
push.

## Findings & remediation (landed)

| # | Severity | Finding | Remediation |
| --- | --- | --- | --- |
| 1 | Medium | `android:allowBackup="true"` — audit history (tested URLs) could leave the device via backup agents | Set `allowBackup="false"`; scan now fails the build if it ever returns to `true` |
| 2 | Low | Provider/export posture not machine-checked | Scan now flags any exported `<provider>`; FileProvider verified `exported="false"`, paths scoped to `filesDir/audits/` only |

## Verified-secure surfaces (evidence in tree)

- **Share-target input**: `SEND` `EXTRA_TEXT` → `UrlValidator.normalize`
  — scheme restricted to http(s) (`javascript:`/`file:`/etc. rejected)
  before any state change; unit-tested.
- **WebView**: JS required by design; `allowFileAccess=false`,
  `allowContentAccess=false`, DOM storage on (page needs it), no
  mixed-content override (platform default), `WebViewFactory` is the one
  configuration used by screen **and** scheduled worker.
- **Walker safety** (frozen rule): never types, never submits, never
  logs in — asserted in `PageWalkerTest`.
- **Exported components**: launcher + `text/plain` share-target activity
  only (by design); no exported services/receivers; FileProvider not
  exported with URI grants.
- **Data in motion**: only page loads to user-supplied hosts; no
  telemetry, no backend, no third-party transmission. Share intents are
  user-initiated via the system sheet (content URIs, read-only grant).
- **Storage**: JSON/PNG/ZIP in `filesDir` only; no databases; no
  `Log.*` calls in main sources (nothing sensitive leaks to logcat).
- **Dependencies**: pinned versions (compose BOM, WorkManager 2.12.0,
  kotlinx-serialization 1.13.0) via version catalog; no experimental or
  abandoned libraries; CI runs lint + detekt + unit tests + scan per push.

## Own-APK inspection (CI evidence, run 50748673037)

- `app-progress.apk` **13,127,271 bytes (12.5 MiB)** — under the
  16 MiB budget (enforced every run; +~1.2 MiB vs phase 2 for WorkManager
  + report suite)
- `com.pabi277.pagepulse` versionCode 1, versionName **0.1.0**,
  targetSdk/compileSdk 37
- Permission surface: `INTERNET`, `POST_NOTIFICATIONS` (ours, justified in
  manifest + UI) plus WorkManager's **library-standard** footprint
  (`ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE`,
  `RECEIVE_BOOT_COMPLETED` for post-reboot work rescheduling,
  `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` from androidx.core) — no
  custom receivers/services in the app itself

## Known limitations (documented, owner decides)

1. **http:// targets**: Android's platform default blocks cleartext on
   API 28+, so an `http://` audit target fails to load and surfaces as a
   load error. Deliberately NOT overridden (an audit tool should not weaken
   transport integrity); option to allow cleartext for arbitrary hosts is
   an owner GATE if legacy-http auditing matters.
2. **Scheduled re-audit worker** runs the same engine with network access;
   it only ever loads the URL recorded at scheduling time (input data from
   the app, never from the network).

## Gate

- ✅ No open Critical/High · ✅ security scan green on every run ·
  ✅ findings 1–2 remediated in this phase · ⏳ owner signs off this
  summary at the review chat.
