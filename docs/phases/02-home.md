# Phase 2 — Home screen & URL entry

- Status: ✅ (built; Visual Pass 49/60 self-reviewed by agent, **owner
  ratification pending** — overnight autonomy grant 2026-12-20) · Date: 2026-12-20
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
- 2.5 — **Visual Pass**: Roborazzi 1.82.0 + Robolectric 4.18.1 renders **8
  frames** at 390×844 in CI → auto-committed to `docs/visual-pass/latest/`
  (montage: `docs/visual-pass/phase2-montage.png`). Frames: content,
  loading, empty, error, clipboard banner, audit-pending (interaction
  asserted end-to-end), dark, 200% font. Pixel-verified (dark mean=26,
  distinct md5s, teal tokens present where designed).

### Visual Pass scores (self-review by agent — owner ratification pending)

| Dim | Score | Evidence |
|---|---|---|
| 1 Spacing & alignment | 8/10 | uniform 16dp insets, aligned chips/chevrons, consistent rhythm across frames |
| 2 Colour & tokens | 9/10 | single #00A99D seed light+dark, semantic error/ok, disabled states — verified by pixel stats |
| 3 Typography | 8/10 | clear hierarchy (title/body/subtitle/label), survives 200% font frame |
| 4 Component consistency | 8/10 | M3 components throughout, identical row/chip/button anatomy |
| 5 State finish | 9/10 | 8 states incl. clipboard + loading + asserted navigation |
| 6 Motion & feel | 7/10 | static evidence only; system ripples + default nav transitions; custom motion lands phase 7 |
| **Total** | **49/60** | ≥7 per dim ✓ ≥48 total ✓ |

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
