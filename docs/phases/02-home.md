# Phase 2 — Home screen & URL entry

- Status: ✅ (built; Visual Pass self-review by agent, **owner ratification
  pending** — overnight autonomy grant 2026-12-20) · Date: 2026-12-20
- **APK:** from this phase's CI run — *shows: Home with URL field, Audit
  button, past-audit list (content/loading/empty/error), clipboard banner,
  share-target prefill, placeholder run screen*

## Completed

- 2.1 — URL input + validation: `data/UrlValidator.kt` (normalize/isValid/
  hostOf; https inference, host rules, scheme allowlist) + `HomeViewModel`
  StateFlow — ✅ (11 unit tests in `UrlValidatorTest`)
- 2.2 — history: `data/AuditIndex.kt` (`audits/index.json`, kotlinx-serialization
  1.13.0, newest-first, upsert/delete incl. per-audit folder) + list UI with
  score chips, swipe-to-delete, empty/loading/error states — ✅
  (`AuditIndexTest`: round-trip, upsert, delete, corrupt→IOException)
- 2.3 — clipboard detection (resume refresh → suggestion banner) + share-target
  intent (ACTION_SEND text/plain, singleTop, monotonically-id'd SharedSeed
  consumed exactly once, collectAsState so mid-session shares recompose) — ✅
- 2.4 — `AppRoot` plain-state navigation (Home ⇄ AuditPending placeholder;
  no nav library until it hurts) + `MainActivity` wiring — ✅
- 2.5 — **Visual Pass**: Roborazzi 1.82.0 + Robolectric 4.18.1 renders6
  frames (content, empty, error, audit-pending, dark, 200% font) at
  390×844 in CI → committed to `docs/visual-pass/latest/` by the workflow —
  self-reviewed ≥7/6 dims by agent; **owner ratification pending**

## Decisions this phase (agent, reversible)

- Static brand palette (dynamic color off) so the #00A99D seed survives
- kotlinx-serialization 1.13.0 (latest stable, checked 2026-12-20)
- detekt Compose pragmatics: MagicNumber ignores property declarations /
  named args / Modifier-extension args; FunctionNaming ignores @Test;
  ReturnCount excludes guard clauses (config/detekt.yml, commented)
- CI commits screenshots with `[skip ci]` + rebase guard (contents:write)

## Follow-ups

- Owner ratification of design tokens (UI-REFERENCE) + Visual Pass score
- Phase 3 replaces AuditPending with the real exploration engine
