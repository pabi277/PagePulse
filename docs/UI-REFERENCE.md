# UI reference — PagePulse

> The design specification for this app's UI: a disposable, phone-shaped
> UI-only website, owner-approved and frozen (frozen
> `knowledge/ui-reference-site.md`). The reference's code is never copied
> into the app — only tokens, measurements, and the component inventory
> cross over.
>
> **Owner decision 2026-12-20:** the owner supplies **no** external
> references (sites, screenshots, comparator installs). The agent
> **generates the design options in chat**; the owner picks/approves in
> chat. The approval gate and token freeze below are unchanged.

## Approval

- **Owner approval: 2026-12-21** — approved **reconciled to shipped v0.1.0**
  (Compose + external dark `report.html` / `score-card.png` / `report.zip`).
  **TOKENS FROZEN (2026-12-21)** — any later design direction, palette,
  typography, motion, or core layout change is a **GATE** (re-opens this
  document).
- Owner ratification choices (2026-12-21):
  - Approval scope: **reconciled to shipped app** (v0.1.0 reality, not draft v0.1)
  - Report / Fix-Diff / About: **external HTML (`report.html` + `score-card.png` + `report.zip`) frozen for v1**; in-app screens deferred to backlog
  - Icons & launcher: **Material Icons Core frozen** for app UI; launcher `ic_launcher_background` `#0B6BCB` placeholder left unchanged for now
  - Reference & polish: reference site updated in-place (typos, dark-mode icons, missing shipped states); app-side 200% font history-row truncation and semantic `ScoreChip` colors queued for follow-up UI polish
- Earlier history:
  - 2026-12-20 — agent built draft v0.1 autonomously (overnight autonomy grant; ratification held pending this chat)
- Changes after approval (direction changes re-open the gate):
  - **2026-12-21 — Owner re-opened baseline (`"Okay write all the features that i and you suggest together"`)**:
    - Replaced stacked `AuditRunScreen` with **full-screen persistent WebView + draggable bottom-up sheet** (collapsed by default, 4 tabs: Steps / Checks / Console / Terminal `>_` behind a dedicated `>_` button).
    - Added **Desktop Viewport Mode** (`360 / 390 / 430 / 480 / 768 / 1280×720 / 1440×900 / 1920×1080`, true CSS width scaling via `graphicsLayer`, Desktop UA toggle, Fit vs 1:1 pan, Landscape toggle).
    - Added **3D Animations, CSS Level & FPS inspector**, **Console tab** (200 entries w/ filters + copy), and **deterministic offline `>_` Command Terminal** (no `eval`, no in-app LLM; AI Posture A preserved).
    - Added in-app **Report & Fix-Diff viewer** (with swipeable before/after screenshot slider & `Copy fix` prompt), **Settings screen** (theme, double-back exit, defaults, re-audit interval, storage/clear history, About + scoring explainer), **base64 inline screenshots** in `report.html`, **200% font history-row reflow**, **semantic `ScoreChip` colors** (`<60` error / `60–79` teal / `≥80` ok), and **#00A99D launcher mark** replacing `#0B6BCB`.
    - Deferred: cleartext `http://` dev server toggle (`scripts/security-scan.sh:40` blocks `usesCleartextTraffic="true"`; honest platform note shown in Settings instead).

## Reference

- Stack (DECIDE-ONCE, one only): **Option A — Vite + Tailwind + Konsta UI
  (Material theme) + Lucide** — default per frozen `web-ui-references.md`
  §7; agent decision 2026-12-20. Built versions: Vite `8.4.4`, React
  `19.3.1`, Konsta `5.6.0`, Tailwind `4.3.5`, `lucide-react` `1.94.0`
  (pinned in `design/reference/package-lock.json`, checked 2026-12-20;
  verified `npm ci` + `npm run build` 2026-12-21)
- Location: `design/reference/` (disposable; never shipped, never in the APK)
- Preview: **v1.0 reconciled & frozen (2026-12-21)** — **15 phone-framed
  states** (390×844) at `design/reference/` (`npm run dev` to preview,
  `npm run build` for `dist/`)

## Play Store comparables — behavior research only

| App / India Play listing + search phrase | Checked (UTC) | Visible evidence & limitations | Owner used it? |
|---|---|---|---|
| PageSpeed: SEO Checker & Audit (`com.bigballi.pagespeed`) | 2026-12-20 | Search-index content; server-side Lighthouse; no rank claims | No — external references waived by owner (2026-12-20) |
| Website SEO Checker – Toolszu (`com.websiteseochecker.android`) | 2026-12-20 | Search-index content; SEO-only; no rank claims | No — same waiver |
| Mobile Simulator (Chrome extension) — behavior only, not Play | 2026-12-20 | Multi-width preview + screenshots + audit; not Android | No — cited only |

