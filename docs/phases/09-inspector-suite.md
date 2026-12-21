# Phase 09 — Full-Screen Inspector, `>_` Terminal, 3D/CSS, Desktop Mode, Report & Settings

Date: `2026-12-21` · Branch: `arena/4d9377f0-pagepulse` · Owner approved: `"Okay write all the features that i and you suggest together"`

## Scope delivered

1. **Stability & Navigation**
   - Single persistent hoisted `AndroidView(WebView)` in `AuditRunScreen` across `LOADING` / `MANUAL` / `WALKING` / `CAPTURING` / `DONE` (fixes Manual watch white screen and preserves the live page on Finish).
   - `BackHandler` everywhere: sheet collapse → WebView back → exit screen; `doubleBackToExit` toast on Home.
   - Safe JS read-only observer (`MotionCssInspector.JS_MANUAL_OBSERVER` + `JS_DRAIN_QUEUE`, zero `@JavascriptInterface`) recording manual taps (never form input values), uncaught JS errors, unhandled promise rejections, and failed resource loads.
   - Fast `onReceivedError` / SSL failure handling; `MainActivity` preserves state across orientation changes (`configChanges="orientation|screenSize|screenLayout|keyboardHidden"`).

2. **Full-Screen Inspector + Draggable Bottom-Up Sheet**
   - `BottomSheetScaffold` collapsed by default so the live website owns the screen.
   - 4 tabs: **Steps** (width chips, pin note, highlight boxes, Finish, transcript), **Checks** (3D/CSS card + findings + copy prompt), **Console** (200-entry buffer, `LOG`/`INFO`/`WARN`/`ERROR` filters, Copy/Clear), **Terminal `>_`** (tucked behind dedicated `>_` pill button, quick chips, single-line input, `Paste batch` dialog, `Copy result`).

3. **Allowlisted Offline Command Terminal (`CommandRunner.kt` + `TerminalFormatter.kt`)**
   - Commands: `resize`, `open`, `reload`, `back`, `scroll`, `check overflow|tap|motion|3d|css|a11y|text|fps|all`, `desktop`, `landscape`, `fit`, `zoom`, `info`, `tap menu`, `highlight [issues|clear|<selector>]`, `shot [label]`, `flag <note>`, `audit`, `diff`, `export`, `console`, `help`, `history`, `copy`, `clear`.
   - Zero arbitrary JS `eval`, zero in-app LLM/API keys (AI Posture A preserved).

4. **3D Animations, CSS Level & FPS Inspector (`MotionCssInspector.kt`)**
   - Detects CSS 3D transforms, `preserve-3d`, `perspective`, `backface-visibility`, WebGL/oversized `<canvas>`, active Web Animations, GPU-safe vs layout-thrashing transition properties, `backdrop-filter`, `will-change`, modern CSS (`grid`, `subgrid`, `:has()`, `@container`, `@supports`, CSS vars), and a short 600 ms `requestAnimationFrame` device FPS probe.

5. **Desktop Viewport Mode & Multi-Width Testing**
   - Presets: `360 / 390 / 430 / 480 / 768 / 1280×720 / 1440×900 / 1920×1080`.
   - True desktop CSS width rendered inside `BoxWithConstraints` and scaled down via `graphicsLayer` (`Fit screen` or `1:1 pan`), optional Desktop Chrome User-Agent toggle, and `Landscape` orientation lock via `DisposableEffect`.

6. **In-App Report & Fix-Diff, Settings & Visual Polish**
   - `ReportViewerScreen`: Feel Score ring, 6-dim bars, Fix-Diff card with swipeable Before/After screenshot slider, screenshots strip, 3D/CSS summary, manual notes, findings with `Copy fix` prompt, Open HTML / Share ZIP / Copy AI.
   - `ReportSuite` embeds base64 PNG screenshots inside `report.html` (capped at `1.5 MB` per image, backward compatible with `ReportBuilderTest`) and writes `shots/meta.json` for fast in-app viewing.
   - `SettingsScreen`: ThemeMode (System/Light/Dark), double-back exit, default widths (incl. `480`), timeout, desktop UA, base64 toggle, re-audit interval (`ScheduleStore.allScheduled()`), cache usage + Clear all history dialog, About + Feel Score explainer + licences, honest note explaining Android's cleartext `http://` restriction (`scripts/security-scan.sh:40` blocks `usesCleartextTraffic="true"`).
   - `HomeHistory`: 200% font vertical stacking reflow, semantic `ScoreChip` colors (`<60` error / `60–79` teal / `≥80` ok), tap opens saved report with dedicated 48 dp `Re-audit` button.
   - Launcher mark updated from `#0B6BCB` to brand `#00A99D` pulse teal.

## Tests added
- `CommandRunnerTest.kt`
- `MotionCssInspectorTest.kt`
- `SettingsStoreTest.kt`
- `ReportBuilderTest.kt` (inline base64 shots, 3D/CSS metrics, pinned notes XSS escaping, `findingFixPrompt`)
