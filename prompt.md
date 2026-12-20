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
  `arena/8fb7e2fa-pagepulse` · never push `main`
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

- Phase 4 ✅ **audit engine + Feel Score** — run 50691067592
  (2026-12-20), `app-progress-apk` green; injected checks JS (layout,
  motion inventory + `transition: all` gate, a11y, hygiene), stable-id
  findings, Feel Score with motion gate (model numbers recorded in
  `docs/phases/04-audit-engine.md`), `findings.json`, transport/console
  signals (SSL via `ERROR_FAILED_SSL_HANDSHAKE` — SDK 37 dropped
  `SslError`). Visual Pass self-review 49/60 (owner ratification
  pending). Phases 0–3 also ✅ (see `docs/phases/`).
- Decisions digest: no hard deadline · free, no ads · English only ·
  Samsung Galaxy A35 · MIT · AI = report-only · all 8 Tier-1 additions +
  ZIP export · scheduled re-audit phase · manual watch mode in v1 ·
  references agent-generated · stack Option A (Konsta/Tailwind/Vite).
- Next: **phase 5 — report & share** — parts:
  5.1 self-contained `report.html` (score, six-dim bars, findings from
  `findings.json`, thumbnails, motion inventory) · 5.2 "Copy summary for
  AI" plain-text block · 5.3 share intent (+ ZIP export) · 5.4 Visual
  Pass + record.
- Open risks / owner items: confirm A35 Android version (release pass) ·
  Channel-A work is now agent-generated (no owner inputs needed) ·
  detekt 1.23.8 on Gradle 9.7.1 is the one version-risk on first CI — if
  it fails, bump or adjust in a fix commit (recorded).

## How to continue

1. Read `docs/ROADMAP.md`, `docs/DECISIONS.md`, and the latest
   `docs/phases/` record — trust the repo, not memory.
2. Implement **phase 5** (or the commanded phase), all its parts,
   evidence-first.
3. End with: CI green (incl. no-device gate) + `app-progress-apk` ·
   `docs/phases/05-report-share.md` · roadmap row ✅ · this file updated ·
   short report · **the next-chat prompt printed in chat** (thinking-model
   request first) · stop at the approval gate.