- Owner screenshots/observations: **none (waived 2026-12-20)** — no
  competitor assets exist for this project; nothing to gitignore, nothing
  to clean up later. Clean-room posture: never copy code, text, icons,
  assets, or distinctive composition from any of the above.
- **Behaviors studied (no copied assets, clean-room):**
  - **Multi-width preview & capture progression** (*job:* catch responsive overflow/clipping across real phone + desktop widths; *state:* active capture; *interaction:* automatic 360/390/430/1280 sweep) → **original response:** 4 `WidthChip` pills in `AuditRunScreen` + flat `w*.png` screenshot bundle inside `report.html` / `report.zip`.
  - **Agent-as-tester step transcript** (*job:* show what the checker actually touched without hiding behind a black-box spinner; *state:* running/walking; *interaction:* watch safe probes or switch to manual exploration; Mika STUDY, Apache-2.0) → **original response:** chronological safe-probe monospace log (`+Ns action · target — note !`) plus full-bleed **Manual watch** mode with explicit `"No forms are touched"` hint and `Finish` trigger.
  - **Audit score summary & regression check** (*job:* compress multi-group checks into one readable verdict and prove fixes; *state:* done / repeat visit; *interaction:* re-audit same URL from history) → **original response:** offline six-dimension **Feel Score** (0–100, motion-gate caps ≤70 on ERROR / ≤85 on WARN) + **Fix-Diff** card (`62 → 78 (+16)`, `+new / −fixed / unchanged`) + `ScoreTrend` delta beside history rows + `"Copy summary for AI"` block (AI posture A).
  - **Scheduled re-audit & permission rationale** (*job:* notify the user when a fix actually moved the score without blind permission prompts; *state:* idle row → dialog; *interaction:* tap calendar icon) → **original response:** in-UI `ScheduleDialog` explaining the 24 h on-device re-run and why `POST_NOTIFICATIONS` is requested; denial never blocks scheduling.

## Screens (one row per screen AND state — reconciled 2026-12-21)

| Screen / state | Reference state (`design/reference/`) | Target composable / artifact | Status |
|---|---|---|---|
| Home — content (URL field, Audit, Manual watch, history + `ScoreDelta` + schedule/share icons) | State 1 | `HomeScreen`, `HistoryList`, `HistoryRow` | ✅ frozen |
| Home — clipboard banner | State 2 | `ClipboardBanner` (`HomeScreen.kt`) | ✅ frozen |
| Home — loading (reading `index.json`) | State 3 | `HistoryLoading` (`CircularProgressIndicator`) | ✅ frozen |
| Home — empty (no audits yet) | State 4 | `HistoryEmpty` (text-only) | ✅ frozen |
| Home — error (bad URL inline / history read retry) | State 5 | `OutlinedTextField` `supportingText` + `HistoryError` | ✅ frozen |
| Home — dark mode | State 6 | `PagePulseTheme(darkTheme = true)` | ✅ frozen |
| Home — large font (200% scale) | State 7 | `HomeScreen` / `HistoryRow` *(truncation polish queued)* | ✅ frozen |
| Audit run — progress + DONE (width chips, mono log, WebView, Open/Share) | State 8 | `AuditRunScreen`, `ScriptedBody`, `PhaseHeader`, `WidthChip` | ✅ frozen |
| Audit run — Manual watch (interactive WebView + Finish) | State 9 | `ManualBody` (`AuditRunScreen.kt`) | ✅ frozen |
| Dialog — Schedule re-audit (permission rationale) | State 10 | `ScheduleDialog` (`HomeSchedule.kt`) | ✅ frozen |
| Walker transcript (step-log concept, Mika STUDY) | State 11 | `TranscriptList` (compact mono lines) | ✅ frozen |
| Notification — `"Feel score improved 62 → 78 (+16)"` | State 12 | `NotificationHelper` + `ScoreDelta.message` | ✅ frozen |
| Report — score card, 6 dims, findings, shots, AI summary | State 13 *(external HTML)* | `ReportBuilder.kt` (`report.html`), `ScoreCardRenderer.kt` (`score-card.png`), `ReportPackager.kt` (`report.zip`) | ✅ external HTML (v1) |
| Report — Fix-Diff (± vs prior audit of same URL) | State 14 *(external HTML)* | `ReportBuilder.diffCard` (`report.html`) + `ScoreTrend.delta` (row) | ✅ external HTML (v1) |
| About / licences | State 15 *(backlog)* | Repo docs (`docs/PRIVACY.md`, `LICENSE`, `docs/HOWTO.md`); no in-app screen in v1 | 📋 backlog |

