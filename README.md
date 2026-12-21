# PagePulse

An **on-device, local-only website QA and UI auditor for Android**: paste a URL
(or share it from your browser), and PagePulse loads it in an on-device
WebView, audits layout/motion/accessibility/SEO/performance/3D across mobile,
tablet, and desktop viewports, captures real `PixelCopy` screenshots, and
exports a self-contained **`report.zip`** you can open on your phone or hand
to any AI coding agent.

**No server. No account. No analytics. No ads.**

---

## Quick download (latest debug APK)

- **Direct `.apk` download:** [PagePulse-debug.apk](https://github.com/pabi277/PagePulse/releases/download/latest-debug/PagePulse-debug.apk)
  (rolling prerelease [`latest-debug`](https://github.com/pabi277/PagePulse/releases/tag/latest-debug) — no ZIP extraction required)
- **App ID:** `com.pabi277.pagepulse` · **Version:** `0.1.0` (`minSdk 24`, `compileSdk 37`)

---

## What PagePulse can do

- **Auto & Manual audit modes**
  - **Auto (Scripted walker):** loads the page, waits for webfonts/SPA loading placeholders to settle, scrolls, safely taps one menu, runs the 200% text-zoom pass, and captures screenshots at each configured width (default `360, 390, 430, 480, 1280` dp).
  - **Manual watch:** browse freely inside the WebView while PagePulse records screens and observations; never submits forms or logs in. Tap **Finish** to run checks and build the unified report.
- **Multi-page crawling** (`Single`, `Smart 8`, `Deep 20`, `Custom` up to 25 pages) with `robots.txt` / sitemap discovery, template deduplication, broken-link checks, and a weighted Site Feel Score.
- **Six-dimension Feel Score (0–100) + Motion Gate:** scores `spacing`, `colour`, `typography`, `consistency`, `state`, and `motion` (`ERROR −2`, `WARN −1`, `INFO −0.5`). Unresolved `motion` findings cap the total score (`ERROR` → ≤ `70`, `WARN` → ≤ `85`).
- **Deep read-only checks:** horizontal overflow, `<48dp` tap targets, clipped text, `transition: all`, missing `prefers-reduced-motion`, 3D CSS / WebGL canvases, layout-thrashing animations, FPS drops, WCAG AA contrast sampling, missing `alt`/`lang`/form labels/H1/landmarks, heading skips, sticky header height, SEO meta description, Core Web Vitals proxies (TTFB, DCL, Load, LCP, CLS, long tasks, DOM size), broken/oversized images, HTTP/SSL redirects & errors, and console errors.
- **Real `PixelCopy` screenshots:** viewport captures, 4-scroll stitched full-page captures, annotated issue-box captures, multi-width sweeps, element shots (`shot el <selector>`), and `score-card.png`.
- **Safe, offline `>_` Terminal DSL:** deterministic, allowlisted commands (zero LLM, zero raw JS eval) with `&&` / `;` chaining, multi-line paste (up to 50 steps), autocomplete, Levenshtein typo hints, assertions (`assert`), and 5 built-in QA macros.
- **Unified reports & Fix-Diff loop:** exports `report.zip` containing `report.html` (with deduplicated inline base64 screenshots and **Copy summary for AI**), `findings.json`, `meta.json`, `score-card.png`, and PNG screenshots. Re-auditing the same URL computes **Fix-Diff** (previous score, `+new / −fixed / unchanged`).
- **Scheduled re-audits:** optional WorkManager background re-audit (`12h`, `24h`, or `168h`; default `24h`) that notifies you when the Feel Score changes.
- **Share & Downloads export:** **Share report** via `FileProvider` (`content://`) or **Save ZIP to Downloads** via `MediaStore.Downloads` (no storage permission required on Android 10+).
- **URL prefill:** **Share → PagePulse** from any browser (`ACTION_SEND text/plain`) prefills the URL on Home.

---

## Documentation map

| Doc | Who it's for | What's inside |
|---|---|---|
| [`docs/HOWTO.md`](docs/HOWTO.md) | Humans & phone users | Install, Auto vs Manual audit, Settings, full `>_` Terminal DSL + macros, Fix-Diff, scheduled re-audit, Termux `~/storage/downloads/` workflow, and device QA checklist |
| [`docs/REPORT-SCHEMA.md`](docs/REPORT-SCHEMA.md) | Developers, scripts & AI agents | Exact `report.zip` layout, `meta.json` / `findings.json` schemas, Feel Score & Motion Gate math, screenshot naming, and every stable finding ID |
| [`skills/pagepulse/SKILL.md`](skills/pagepulse/SKILL.md) | AI coding agents | Drop-in agent skill to read `report.zip`, triage real site bugs vs WebView/SPA artifacts, write paste-ready `>_` terminal scripts, and verify fixes |
| [`docs/PRIVACY.md`](docs/PRIVACY.md) | Users & Play review | Privacy policy (local-only, no backend, no analytics) |
| [`docs/DECISIONS.md`](docs/DECISIONS.md) | Contributors | Architectural & third-party license decisions |
| [`docs/ROADMAP.md`](docs/ROADMAP.md) | Contributors | Phase history and planned improvements |

---

## Using PagePulse with an AI agent (no server required)

PagePulse intentionally has **no HTTP API, no API keys, and no background server**:

1. Install [`PagePulse-debug.apk`](https://github.com/pabi277/PagePulse/releases/download/latest-debug/PagePulse-debug.apk) on your Android phone.
2. Give your AI agent (desktop, IDE, or Termux) [`skills/pagepulse/SKILL.md`](skills/pagepulse/SKILL.md).
3. Run an audit and tap **Save ZIP to Downloads** (writes `PagePulse-<host>-<suffix>.zip` to `Downloads/`).
   - In **Termux**, run `termux-setup-storage` once — your agent can read the newest ZIP straight from `~/storage/downloads/`.
4. Ask your agent to inspect the ZIP, fix the site, and optionally give you a paste-ready `>_` terminal block (up to 50 lines) to re-verify on-device.

*(A future opt-in auto-audit intent + auto-save to `Downloads/` for hands-free `am start` / `adb` triggers may be added later; it is not in the current build.)*

---

## Permissions & privacy

From `app/src/main/AndroidManifest.xml`:

- **`INTERNET`** — solely to load the page URL you choose to audit.
- **`POST_NOTIFICATIONS`** — optional, only for scheduled re-audit notifications (denying it never blocks the app).
- **`android:allowBackup="false"`** — audit history stays inside app-private storage (`filesDir/audits/`) and is excluded from cloud and `adb` backups.
- **`FileProvider`** (`com.pabi277.pagepulse.fileprovider`, `exported="false"`) — shares reports via temporary `content://` grants only.
- **No accounts, no backend, no analytics, no ads, no in-app billing.**

---

## Build, test, and CI

Requirements: JDK 17, Android SDK, and the checked-in Gradle wrapper.

```sh
./gradlew lintDebug detekt testDebugUnitTest assembleDebug
./scripts/security-scan.sh
```

CI (`.github/workflows/ci-build.yml`) runs lint, detekt, unit tests (including
Roborazzi visual-pass screenshots in `docs/visual-pass/latest/`), security
scan, and debug APK build, enforces a `<= 16 MiB` APK budget, uploads the
`app-progress-apk` artifact, and publishes `PagePulse-debug.apk` to the rolling
`latest-debug` GitHub prerelease. Release builds require protected GitHub
Actions signing secrets — never commit keystores, credentials, or API keys.

---

## License

- **App license:** MIT (see [`LICENSE`](LICENSE)).
- **Third-party code and assets:** see [`docs/DECISIONS.md`](docs/DECISIONS.md).
