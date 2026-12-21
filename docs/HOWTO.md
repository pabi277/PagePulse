# PagePulse — Complete How-To Guide

**PageSpeed tells you how fast. PagePulse tells you how it feels — and whether your fix worked.**

PagePulse runs 100% on your Android phone with no server, no account, and no analytics.

---

## 1. Install

1. Download **`PagePulse-debug.apk`** directly from the rolling prerelease:
   - Direct link: `https://github.com/pabi277/PagePulse/releases/download/latest-debug/PagePulse-debug.apk`
   - Release page: `https://github.com/pabi277/PagePulse/releases/tag/latest-debug`
2. Open the downloaded `.apk` on your phone and allow **Install unknown apps** when prompted.
   *(Alternative: download the `app-progress-apk` ZIP artifact from any green CI run of `pabi277/PagePulse`, unzip, and install `app-debug.apk`.)*

---

## 2. Run an audit

### Auto mode (scripted walker)
1. Open PagePulse and enter a URL — or use **Share → PagePulse** from Chrome/Firefox (or tap the banner shown for a copied URL).
2. Choose a **Crawl mode**:
   - **Single** — audits the entered URL only (`1` page, depth `0`).
   - **Smart 8** — crawls up to `8` pages (max depth `2`), discovering links, `robots.txt`, and sitemap routes.
   - **Deep 20** — crawls up to `20` pages (max depth `3`).
   - **Custom** — up to `25` selected/custom URLs.
3. Tap **Audit page**. PagePulse:
   - Loads the page in an on-device WebView and waits for webfonts and SPA loading placeholders to settle.
   - Captures real `PixelCopy` screenshots at every configured viewport width (default `360, 390, 430, 480, 1280` dp) and runs a `200%` text-zoom overflow check.
   - Runs layout, motion/3D/CSS, accessibility, contrast, hygiene, SEO, Core Web Vitals proxy, and transport/console checks.
   - Computes the 6-dimension **Feel Score (0–100)** (with the Motion Gate) and writes `report.zip`.

### Manual watch mode
- Choose **Manual watch** to browse the site yourself inside the WebView.
- PagePulse records visited screens and observations while never submitting forms or logging in.
- Tap **Finish** to run checks and generate the same unified report (`runMode: "manual"`).

### Inspector sheet tabs (during / after a run)
| Tab | What it shows |
|---|---|
| **Steps** | Live walker transcript and readiness stages |
| **Checks** | Scored findings grouped by dimension and severity |
| **Console** | Browser `LOG` / `INFO` / `WARN` / `ERROR` entries with elapsed time |
| **Terminal** | Safe, offline `>_` command console for interactive checks & screenshots |

---

## 3. Export, view, and share reports

After an audit finishes (or when opening a past audit from History):

- **Open report** — opens `report.html` in your browser via `FileProvider` (`content://`). Screenshots are embedded as deduplicated inline base64 (when enabled in Settings) so images render offline.
- **Copy summary for AI** (inside `report.html`) — copies a compact prompt-ready digest of scores, findings, and Fix-Diff.
- **Share report** — opens the Android share sheet with `report.zip`.
- **Save ZIP to Downloads** — saves `PagePulse-<host>-<suffix>.zip` straight into your phone's **`Downloads/`** folder via `MediaStore.Downloads` (Android 10+, no storage permission needed).

For exact file contents and JSON field names, see [`REPORT-SCHEMA.md`](REPORT-SCHEMA.md).

---

## 4. Settings

Stored locally in `SharedPreferences("settings")`, excluded from cloud backup (`allowBackup="false"`):

| Setting | Options / range | Default | Notes |
|---|---|---|---|
| **Theme** | `System`, `Light`, `Dark` | `System` | Applied app-wide |
| **Viewport widths** | Presets `360, 390, 430, 480, 768, 1280, 1440, 1920` (custom `280–2560` dp) | `360, 390, 430, 480, 1280` | Widths `>= 1024` dp are treated as desktop |
| **Load timeout** | `15 s`, `30 s`, `60 s` (stored range `10–120 s`) | `30 s` | Raise on slow mobile networks or heavy SPAs |
| **Re-audit interval** | `12 h`, `24 h`, `168 h` (7 days) | `24 h` | Used by scheduled WorkManager re-audits |
| **Desktop user agent** | On / Off | `On` | Applies desktop UA on desktop widths |
| **Double-back to exit** | On / Off | `On` | Prevents accidental exit on Home |
| **Inline base64 screenshots** | On / Off | `On` | Embeds deduplicated PNGs inside `report.html` (up to ~`12 MB` total) |