## Tokens — FROZEN 2026-12-21 (any change = GATE)

### Colors (`ui/theme/Theme.kt`, `ReportBuilder.kt`, `ScoreCardRenderer.kt`)
Static brand palette (dynamic color **OFF** so `#00A99D` is never washed out).

| Token | Light | Dark | Source |
|---|---|---|---|
| `primary` (seed: pulse teal) | `#00A99D` | `#00D3C3` | `Theme.kt` |
| `onPrimary` | `#FFFFFF` | `#003833` | `Theme.kt` |
| `primaryContainer` | `#7FF0E6` | `#00514A` | `Theme.kt` |
| `onPrimaryContainer` | `#00201D` | `#7FF0E6` | `Theme.kt` |
| `secondary` | `#64748B` | `#94A3B8` | `Theme.kt` |
| `onSecondary` | `#FFFFFF` | `#1E293B` | `Theme.kt` |
| `background` | `#F7F9FA` | `#0B1220` | `Theme.kt` |
| `onBackground` | `#0F172A` | `#E2E8F0` | `Theme.kt` |
| `surface` | `#FFFFFF` | `#111A2A` | `Theme.kt` |
| `onSurface` | `#0F172A` | `#E2E8F0` | `Theme.kt` |
| `surfaceVariant` | `#E2E8F0` | `#1E293B` | `Theme.kt` |
| `onSurfaceVariant` | `#64748B` | `#94A3B8` | `Theme.kt` |
| `outline` | `#CBD5E1` | `#475569` | `Theme.kt` |
| `error` / `onError` | `#E5484D` / `#FFFFFF` | `#FF6369` / `#380A0C` | `Theme.kt` |
| Report semantic `brand` / `error` / `warn` / `info` / `ok` / border | — | `#00A99D` / `#E5484D` / `#F5A524` / `#3B82F6` / `#22C55E` / `#1E2A3F` | `ReportBuilder.kt` (dark-only) |
| Launcher `ic_launcher_background` | `#0B6BCB` *(placeholder kept unchanged per owner 2026-12-21)* | `#0B6BCB` | `res/values/colors.xml` |

### Typography
- Font: **Roboto** (Android system font — zero APK cost).
- Scale: **Material 3 default `Typography`** (no custom overrides in `Theme.kt`). Active roles: `titleMedium`, `bodyLarge`, `bodyMedium`, `bodySmall`, `labelLarge`, `labelMedium`, `labelSmall`.
- Transcript: `FontFamily.Monospace` (`AuditRunScreen.kt`).
- Explicit tabular numerals (`tnum`) are not configured in Compose (used in web reference only).

### Spacing, Shape & Elevation
- Spacing (4/8 grid): URL section `horizontal = 16.dp, vertical = 8.dp`; history `LazyColumn` `contentPadding = (12.dp, 4.dp)` and `spacedBy(6.dp)`; `HistoryRow` `Card` `padding(14.dp, 12.dp)`.
- Shapes: **Material 3 default `Shapes`** — cards `12.dp` (`medium`), buttons full pill, `ScoreChip` / `WidthChip` `8.dp` (`shapes.small`).
- Surfaces: M3 tonal `Card` (no hairline border in Compose); dark `report.html` cards use `1px solid #1E2A3F`, `border-radius: 14px`, buttons `12px`, pills `999px`.
- Score card PNG (`ScoreCardRenderer.kt`): `1080 × 780 px`, pad `64`, card radius `28`, bar height `26`.
- Touch targets: **≥ 48 × 48 dp** enforced on icon buttons (`HomeHistory.kt`, asserted in `A11ySemanticsTest.kt`).

### Icons
- **App (frozen):** `androidx.compose.material:material-icons-core` (`Close`, `DateRange`, `Share`, `KeyboardArrowRight`, `ArrowBack`) — zero extra icon dependency.
- **Reference site (web only):** `lucide-react` `1.94.0`.

### Motion (`ui/theme/Motion.kt` — calm-but-alive, DECIDE-ONCE)
- `SCREEN_FADE_MS = 200` — `AnimatedContent` crossfade (`Home` ⇄ `AuditRun`, `AppRoot.kt`).
- `SOFT_FADE_MS = 180` — `AnimatedVisibility` fade for `DONE`-screen Open/Share actions (`AuditRunScreen.kt`).
- `PRESS_MS = 150` — mirrored in `report.html` button CSS (`transition: transform 150ms ease, filter 150ms ease`; never `transition: all`).
- `CalmEase = FastOutSlowInEasing`.
- List placement: `Modifier.animateItem()` (`HomeHistory.kt`).
- Motion-gate scoring (`audit/checks/Score.kt`): motion `ERROR` caps Feel Score `≤ 70` (dim `≤ 4.0`); motion `WARN` caps `≤ 85` (dim `≤ 7.0`).

