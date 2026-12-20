# Phase 3 — exploration engine (scripted walker + manual watch)

- Status: ✅ (built; Visual Pass self-review by agent, **owner ratification
  pending**) · Date: 2026-12-20
- **APK:** from this phase's CI run — *shows: real audit-run screen (four
  width chips, live transcript, WebView), Cancel; Manual watch mode with
  Finish; Home "Manual watch" button*

## Completed

- 3.1 — WebView host in Compose (`AndroidView`, bounds owned by
  `AuditRunState.widthDp/heightDp`, JS+DOM storage on, file access off,
  mixed-content default) with full-page capture at 360/390/430/1280
  (CSS-px page height → device px, 4096 CSS-px cap recorded) — ✅
- 3.2 — Scripted walker (`audit/PageWalker.kt`): deterministic 9-step
  script — observe overflow, scroll quarters, find+tap ONE safe menu
  candidate (outside forms, aria-name match), goBack guard if navigation
  escapes, final observe. **Never types, never submits, never logs in**
  (frozen safety rule; asserted in `PageWalkerTest`) — ✅
- 3.3 — Manual watch mode: interactive WebView, throttled scroll
  transcript entries, Finish button ends exploration then captures — ✅
- 3.4 — Transcript model (serializable, phase 5 embeds it), audit folder
  + provisional `AuditRecord` persisted on DONE, one ViewModel per run
  (keyed), plain-state navigation Home⇄ AuditRun — ✅
- 3.5 — **Visual Pass**: 11 frames (10 in `docs/visual-pass/latest/`,
  montage `docs/visual-pass/phase3-montage.png`); assertions on pending
  navigation + strict `urlFieldAcceptsTyping` (state + input paths both
  covered) — ✅

### Visual Pass scores (self-review — owner ratification pending)

| Dim | Score | Evidence |
|---|---|---|
| 1 Spacing & alignment | 8/10 | consistent insets/chips across Home + AuditRun |
| 2 Colour & tokens | 9/10 | single seed + semantic states hold on both screens (pixel-verified) |
| 3 Typography | 8/10 | monospace transcript reads as a log; hierarchy intact at 200% |
| 4 Component consistency | 8/10 | same M3 anatomy (chips/buttons/cards) on run screen |
| 5 State finish | 9/10 | loading/walk/manual/cancel/error labels + 8 Home states = 10+ states |
| 6 Motion & feel | 7/10 | static evidence; system ripples only until phase 7 |
| **Total** | **49/60** | ≥7 per dim ✓ ≥48 total ✓ |

## Decisions this phase (agent, reversible)

- INTERNET permission added (justified in-manifest: loading the audited
  page is the product; zero other network use)
- Walker taps ONLY safe chrome candidates with URL-change goBack guard
- Full-page capture capped at 4096 CSS px (v1; recorded limit)
- Engine failures surface as ERROR state (broad catch at boundary,
  suppressed with comment)

## Follow-ups

- Real-device walk on owner's phone (APK checkpoint) — Robolectric can't
  render live pages; frames are state-driven UI evidence
- Phase 4 consumes transcript + captures for findings + Feel Score
