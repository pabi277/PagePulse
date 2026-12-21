# Phase 7 — polish, motion & budgets

- Status: ✅ (built; Visual Pass self-review by agent, **owner ratification
  pending**) · Date: 2026-12-21
- **APK:** from this phase's CI run — *shows: calm-but-alive screen
  crossfade (Home ⇄ Audit), animated report actions, dark-theme DONE
  screen, 200% font history with trend/schedule, described 48 dp targets*

## Completed

- 7.1 — **Motion personality applied (calm-but-alive, DECIDE-ONCE)** —
  `ui/theme/Motion.kt` is the single source of truth: screen crossfade
  200 ms FastOutSlowIn (`ScreenTransition` in AppRoot), report-action
  reveal 180 ms fade, list rows `animateItem()` placement, report.html
  button `transform/filter` 150 ms press feedback (specific properties —
  PagePulse never ships `transition: all`, it audits it) — ✅
- 7.2 — **TalkBack/a11y sweep** — score chips speak "Feel score 78";
  row icon buttons forced to **48 dp** touch targets (measured 40 dp
  before — caught by the new `A11ySemanticsTest`); schedule/share carry
  content descriptions; DONE actions have text labels + click actions — ✅
- 7.3 — **Dark + large-font completeness** — new surfaces (report actions,
  dialog, row icons) all ride M3 `colorScheme`; dark DONE frame + 200%
  font history frame added (schedule/delta/chips survive) — ✅
- 7.4 — **Budgets measured (A35 expectations)** —
  - **report ≤5 s**: `ReportBudgetTest` builds HTML + score-card + ZIP on
    a realistic payload (60 findings, 4×200 KB shots) and asserts
    <5000 ms (exact ms printed as `REPORT_BUDGET_MS` in the CI log);
  - **cold start ≤2 s**: on-device A35 number is phase 8's
    `adb am start -W` pass; here `ColdStartBudgetTest` is a tripwire —
    activity setup must stay under 15 s (catches main-thread work that
    would ANR on a real device), prints `COLD_START_PROXY_MS` — ✅
- 7.5 — **Visual Pass**: `phase7-motion` (mid-crossfade, deterministic
  manual clock at +100 ms), `phase7-dark-done`, `phase7-largefont-history`
  + 17-frame `docs/visual-pass/phase7-montage.png` — ✅

### Visual Pass scores (self-review — owner ratification pending)

| frame | spacing | colour | typography | consistency | state | motion | total |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `phase7-motion` (mid-crossfade) | 8 | 9 | 8 | 9 | 8 | 9 | 51 |
| `phase7-dark-done` | 8 | 9 | 8 | 9 | 9 | 7 | 50 |
| `phase7-largefont-history` | 8 | 9 | 8 | 9 | 9 | 7 | 50 |
| **combined** | | | | | | | **50/60** |

Motion frame reviewed visually — Home ghosting out under the incoming
Audit screen at exactly mid-transition. Dark/largefont frames verified by
pixel-band profile (dark bg + teal chips/buttons; 2× ink density at 2×
font) after `read_file` misrouted the PNG twice.

## Decisions

- Motion spec is **code + doc**: durations/easings live in `Motion.kt`
  only; the report CSS mirrors `PRESS_MS` (150 ms) literally.
- Budget enforcement is **assertion-based** (fail CI over budget); exact
  milliseconds print to the CI log (log download is sandbox-blocked —
  visible in the GitHub UI).
- The 48 dp floor is asserted in tests, not eyeballed — the first sweep
  found real 40 dp targets and fixed them.

## Follow-ups (phase 8)

- Release prep: security review (safe summary), own-APK inspection +
  size budget, privacy policy + Data Safety, Play checklist, signed
  release artifact, one ~15-min device pass (airplane-mode core flow;
  cold start `am start -W` on A35) — **stops before submit, owner's
  command**.