### Budgets (enforced)
- Report generation: `≤ 5000 ms` (`ReportBudgetTest.kt`).
- Cold start: `≤ 2000 ms` target on Galaxy A35 (`am start -W`, phase 8 owner device pass; `< 15,000 ms` Robolectric tripwire in `ColdStartBudgetTest.kt`).
- Progress APK size: `≤ 16 MiB` in CI (actual `13,127,271 B` / `12.5 MiB`).

## Component inventory (= the app's Compose checklist)

- [x] URL `OutlinedTextField` (inline validation `supportingText`)
- [x] Primary `Audit page` `Button` + `Manual watch` `TextButton`
- [x] `ClipboardBanner` (`primaryContainer` card, `Use` + dismiss)
- [x] History list row (`host` + subtitle + `ScoreTrend` delta + teal `ScoreChip` + 48 dp schedule `IconButton` + conditional 48 dp share `IconButton` + chevron; no leading icon or thumbnail)
- [x] Swipe-to-delete (`SwipeToDismissBox`, replaces draft confirm dialog)
- [x] Top app bar (`TopAppBar`)
- [x] Progress header + `WidthChip` row (`360`/`390`/`430`/`1280`) + monospace `TranscriptList`
- [x] `ManualBody` full-bleed WebView + hint bar + `Finish` button
- [x] `DONE`-screen `Open report` + `Share report` buttons (180 ms fade-in)
- [x] `ScheduleDialog` (`AlertDialog`, `POST_NOTIFICATIONS` rationale)
- [x] External `report.html` (score card, 6 dim bars, Fix-Diff, findings by severity, 4 screenshots, `"Copy summary for AI"`) + `score-card.png` + `report.zip`
- [ ] In-app Report / Fix-Diff / About screens *(deferred to backlog)*
- [ ] Snackbar / delete-confirm dialog *(not used in v1)*

## Deliberate native adaptations (planned differences, not drift)

- Web reference is mouse-less by design (app patterns only, no hover; `report.html` keeps `:hover` / `:active` for desktop browsers)
- Back gesture, system bars, insets, and Material 3 ripple over pixel-identical CSS
- Touch targets `≥ 48 dp`, TalkBack descriptions (`"Feel score N"`, `"Schedule re-audit"`, `"Share report"`), font-scale survival
- Heavy blur/shadow effects avoided for Galaxy A35 GPU headroom
- Static Compose palette + Material Icons Core + default M3 `Typography`/`Shapes` (zero extra APK cost)
- Tap-to-re-audit on history rows powers the Fix-Diff loop; external `report.html` keeps the app lightweight and AI-ready (posture A)
- `android:allowBackup="false"` keeps audit history strictly on-device

## Queued follow-up polish (outside 0-D freeze; requires review/next UI phase)

- Fix `phase7-largefont-history.png` horizontal truncation at 200% font scale (`news.yco...` / `21 Dec, 07:4...`) by wrapping/reflowing trailing `RowActions`
- Semantic `ScoreChip` coloring (`< 60` error, `≥ 80` ok, neutral/outlined for `null`/`—`)
- Replace `#0B6BCB` placeholder `ic_launcher_background` and ring vector with pulse-teal brand mark (deferred per owner 2026-12-21)
- In-app Report / Fix-Diff (incl. side-by-side before/after shots) / About screens (deferred to backlog)

## Screenshot comparison (per UI phase — recorded in phase docs)

- Phase 2 (`docs/phases/02-home.md`, `phase2-montage.png`) — Home content/loading/empty/error/clipboard/dark/200%/audit-run · self-review 49/60 · deltas reconciled here 2026-12-21
- Phase 3 (`docs/phases/03-exploration.md`, `phase3-montage.png`) — Walk + Manual watch · reconciled here 2026-12-21
- Phase 4 (`docs/phases/04-audit-engine.md`, `phase4-montage.png`) — Score run · reconciled here 2026-12-21
- Phase 5 (`docs/phases/05-report-share.md`, `phase5-montage.png`) — DONE Open/Share actions + external report suite · self-review 50/60 · reconciled here 2026-12-21
- Phase 6 (`docs/phases/06-scheduled-reaudit.md`, `phase6-montage.png`) — History trend/schedule + `ScheduleDialog` · self-review 51/60 · reconciled here 2026-12-21
- Phase 7 (`docs/phases/07-polish-motion-budgets.md`, `phase7-montage.png`) — Motion mid-crossfade, dark DONE, 200% font history · self-review 50/60 · truncation queued above