---

## 5. `>_` Terminal DSL reference

PagePulse's Terminal is **100% deterministic, allowlisted, and offline** — zero LLM, zero network calls beyond the audited site, and zero raw JavaScript `eval`.

- **Chaining:** separate commands with **`&&`** (stop chain if previous step fails) or **`;`** (run regardless).
- **Multi-line batch paste:** paste a multi-line script directly (lines starting with `#` or `//` and blank lines are ignored; capped at **`50` executable steps** per run).
- **Autocomplete & typo hints:** token-aware suggestions appear as you type; unknown commands suggest the nearest verb (edit distance `<= 2`).

### Screenshots & gallery
| Command | Aliases | What it does |
|---|---|---|
| `shot [viewport\|full\|annotated\|widths] [name]` | `screenshot`, `ss`, `snap`, `capture` | Capture via `PixelCopy` (`full` stitches vertical scroll bands; `annotated` draws issue boxes; `widths` sweeps presets). Optional label: `1–28` chars `[a-zA-Z0-9_-]`. |
| `shot el <selector> [name]` | `screenshot el`, `ss el`, `snap el` | Crop/capture one element matching a safe CSS selector. |
| `shots` | `gallery` | List captured screenshots with save/share actions. |

### Navigation & viewport
| Command | Aliases | What it does |
|---|---|---|
| `open <url>` | — | Navigate to URL |
| `reload` / `back` / `forward` | `refresh` | History navigation |
| `resize <width\|mobile\|tablet\|desktop>` | `w`, `width` | Resize viewport (`280–2560` dp; `mobile=360`, `tablet=768`, `desktop=1280`; accepts optional `px`/`dp` suffix) |
| `desktop on\|off` | — | Toggle desktop user agent (`on/true/1/yes` or `off/false/0/no`) |
| `landscape on\|off` | — | Toggle landscape viewport |
| `fit on\|off` | — | Toggle fit-to-screen preview |
| `scroll <0-100%\|top\|bottom>` | — | Scroll page (`start=0`, `end=100%`) |
| `zoom <100-200>` | — | Set WebView text zoom (`100–200%`) |
| `tap menu` | `tap` | Safe mode only taps a navigation menu (no arbitrary taps or form input) |
| `wait <50..10000>` | — | Wait fixed ms (optional `ms` suffix) |
| `waitload` / `waitidle` | — | Wait for document readiness / idle settle |

### Crawling & links
| Command | What it does |
|---|---|
| `crawl [1..25]` | Multi-page crawl (default `8`) |
| `routes` / `sitemap` | Inspect discovered routes / `sitemap.xml` |
| `links [all\|internal\|external\|broken]` | List page links (default `all`) |

### Checks, inspection & overlays
| Command | Aliases | What it does |
|---|---|---|
| `check <group>` | — | Groups: `overflow`, `tap`, `motion`, `3d`, `css`, `a11y`, `text`, `fps`, `deep`, `all` (default `all`) |
| `perf` | `cwv` | Core Web Vitals proxies & DOM metrics |
| `net` | `errors` | HTTP status, redirects, SSL, and console errors |
| `contrast` | — | Sample WCAG AA text contrast |
| `headings` | — | Inspect H1–H6 structure and skips |
| `images` | `imgs` | Inspect broken, missing-`alt`, and oversized images |
| `forms` | — | Check form control label coverage |
| `css <selector>` | `dom` | Computed CSS snapshot (safe selector only — quotes/semicolons blocked) |
| `text <selector>` | — | Read element text content (safe selector only) |
| `highlight [issues\|clear\|<selector>]` | `hl` | Overlay issue boxes or matching element; `clear`/`off`/`none` removes them |

