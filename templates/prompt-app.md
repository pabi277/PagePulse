<!-- SPDX-License-Identifier: MIT -->

# [APP] — continuation prompt

Model request: I want a thinking (reasoning) model for this chat.
NOTICE (model): If this chat shows no thinking/reasoning model option, the
request above was placed in the prompt instead. Prompt requests are
best-effort, not guaranteed. If output seems shallow, stop, start a fresh
chat with the thinking option enabled, and re-paste — never continue a
weak chat and treat its output as final.

> **Self-contained handoff. Paste this file as the first message of the next
> chat, then give one command** (e.g. `start phase 2` or a bug report).
> This repo is self-contained: `rule.md` holds the full rules, `docs/` the
> plan and decisions, THIS FILE the living state. AppFlow is provenance only —
> nothing here depends on it. Update this file at the end of every phase, in
> the same commit as the phase record.

## Identity (fixed)

- App: [working name] · package: [id] · license: MIT/GPL-3.0
- Official Play title: Not set (recorded in the portfolio register only when
  confirmed)
- Provenance: bootstrapped from AppFlow @ [full 40-char SHA] (reference only —
  this repo is self-contained)
- Git author: [designated address] · session branch: [arena/…] · never push
  `main`

## Rules digest (full rules: `./rule.md` in THIS repo — self-contained)

- Work one **phase** per chat (a phase = 2–4 parts, one whole capability).
  No work outside the current phase's "Done means".
- Never create/switch branches, push `main`, force-push, or `reset --hard`.
- No PR, merge, release, publish, deploy, or Play submission without my
  explicit command in chat. Green CI is not authorization.
- **Time watchdog (law 15):** note this chat's start time; if it passes
  45 minutes, compose and send ONE email via the connected Gmail to
  chakraborttypabi2772006@gmail.com — status + resume point.
  Pre-authorized by law 15 — not a GATE; once per chat.
- **Ask less, gate always** (`rule.md` §3): GATE items are asked once, in one
  Summary batch. DECIDE-ONCE answers live in `docs/DECISIONS.md` and are
  **never re-asked**. Everything else is researched or decided-and-logged.
- Evidence before hypothesis (`file:line`). CI green required, with the
  downloadable `app-progress-apk` artifact uploaded. Docs ride with the code
  commit: phase record, roadmap status, `prompt.md`.
- **Reuse first** (frozen `knowledge/reuse-first.md` + catalogue): research
  open source before building any part; record DEPEND/ADAPT/STUDY/BUILD/
  REJECT per part in the phase record; one UI base, one library per job,
  shipped licences logged in `docs/DECISIONS.md`.
- **UI from the approved reference** (frozen
  `knowledge/ui-reference-site.md`, `docs/UI-REFERENCE.md`): shortlist 2–3
  Play comparables after the idea is chosen; the owner uses a comparator and
  provides temporary private screenshots/notes; never commit competitor
  images; preserve only clean-room notes and keep ignored local copies until all
  app UI phases finish; then remove them. The clean-room spec remains in GitHub. No UI coding before owner approval + frozen tokens; compare
  app screenshots against the app's own reference site, not competitor assets.
- **Security before production** (frozen
  `knowledge/pre-launch-security-audit.md`): applicable review, read-only
  first, owner-approved fixes only, evidence and re-tests; no open Critical/
  High findings. Detailed reports are ignored/local-only and deleted after
  remediation; keep only a safe summary. Never expose secrets or test systems
  the owner does not own.

## State (update at every phase end)

- Phase [N] ✅ [one line] · CI run [id] · APK `app-progress-apk` shows [what]
- Decisions digest: [languages · monetization · time budget · license — or
  "see docs/DECISIONS.md"]
- Next: **phase [N+1] — [title]** — parts: [N+1].1 … [N+1].3
- Open risks / owner items: [ ]

## How to continue

1. Read `docs/ROADMAP.md`, `docs/DECISIONS.md`, and the latest
   `docs/phases/` record — trust the repo, not memory.
2. Implement **phase [N+1]**, all its parts, evidence-first.
3. End with: CI green (incl. the no-device quality gate, frozen
   `knowledge/fast-quality-no-device.md` §1) + the run's downloadable
   `app-progress-apk` artifact ·
   `docs/phases/[NN]-<slug>.md` (say what the APK shows) · roadmap row ✅ ·
   this file updated · short report (run id, tip sha, APK, what is now
   visible) · **the next-chat prompt printed in chat** (from
   `templates/next-chat-prompt.md`, fully filled) · stop at the merge gate.
