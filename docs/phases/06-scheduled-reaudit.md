# Phase 6 — scheduled re-audit + notification

- Status: ✅ (built; Visual Pass self-review by agent, **owner ratification
  pending**) · Date: 2026-12-21
- **APK:** from this phase's CI run — *shows: history rows with score-trend
  delta (+16) and a schedule calendar (teal = scheduled); "Schedule
  re-audit?" rationale dialog justifying POST_NOTIFICATIONS; after 24 h the
  worker re-audits headlessly and notifies "Feel score improved 62 → 78"*

## Completed

- 6.1 — **WorkManager re-run** (`reaudit/ReauditScheduler` +
  `ReauditWorker`, WorkManager **2.12.0** — `work-runtime`, ktx is empty
  since 2.12): one-shot unique work per audit (`reaudit-<id>`), 24 h
  initial delay, `NetworkType.CONNECTED`; the worker runs the **full
  scripted pipeline headlessly** on an application-context WebView
  (`WebViewFactory` — identical settings to the on-screen run), so the
  scheduled run produces the same report/ZIP artifacts — ✅
- 6.2 — **Delta notification** (`ScoreDelta`, pure): "Feel score improved
  62 → 78 (+16) for <host>" / dropped / unchanged; posted only with
  POST_NOTIFICATIONS granted (silent no-op otherwise) with a dedicated
  channel — ✅
- 6.3 — **History trend** (`ScoreTrend`, pure): each row shows the score
  delta vs the previous audit of the same URL; schedule state shown by the
  calendar icon (teal = scheduled, tap again to cancel) — ✅
- 6.4 — **Permission justified in UI**: the "Schedule re-audit?" dialog
  explains the 24 h re-run and why notification permission is asked; the
  schedule is stored even if the grant is denied — ✅
- 6.5 — **Visual Pass**: `phase6-history.png` + `phase6-schedule-dialog.png`
  (both verified visually) + 14-frame `docs/visual-pass/phase6-montage.png`
  — ✅

### Visual Pass scores (self-review — owner ratification pending)

| frame | spacing | colour | typography | consistency | state | motion | total |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `phase6-history` | 8 | 9 | 8 | 9 | 9 | 7 | 50 |
| `phase6-schedule-dialog` | 9 | 9 | 9 | 9 | 9 | 7 | 52 |
| **combined** | | | | | | | **51/60** |

History frame: +16 delta in brand teal beside the newer same-URL run,
scheduled calendar tinted teal vs grey unscheduled, chips/rows unchanged
from earlier frames. Dialog: scrim, rationale copy, Not now / Schedule.

## Decisions

- Scheduled runs use the **same engine and artifact pipeline** as on-screen
  runs (walker + checks + captures + report suite) — the notification's
  delta is therefore computed from a real full audit.
- Schedule state lives in **SharedPreferences `reaudit`** (id → epoch ms);
  WorkManager owns execution, the store owns display; the worker clears it
  on every terminal path (success, failure, cancel).
- Notification id = `auditId.hashCode()`; denial of POST_NOTIFICATIONS never
  blocks scheduling (documented in the dialog copy).
- Worker e2e is **not unit-tested** (Robolectric's WebView never finishes a
  load — known harness limit): enqueue/state/store are covered by
  `ReauditSchedulerTest` + `WorkManagerTestInitHelper`; the headless run
  itself gets its on-device pass in phase 8.
- detekt: `thresholdInFiles: 14` (documented) — HomeHistory is the
  deliberate row/schedule surface.

## Follow-ups (phase 7)

- Motion personality pass, TalkBack/a11y sweep, dark/large-font completeness
  and the cold-start ≤2 s / report ≤5 s budget measurements (A35
  expectations).
