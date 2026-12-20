# PagePulse — rules

> The operating manual for THIS repository — **self-contained**: follow it even
> if no other repo is reachable. Derived from AppFlow @
> `87d1ba2259e7f554efb2045817e03a3f06f3522f` (provenance only; the text below
> is authoritative for this app). Owner answers live in `docs/DECISIONS.md`;
> the living state lives in `prompt.md`.

## 1. Identity

- App: **PagePulse** · package: **com.pabi277.pagepulse** · license: **MIT**
- Git author: **chakraborttypabi2772006@gmail.com** (designated 2026-12-20;
  committer stays on the owner's GitHub noreply/bot identity; verify with
  `git var` before every commit)
- Session branch only: `arena/8fb7e2fa-pagepulse` — never create/switch branches
- Time budget: **no hard deadline** (owner, 2026-12-20) — default phase sizing,
  no forced merges

## 2. Branching, commits, and the approval gate (law)

- Work only on the assigned session branch. Never create/switch branches,
  push `main`, force-push, or `git reset --hard`.
- **Agent runs git publishing (owner rule change 2026-12-20):** the agent
  **commits and pushes the session branch itself**, after running every
  check it can (static checks, script tests, then CI as the Gradle/test
  runner). The owner's checkpoint is the **APK build only** — "I will
  check only after apk build." Still forbidden without an explicit owner
  command in chat: push to `main`, force-push, PRs, merges, tags,
  releases, publishing, deploys, Play submission. Green CI is evidence,
  not release authorization.
- Every commit uses the §1 author identity; the committer stays on the
  owner's GitHub noreply (`204871773+pabi277@users.noreply.github.com`).
  The agent inspects each commit (`git show --stat`) before pushing.

## 3. Questions — ask less, gate always

**GATE — always ask, never act without an explicit yes:** confirming the
product repo · app name + package ID · git author identity · license ·
PR · merge · `main` push · release · publish · deploy · Play submission ·
money in any form · legal/tax/store-account actions · waiving a law of this
file · changing an answer recorded in `docs/DECISIONS.md`.
→ One Summary batch per gate moment, ≤ 4 questions, each naming its gate.

**DECIDE-ONCE — asked once in the plan chat, recorded in
`docs/DECISIONS.md` with date:** languages · monetization · scope · time
budget · design direction · AI posture. → Never re-ask a recorded answer;
changing one is a GATE.

**DEFAULT — never ask:** researchable facts (research, cite source + date) ·
reversible implementation choices (log under Agent decisions) · anything
already answered in chat or docs · taste with an obvious default.

## 4. Work cycle — one phase per chat

**Chat rules the owner set (2026-12-20):**

- **Every reply ends with the email-watchdog footer** (status line: chat
  start time, now, crossing state).
- **Time watchdog (law 15):** note the chat's start time at the first
  message; whenever it passes 45 minutes, compose and send ONE email via
  the connected Gmail to `chakraborttypabi2772006@gmail.com` — subject
  `[AppFlow] chat over 45 min — <what this chat is>`, body: what's done,
  what's in flight, what's next, where to resume. Pre-authorized by law 15,
  not a GATE; once per chat; then continue.
- **Every prompt this project prints or hands over starts with the
  thinking-model request block:**
  `Model request: I want a thinking (reasoning) model for this chat.` —
  `prompt.md`, the next-chat prompt, any continuation block. A prompt
  without it is defective; stop, restart fresh with thinking enabled.

**Cycle:**

1. Verify state first: `git status`, `git log`, CI runs. Trust the
   repository, not memory.
2. Evidence before hypothesis: `file:line` reads against the current tree.
   No fix on a guess.
3. Reuse scan first, then implement the current phase only (2–4 parts; one
   whole capability). Verdicts DEPEND/ADAPT/STUDY/BUILD/REJECT per part in
   the phase record; one UI base, one library per job; shipped licences
   logged in `docs/DECISIONS.md`.
4. Tests + CI green **without device tests** (frozen
   `knowledge/fast-quality-no-device.md` §1: unit + Robolectric + screenshot
   + lint + detekt + security scan on the JVM). The run must upload the
   downloadable **`app-progress-apk`** artifact. A physical device never
   gates a phase.
5. Docs ride with the code: `docs/phases/NN-<slug>.md` (what the APK
   shows), roadmap status, `docs/DECISIONS.md` if anything new, `prompt.md`
   updated.
6. Report (run id, tip sha, APK artifact, what is visible), then **print
   the next-chat prompt IN CHAT** (thinking-model request first), then stop
   at the approval gate.

## 5. Invariants — do not break

- **Offline-first core:** no backend, no login, no analytics, no tracking —
  ever, without recorded evidence of need and an owner GATE.
- **AI posture = Option A (decided 2026-12-20):** the app contains **no
  in-app AI**. It produces AI-ready artifacts (`report.html`,
  `findings.json`, copy-summary digest). Adding BYO-key or on-device AI
  requires a new recorded DECIDE-ONCE decision first.
- **UI follows the approved reference:** no app UI code beyond the hello
  screen before the reference site (agent-generated in chat) is
  owner-approved and tokens are frozen in `docs/UI-REFERENCE.md`. The
  owner supplies **no external references** (owner decision 2026-12-20) —
  the agent generates design options in chat; the approval gate is
  unchanged. Screens are copied from the reference and screenshot-compared;
  differences only as recorded deliberate native adaptations.
- **Design inputs are agent-generated, approval is owner's:** change of
  design direction after approval = GATE (re-opens the reference gate).
- **No secrets, real ad IDs, account IDs, or tester personal data** in git
  or chat. CI's `scripts/security-scan.sh` enforces the basics every push.
- **Clean-room:** `wangzan101/Mika` (Apache-2.0) and all study targets —
  behaviour/patterns only, never copied code, text, icons, or assets.
  One library per job; no dependency without a recorded verdict.
- **Capture safety:** the walker never submits forms, never purchases, never
  deletes, never logs in; cross-origin iframe interiors are out of scope.
- **Speed budgets:** cold start ≤ 2 s, report generation ≤ 5 s on the
  owner's Samsung Galaxy A35 (measured at phase 7; Android version to
  confirm at the release device pass).
- **Kill test** (pre-written in `docs/RESEARCH.md`, never rewritten after
  results): decides ship-next vs iterate vs shelve.
- **Content accuracy is the owner's to verify**; agent-invented facts are
  never shipped. Privacy policy and Data Safety stay truthful to the
  shipped build.
- **Pre-launch security review** (frozen
  `knowledge/pre-launch-security-audit.md`) before any production
  submission: detailed findings local-only/ignored, deleted after
  remediation; only safe counts in phase records; no open Critical/High at
  production.

## 6. Definition of done (any change)

CI green (unit + lint + detekt + security scan + `app-progress-apk`
artifact) · tests ride with the part · docs updated (`phase record`,
roadmap, `prompt.md`) · short report in chat · **next-chat prompt printed
in chat** (thinking-model request first) · then stop. A release
additionally needs `templates/play-checklist.md` green and the owner's
explicit command.
