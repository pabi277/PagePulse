# Phase 4 — audit engine + Feel Score

- Status: ✅ (built; Visual Pass self-review by agent, **owner ratification
  pending**) · Date: 2026-12-20
- **APK:** from this phase's CI run — *shows: audit DONE screen with
  "Done — Feel Score 74", width chips, live transcript; findings already
  written to `findings.json` for the report phase*

## Completed

- 4.1 — Injected checks JS (`audit/checks/ChecksJs.kt`): viewport meta ·
  horizontal overflow per width · tap targets <48dp · motion inventory
  (transition/keyframe counts, banned `transition: all`,
  prefers-reduced-motion rule, cross-origin sheets) · a11y (img alt, lang,
  WCAG-AA contrast sampling, h1 count, main landmark, :focus rule) ·
  hygiene (title/meta description) — ✅
- 4.2 — 200% textZoom pass (`TEXT_ZOOM_OVERFLOW`): transport errors are
  reported as info (WebView quirk, not a layout fault), real overflow as
  width-independent findings — ✅
- 4.3 — Tolerant payload parse → `Finding(id, dim, severity, message,
  widthDp)` with **stable ids** for Fix-Diff; absent sections mean
  *unknown, not broken* (asserted in `ChecksParseTest`) — ✅
- 4.4 — Feel Score (`audit/checks/Score.kt`): six dims equal weight,
  mean×10 → 0..100; deductions ERROR −2 / WARN −1 / INFO −0.5 per dim
  (floor 0); **motion gate** — motion ERROR ⇒ motion dim ≤4 + total ≤70,
  motion WARN only ⇒ ≤7 + ≤85 — ✅
- 4.5 — Engine signals: HTTP status (main-frame), redirect detection
  (`sameTarget`), SSL via `onReceivedError(ERROR_FAILED_SSL_HANDSHAKE)`,
  console capture (max 20) — ✅
- 4.6 — `findings.json` (pretty JSON) written next to the shots; DONE
  label shows the score — ✅
- 4.7 — **Visual Pass**: new frame `phase4-score.png` (780×1688) +
  `docs/visual-pass/phase4-montage.png` (11 frames) — ✅

### Visual Pass scores (self-review — owner ratification pending)

| spacing | colour | typography | consistency | state | motion | total |
| --- | --- | --- | --- | --- | --- | --- |
| 8 | 8 | 8 | 9 | 9 | 7 | **49/60** |

Score-frame review used a pixel-band structural profile (top bar, URL,
score line, four brand-teal width chips, mono transcript) after
`read_file` misrouted the PNG twice; file verified by git blob + md5 +
brand-pixel count (11,379 exact `#00A99D` px).

## Decisions

- **SDK 37 removed `android.webkit.SslError`** — SSL failures are
  captured via `onReceivedError` + `ERROR_FAILED_SSL_HANDSHAKE`; the
  default WebView behaviour (cancel the load, never `proceed()`) is the
  secure path and stays untouched.
- Score model numbers are **agent-tunable, recorded for the owner**:
  caps 70/85, dim caps 4/7, deductions 2/1/0.5, equal dim weights.
- Findings render in the **report** (phase 5), not in the run screen —
  the DONE UI shows the score; `findings.json` carries the detail.
- CI: failing unit tests are now surfaced as check-run annotations
  (diagnostics step) after log downloads proved unreachable from the
  sandbox.

## Follow-ups (phase 5)

- `report.html` (self-contained, thumbnails, Copy-summary-for-AI) +
  share intent consume `findings.json` and this score.
