# Visual Pass — the scored visual-quality gate (both tracks)

> CI proves correctness; it cannot see how something looks. Screenshot
> diffs prove *no change*, not *good* — a consistently ugly screen passes
> a pure pixel-diff gate. The Visual Pass closes that hole **without**
> pretending CI can judge beauty: it is deliberately agent-run, not a CI
> row. This file is the **canonical rubric** for both tracks (web and
> Android); the track files only say when to run it:
> `webplaybook/knowledge/quality-gates.md` §6 (site phases),
> `knowledge/fast-quality-no-device.md` §1 (app phases).
> Established 2026-12-17 as an agent decision (reversible on owner
> objection).

## The rule

- **When:** every phase that ships UI, before its "Done means" may be
  claimed — alongside green CI, never replacing it.
- **Yardstick:** the phase's approved design target — the frozen tokens,
  the reference site, and any owner mockups
  (`knowledge/owner-design-inputs.md`). Scoring is against **this
  project's approved design**, not generic taste.
- **Score six dimensions 1–10:**
  1. **Spacing & alignment** — consistent scale, no arbitrary values;
  2. **Colour/token adherence** — zero off-palette values;
  3. **Typography hierarchy** — roles used correctly, scale respected;
  4. **Component consistency** — one visual language; no unstyled or
     default-looking elements;
  5. **State completeness & finish** — loading/empty/error/dark/
     large-font styled, not bare;
  6. **Motion & aliveness** — use the track-specific
     `knowledge/motion-alive.md`: for web, ambient loops above the fold
     (≥4 distinct), every overlay exits, ≥6 loop types, one narrative
     entrance, feedback on every interactive element, and reduced-motion
     honored; for Android, purposeful state/touch feedback, entry/exit
     choreography, and platform animation-scale/reduced-motion behavior.
     Score against the recorded motion personality (calm is not accidentally
     still; web loop counts are not imposed on native UI).
- **Pass:** every dimension ≥ 7 **and** total ≥ 48/60.
- **Fail → the phase is not done:** fix, re-score. Scores plus the top
  findings go in `docs/phases/NN-<slug>.md` — auditable numbers, not
  vibes.
- **Engine:** the bundled `pbakaus/impeccable` critique skill (playbook
  `plugins/registry.md`) when the plugin set is loaded; the rubric above
  is the standard either way. Where a browser or screenshot tool exists,
  score the **rendered** output; otherwise score the built output and
  code against the design spec — never the author's intentions.
- **Android:** the same rubric scores the phase's screenshot set against
  the frozen reference, on top of the pixel-diff contract
  (`fast-quality-no-device.md` §1).
- **Owner override:** taste disputes are the owner's call; an override is
  recorded in `docs/DECISIONS.md`, never silent.

## Where it is recorded

- Phase record (`docs/phases/NN-<slug>.md`): the six scores, the total,
  and what was fixed or waived.
- Definition of done: `webplaybook/knowledge/quality-gates.md` §5 (web),
  `knowledge/fast-quality-no-device.md` §4 (app).
