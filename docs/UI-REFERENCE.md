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
  §7; agent decision 2026-12-20. Built versions: Vite 8.4.4, React 19.3.1,
  Konsta 5.6.0, Tailwind 4.3.5, lucide-react 1.94.0 (pinned in
  design/reference/package-lock.json, checked 2026-12-20)
- Location: `design/reference/` (disposable; never shipped, never in the APK)
- Preview: **draft v0.1 built 2026-12-20** — 12 phone-framed states at
  `design/reference/` (Vite build, served as live preview + `npm run build`
  output). Owner approval PENDING (owner asleep 2026-12-20 night, granted
  build autonomy "do as you like"; ratification requested on return —
  tokens NOT frozen until then)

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

- 2026-12-20 — agent BUILT draft v0.1 autonomously (owner granted overnight
  autonomy; ratification explicitly pending). **Tokens not frozen; no app UI
  phase may claim approval until the owner ratifies or corrects in chat.**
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

- Colours (hex) — DRAFT (candidates, freeze on approval):
  seed/primary **#00A99D** (pulse teal; Konsta Material tonal pairs derived
  automatically — e.g. light primary #1E6A63, dark primary #00675F) ·
  surface light #FFFFFF / dark #111A2A · background light #F7F9FA-ish /
  dark **#0B1220** · error **#E5484D** · warn **#F5A524** · info
  **#3B82F6** · ok **#22C55E** · text primary **#0F172A** · text secondary
  **#64748B** · dark scheme present in reference state 5
- Type scale → Material 3 roles — DRAFT: title 28/34 bold · headline 22/28
  semibold · body 16/24 · label 14/20 medium · caption 12/16 · tabular
  numerals for scores (Roboto) — mapped to Material3 typography roles at freeze
- Spacing — DRAFT: 4/8 scale · screen padding 16 · card gap 12 · row height
  ~56 (list) — screen padding/gaps to confirm at freeze
- Shape/elevation — DRAFT: card radius 14–16 · button radius 12 (square
  Material fill) · chip/pill 999 · elevation = hairline borders + soft
  shadows (calm instrument look)
- Icons: **Lucide** (one set, web↔Compose parity) · Font: **Roboto**
  (system on Android — zero APK cost)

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
