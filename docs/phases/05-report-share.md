# Phase 5 — report suite (HTML + PNG + ZIP + Fix-Diff + share)

- Status: ✅ (built; Visual Pass self-review by agent, **owner ratification
  pending**) · Date: 2026-12-21
- **APK:** from this phase's CI run — *shows: DONE screen with Feel Score +
  **Open report** / **Share report** actions; history rows gain a share
  icon when a report.zip exists; report.html opens in the browser and the
  ZIP lands in the share sheet*

## Completed

- 5.1 — **`report.html`** (`audit/report/ReportBuilder.kt`): self-contained
  (inline CSS, one inline copy script, zero network) — score card with six
  dim bars + motion-gate note · Fix-Diff card · findings grouped by
  severity with stable ids · 4 screenshots · transport/console section ·
  copy-summary block · HTML-escapes all dynamic text (asserted) — ✅
- 5.2 — **Copy summary for AI**: plain-text block (`aiSummary`) in a `<pre>`
  + button (clipboard API with `execCommand` fallback, "Copied ✓" feedback)
  — ✅
- 5.3 — **score-card.png** (`ScoreCardRenderer`, 1080×780 Canvas) ·
  **ZIP export** (`ReportPackager` → `report.zip`: report.html +
  findings.json + score-card.png + screenshots, flat so relative image
  paths work) — ✅
- 5.4 — **Fix-Diff vs previous audit of the same URL**
  (`ReportSuite.previousAudit`, tolerant of junk): score delta (62 → 74
  (+12)), **+N new / −M fixed / K unchanged** listed with marks — ✅
- 5.5 — **Share intent + reopen**: FileProvider (`com.pabi277.pagepulse
  .fileprovider`, `res/xml/file_paths.xml` → filesDir/audits) ·
  `ShareUtils` intent builders (testable without launching) · DONE-screen
  Open/Share buttons · history share icon · history tap still re-audits
  (the Fix-Diff loop) — ✅
- 5.6 — **Visual Pass**: `phase5-report.png` (780×1688) + 12-frame
  `docs/visual-pass/phase5-montage.png` — ✅

### Visual Pass scores (self-review — owner ratification pending)

| spacing | colour | typography | consistency | state | motion | total |
| --- | --- | --- | --- | --- | --- | --- |
| 8 | 9 | 8 | 9 | 9 | 7 | **50/60** |

Frame verified visually this round (image returned correctly): header →
URL → "Done — Feel Score 74" → four teal width chips → **Open report
(outlined) + Share report (filled brand)** → mono transcript; blank
WebView area below is Robolectric's never-loading WebView (same as
earlier frames).

## Decisions

- **DONE screen no longer auto-exits** — `Event.Finished` removed; the run
  screen stays so the score and report actions are reachable; Back from
  DONE/ERROR/CANCELLED exits without cancelling. History tap re-audits
  (Fix-Diff baseline loop).
- Artifact assembly lives in **`ReportSuite`** (keeps the engine under
  detekt limits); failure → `reportReady=false` (no buttons) but the audit
  still finishes with its score.
- FileProvider caches path roots **statically** → Robolectric tests must
  keep positive lookups in one method (fresh dataDir per method).
- ZIP layout is **flat** (report + JSON + card + shots at zip root) so the
  report's relative `w*.png` paths resolve after unzip.
- Report budget: generation is local string/Canvas/zip over ~10 small
  files — no network, no decode; formal ≤5 s measurement is phase 7's
  on-device budget pass.

## Follow-ups (phase 6)

- Scheduled re-audit + "Feel score improved 62 → 78" notification reuses
  `ReportSuite` + `AuditIndex`; history trend reads `feelScore`.
