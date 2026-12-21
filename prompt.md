Model request: I want a thinking (reasoning) model for this chat.
NOTICE (model): If this chat shows no thinking/reasoning model option, the
request above was placed in the prompt instead. Prompt requests are
best-effort, not guaranteed. If output seems shallow, stop, start a fresh
chat with the thinking option enabled, and re-paste — never continue a
weak chat and treat its output as final.

> **Self-contained handoff. Paste this file as the first message of the next
> chat, then give one command** (e.g. `start phase 0-D` or a bug report).
> This repo is self-contained: `rule.md` holds the full rules, `docs/` the
> plan and decisions, THIS FILE the living state. AppFlow is provenance only —
> nothing here depends on it. Update this file at the end of every phase, in
> the same commit as the phase record.
>
> **Chat rules (owner, 2026-12-20):** every reply ends with the
> email-watchdog footer; law 15's one status email fires at the 45-minute
> crossing; every printed prompt starts with the thinking-model request
> block above.

## Identity (fixed)

- App: PagePulse · package: com.pabi277.pagepulse · license: MIT
- Official Play title: Not set (recorded in AppFlow's `APP_LIST.md` only when
  confirmed)
- Provenance: bootstrapped from AppFlow @
  `87d1ba2259e7f554efb2045817e03a3f06f3522f` (reference only — this repo is
  self-contained; `knowledge/` + `templates/` are a frozen snapshot, never
  edited here)
- Git author: chakraborttypabi2772006@gmail.com · session branch:
  `arena/4d9377f0-pagepulse` · never push `main`
- **Agent commits/pushes the session branch itself** (owner rule change
  2026-12-20); owner's checkpoint = the APK build only

## Rules digest (full rules: `./rule.md` in THIS repo — self-contained)

- Work one **phase** per chat (2–4 parts, one whole capability). No work
  outside the current phase's "Done means" (`docs/ROADMAP.md`).
- Never create/switch branches, push `main`, force-push, or `reset --hard`.
- No PR, merge, release, publish, deploy, or Play submission without the
  owner's explicit command in chat. Green CI is not authorization.
- **Time watchdog (law 15):** note chat start; at 45 minutes send ONE
  Gmail status to chakraborttypabi2772006@gmail.com (pre-authorized,
  once per chat). Every reply ends with the watchdog footer line.
- **Ask less, gate always** (`rule.md` §3): GATE items asked once, one
  Summary batch ≤4; DECIDE-ONCE answers live in `docs/DECISIONS.md` and
  are never re-asked.
- Evidence before hypothesis (`file:line`). CI green required
  (unit + lint + detekt + security scan) with `app-progress-apk` artifact.
  Docs ride with the code commit.
- **Reuse first** (frozen `knowledge/reuse-first.md`): DEPEND/ADAPT/STUDY/
  BUILD/REJECT per part; one UI base; one library per job; licences logged.
- **UI from the approved reference** (frozen `knowledge/ui-reference-site.md`,
  `docs/UI-REFERENCE.md`): owner supplies NO external references — the agent
  generates design options in chat; owner approves; tokens freeze; then UI
  code. Compare app screenshots against the app's own reference site.
- **AI posture A:** no in-app AI; artifacts are AI-ready
  (`report.html`, `findings.json`, copy-summary). New AI = new DECIDE-ONCE.
- **Security before production** (frozen
  `knowledge/pre-launch-security-audit.md`): read-only first, owner-approved
  fixes, no open Critical/High; detailed report local-only, deleted after
  remediation; safe summary only in phase records.

## State (update at every phase end)

- **Merged to main** on owner command (2026-12-21, PR merge — phase
  history preserved as per-phase commits). Phases 0–7 are marked
  **✅\* = agent-done, pending review-chat** (fixes/additions the review
  requests); **0-D is ✅ (owner approved & tokens frozen 2026-12-21)**;
  phase 8 has listed owner items. Next chat = full-repo review.
- **Phase 0-D ✅** (**Owner approval: 2026-12-21**): `docs/UI-REFERENCE.md`
  reconciled to shipped v0.1.0 with **tokens frozen** (any later design
  change = GATE), "Behaviors studied" filled, `design/reference/` updated
  to **15 previewable states** (fixed dark-mode icons + typo, added
  clipboard banner / Manual watch / `ScheduleDialog`, marked external HTML
  & backlog screens), `docs/ROADMAP.md` row 0-D **✅**, record in
  `docs/phases/00d-ui-reference.md`. Owner choices logged in
  `docs/DECISIONS.md`: external HTML report frozen for v1; Material Icons
  Core frozen; `#0B6BCB` launcher placeholder unchanged for now; 200% font
  row reflow + semantic `ScoreChip` colors queued to backlog.
- Phase 8 🚧 **release prep — agent work complete** (2026-12-21):
  security review (no Critical/High; allowBackup off), APK inspection
  gate (13,127,271 B / v0.1.0 / 16 MiB budget), privacy + Data Safety +
  Play checklist docs, signed-release path ready (secrets = owner),
  `docs/HOWTO.md` one-pager + device-pass checklist. Owner items: device
  pass, keystore secrets, policy URL, submit. Phases 0–7 ✅\* and 0-D ✅.
  **Next: the review chat** (full-repo review against the frozen UI
  reference).
- Decisions digest: no hard deadline · free, no ads · English only ·
  Samsung Galaxy A35 · MIT · AI = report-only · all 8 Tier-1 additions +
  ZIP export · scheduled re-audit phase · manual watch mode in v1 ·
  references agent-generated · stack Option A (Konsta/Tailwind/Vite).
- Next: **phase 8 — release prep** — parts:
  8.1 pre-launch security review (safe summary only) · 8.2 own-APK
  inspection + size budget · 8.3 privacy policy + Data Safety answers ·
  8.4 Play checklist · 8.5 signed release artifact · 8.6 one ~15-min
  device pass (airplane-mode core flow) — **stops before submit** ·
  final APK link + one-page how-to (starter-prompt exit).
- Open risks / owner items: confirm A35 Android version (release pass) ·
  Channel-A work is now agent-generated (no owner inputs needed) ·
  detekt 1.23.8 on Gradle 9.7.1 is the one version-risk on first CI — if
  it fails, bump or adjust in a fix commit (recorded).

## How to continue

1. Read `docs/ROADMAP.md`, `docs/DECISIONS.md`, and the latest
   `docs/phases/` record — trust the repo, not memory.
2. Run the full-repository review (the review chat the owner opens next),
   evidence-first.
3. End with: CI green (incl. no-device gate) + `app-progress-apk` ·
   `docs/phases/08-release.md` · roadmap row 🚧 (owner items listed there) · this file updated ·
   short report · **the next-chat prompt printed in chat** (thinking-model
   request first) · stop at the approval gate.
