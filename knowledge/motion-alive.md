# Motion & aliveness — native Android track

> Companion to [`visual-pass.md`](visual-pass.md) dimension 6. This native
> Android file is frozen into app repos as `knowledge/motion-alive.md`. Web
> projects receive their own track-specific copy from AppFlow's
> `webplaybook/knowledge/motion-alive.md` at the same path inside the site
> repo. Do not apply web CSS requirements or loop-count targets mechanically
> to native UI.

## Contract

- Motion explains cause and effect: input feedback, state changes, navigation,
  and the arrival or dismissal of temporary UI. Use the app's approved
  Material/Compose motion language and keep durations/easing consistent.
- Prefer small, purposeful transitions that preserve context. Avoid animating
  layout on every frame when a transform/alpha or a static state change is
  clearer; measure performance before adding complex motion.
- Every temporary surface that animates in (dialog, sheet, snackbar, menu,
  progress indicator) has a coherent completion or dismissal path. The user
  can still complete the task if animation is unavailable or stopped.
- Continuous motion is exceptional on Android: it must communicate active
  progress or state, stop when that state ends, and not obscure content or
  drain attention/battery while idle. Web's ≥4 ambient loops and ≥6 loop-type
  counts do not apply to native apps.
- Respect the current Android system animation-duration scale and relevant
  accessibility motion preferences where the platform APIs provide them.
  Verify behavior with animations reduced/disabled; essential information,
  focus, and state must remain clear. Re-check platform guidance when building
  against a new Android API level.
- Motion is never the only signal for success, error, selection, or progress.
  Keep state perceivable without movement and retain normal touch-target,
  contrast, and focus requirements.

## Visual Pass dimension 6 — native scoring

Score 1–10 against the approved UI direction and recorded motion personality:

1. Touch, selection, and loading states give prompt, consistent feedback.
2. Navigation and temporary UI have intentional entry/exit behavior, without
   trapping focus or delaying the user's next action.
3. Motion clarifies a state change rather than adding decoration or noise.
4. Reduced/disabled system animations leave every screen and task complete.
5. Continuous animation is justified, bounded to an active state, and
   performant on the target low-end device.
6. The motion character matches the recorded direction; calm restraint is
   valid, but missing feedback or incomplete transitions are not.

Do not score a native app down for lacking decorative infinite loops. Do score
it down for motion that is inaccessible, inconsistent, distracting, janky, or
missing where it communicates an interaction. Apply the shared Visual Pass
threshold (each dimension ≥7, total ≥48/60) and record scores and fixes in the
phase record.
