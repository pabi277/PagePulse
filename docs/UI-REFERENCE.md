# UI reference — PagePulse

> The design specification for this app's UI: a disposable, phone-shaped
> UI-only website, owner-approved before any app UI code (frozen
> `knowledge/ui-reference-site.md`). The reference's code is never copied
> into the app — only tokens, measurements, and the component inventory
> cross over.
>
> **Owner decision 2026-12-20:** the owner supplies **no** external
> references (sites, screenshots, comparator installs). The agent
> **generates the design options in chat**; the owner picks/approves in
> chat. The approval gate and token freeze below are unchanged.

## Reference

- Stack (DECIDE-ONCE, one only): **Option A — Vite + Tailwind + Konsta UI
  (Material theme) + Lucide** — default per frozen `web-ui-references.md`
  §7; agent decision 2026-12-20, reversible on objection (re-approval if changed)
- Location: `design/reference/` (disposable; never shipped, never in the APK)
- Preview: pending — agent presents options in chat at phase 0-D; owner
  approves in chat (date to record)

## Play Store comparables — behavior research only

| App / India Play listing + search phrase | Checked (UTC) | Visible evidence & limitations | Owner used it? |
|---|---|---|---|
| PageSpeed: SEO Checker & Audit (com.bigballi.pagespeed) | 2026-12-20 | Search-index content; server-side Lighthouse; no rank claims | No — external references waived by owner (2026-12-20) |
| Website SEO Checker – Toolszu (com.websiteseochecker.android) | 2026-12-20 | Search-index content; SEO-only; no rank claims | No — same waiver |
| Mobile Simulator (Chrome extension) — behavior only, not Play | 2026-12-20 | Multi-width preview + screenshots + audit; not Android | No — cited only |

- Owner screenshots/observations: **none (waived 2026-12-20)** — no
  competitor assets exist for this project; nothing to gitignore, nothing
  to clean up later. Clean-room posture: never copy code, text, icons,
  assets, or distinctive composition from any of the above.
- Behaviors studied (no copied assets): *(to be filled at 0-D from
  agent-generated options)* — job/state/interaction → original design response

## Approval

- *(pending phase 0-D — owner approves generated options in chat; record
  date + stack + what was approved here and in docs/DECISIONS.md)*
- Changes after approval (direction changes re-open the gate):
  - *(none yet)*

## Screens (one row per screen AND state)

| Screen / state | Reference page | Target composable(s) | Status |
|---|---|---|---|
| Home — content (URL field, Audit button, history list) | pending 0-D | pending | 📋 |
| Home — loading (audit in progress, per-width progress, cancel) | pending 0-D | pending | 📋 |
| Home — empty (no audits yet) | pending 0-D | pending | 📋 |
| Home — error/offline (bad URL, load failure, timeout) | pending 0-D | pending | 📋 |
| Home — dark mode | pending 0-D | pending | 📋 |
| Home — large font (system scale) | pending 0-D | pending | 📋 |
| Report — score card + findings + thumbnails | pending 0-D | pending | 📋 |
| Report — Fix-Diff (± vs previous audit) | pending 0-D | pending | 📋 |
| Report — share sheet entry (Share → PagePulse) | pending 0-D | pending | 📋 |
| Walker transcript (agent-style step log, Mika STUDY) | pending 0-D | pending | 📋 |
| Notification — "score improved" (scheduled re-audit) | pending 0-D | pending | 📋 |
| About / licences | pending 0-D | pending | 📋 |

## Tokens (frozen on approval — app theme is generated from these)

- Colours (hex): seed/primary [ ] · surface [ ] · background [ ] ·
  error [ ] · text primary/secondary [ ] · dark scheme checked [ ]
  *(bootstrap theme in `ui/theme/Theme.kt` is a placeholder until freeze)*
- Type scale → Material 3 roles: [role: size/weight → typography role] *(pending)*
- Spacing: 4/8dp scale · screen padding [ ] · gaps [ ] · row height [ ] *(pending)*
- Shape/elevation: radii [ ] · elevation levels [ ] *(pending)*
- Icons: [Lucide — one set, web↔Compose parity] · Font: [pending]*

## Component inventory (= the app's Compose checklist)

- [ ] URL text field · [ ] primary Audit button · [ ] history list row
  (thumbnail + URL + score chip + date) · [ ] top app bar · [ ] progress
  step card (walker transcript) · [ ] findings card (severity colour) ·
  [ ] score dial/card · [ ] share + diff buttons · [ ] dialog (delete
  audit?) · [ ] snackbar (copied/toast states) — token roles noted at freeze

## Deliberate native adaptations (planned differences, not drift)

- Web reference is mouse-less by design (app patterns only, no hover)
- Back gesture/system bars/insets, Material 3 ripple over pixel-identical CSS
- Touch targets ≥48dp, TalkBack order/descriptions, font-scale survival
- Heavy blur/shadow effects simplified for low-end GPU (A35 target)

## Screenshot comparison (per UI phase)

- Phase [N] — [screen]: reference vs app screenshot reviewed in phase
  record · differences fixed: [ ] · deliberate adaptations above: [ ]