### Assertions, macros & workflow
| Command | Aliases | What it does |
|---|---|---|
| `assert <expr>` | — | Evaluates: `no-overflow` (`overflow == 0`), `errors == 0` (`no-errors`), `h1 == 1`, `alt` (`images-alt`), `contrast`, `fps >= <N>`, `status < <N>` |
| `macro <name>` / `macros` | — | Run a built-in macro or list available macros |
| `flag <note>` | `note` | Pin a manual issue note (max `140` chars) to the report |
| `audit` / `diff` / `export` | `copy` | Run audit / show Fix-Diff / export report |
| `console` | `logs` | Switch to Console tab |
| `info` / `help` / `clear` | `status`, `?`, `cls` | Current state / command help / clear terminal log |

### Built-in macros (`CommandAssertions.MACROS`)
| Macro | Expansion |
|---|---|
| `mobile-sweep` | `resize 360 && waitload && check overflow && shot annotated m360 && resize 480 && waitload && check overflow && shot annotated m480 && zoom 200 && check text` |
| `desktop-sweep` | `resize 1280 && waitload && check all && shot full d1280 && resize 1440 && waitload && check overflow && shot d1440` |
| `site-crawl` | `sitemap && crawl 8` |
| `a11y-deep` | `headings && images && forms && contrast && assert h1 == 1 && assert alt` |
| `perf-3d` | `perf && check 3d && check fps && assert errors == 0` |

### Safe selector rule
`css`, `text`, `highlight`, and `shot el` only allow characters matching:
`^[a-zA-Z0-9._#:\-\s>\[\]=*+~^$|]+$` (no quotes, parentheses, or semicolons).

---

## 6. Fix-Diff loop (prove your fix worked)

1. Audit a URL and save/share `report.zip`.
2. Fix the issues in your website and deploy.
3. Tap the same history row in PagePulse (or re-enter the exact URL) and re-audit.
4. The new `report.html` and `meta.json` include **Fix-Diff** (`previousAuditId`, `previousScore`, `previousFindingIds`, delta `+new / −fixed / unchanged`) and the history row displays the score trend chip.

---

## 7. Schedule a re-audit

1. Tap the **calendar icon** on a history row and confirm.
2. Grant notification permission when prompted (denying it never blocks the app).
3. After the configured interval (`Settings → Re-audit interval`, default `24 h`) when online, WorkManager re-audits headlessly and posts a score-change notification.
4. Tap the calendar icon again to cancel.

---

## 8. Using PagePulse with Termux on Android (no server or API key)

PagePulse does **not** run an HTTP server or expose an API key. The simplest reliable Termux workflow uses Android's shared `Downloads/` folder:

1. In Termux, run once:
   ```sh
   termux-setup-storage
   ```
2. Install/copy [`../skills/pagepulse/SKILL.md`](../skills/pagepulse/SKILL.md) where your Termux AI agent reads skills or instructions.
3. Run your audit in PagePulse and tap **Save ZIP to Downloads**.
4. Point your Termux agent at the newest ZIP:
   ```sh
   ls -t ~/storage/downloads/PagePulse-*.zip | head -n 1
   ```
5. The agent unzips it into a temp folder, inspects `meta.json`, `findings.json`, and screenshots, fixes your site, and gives you a paste-ready `>_` terminal script if you want a targeted follow-up check.

---

## 9. Device pass (~15 min, Galaxy A35) — owner checklist

- [ ] Fresh install → cold start: `adb shell am start -W -n com.pabi277.pagepulse/.MainActivity` → `TotalTime` **≤ 2000 ms**
- [ ] Audit `https://example.com` end-to-end → DONE score + report opens
- [ ] Share → PagePulse from Chrome → URL prefills → audit runs
- [ ] Copy a URL → banner → one-tap audit
- [ ] Share report → ZIP attaches cleanly in Drive / Gmail
- [ ] Save ZIP to Downloads → appears in `Downloads/PagePulse-*.zip`
- [ ] Paste a multi-line `>_` terminal script (comments + `&&` chains) → runs up to 50 steps
- [ ] Copy summary for AI → pastes cleanly into an AI chat
- [ ] Schedule re-audit → offline then online → notification appears
- [ ] Airplane-mode offline flow: history, open report, dark mode, 200% font all work
- [ ] TalkBack pass: score, run actions, and history row buttons announce cleanly
- [ ] No ads, billing, or unexpected permissions anywhere
