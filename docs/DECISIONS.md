# Decisions — PagePulse

> The anti-re-ask register (`rule.md` §3). Every question is answered here ONCE.
> Later chats read this file before asking anything. Re-asking a recorded
> answer is a defect. Changing an owner answer is a GATE.

## Owner decisions

- 2026-12-20 — Time budget? — **No hard deadline** (default phase sizing)
- 2026-12-20 — Monetization model? — **Free, no ads** (no ads phase; revisit only by new recorded decision)
- 2026-12-20 — UI/report language? — **English only** (strings structured for later locales)
- 2026-12-20 — Dev device? — **Samsung Galaxy A35** (Android version to confirm at the release device pass)
- 2026-12-20 — License? — **MIT**
- 2026-12-20 — Git author identity? — **chakraborttypabi2772006@gmail.com** (committer on owner's GitHub noreply/bot)
- 2026-12-20 — Working name + package ID? — **PagePulse / com.pabi277.pagepulse** (permanent once published)
- 2026-12-20 — Plan gate? — **Approved** (10-row roadmap: 0, 0-D, 1–8)
- 2026-12-20 — External design references? — **Owner supplies none; agent generates design options in chat** (approval gate + token freeze unchanged; comparator install handoff waived)
- 2026-12-20 — Chat rule? — **Email-watchdog footer at the end of every reply** (law 15 email itself stays once-per-chat at the 45-min crossing)
- 2026-12-20 — Chat rule? — **Every printed prompt starts with the thinking-model request block** (enforced in `rule.md` §4)
- 2026-12-20 — Tier-1 additions? — **All 8 in v1 PLUS owner addition: ZIP export** (screenshots + report + JSON in one structured bundle)
- 2026-12-20 — Tier-2 growth engine? — **Scheduled re-audit + notification** (others → backlog)
- 2026-12-20 — In-app AI? — **Option A: AI-ready report only, no in-app AI** (B/on-device only via a new recorded DECIDE-ONCE)
- 2026-12-20 — Manual exploration mode (watch-while-you-browse)? — **Yes, in v1**
- 2026-12-20 — Direction? — **Feel Score + Fix-Diff north star; agent-as-tester walkthrough as mechanism; Mika UX patterns as STUDY reference** (owner: "i will build it")
- 2026-12-21 — Phase 0-D UI reference approval? — **Approved reconciled to shipped v0.1.0; tokens frozen in `docs/UI-REFERENCE.md`** (any later design change = GATE)
- 2026-12-21 — Report / Fix-Diff / About surface? — **Keep external HTML (`report.html` + `score-card.png` + `report.zip`) for v1**; in-app screens deferred to backlog
- 2026-12-21 — Icons & launcher token parity? — **Freeze Material Icons Core** in-app (no Lucide Compose dep) and **leave `#0B6BCB` launcher icon placeholder unchanged for now**
- 2026-12-21 — Reference bugs & app polish? — **Update `design/reference/` now** (typos, dark icons, missing shipped states) and **queue app-side 200% font history-row reflow + semantic `ScoreChip` colors** for follow-up UI polish
- 2026-12-21 — Full inspector upgrade (supersedes 0-D deferral of Report/Fix-Diff/About/launcher)? — **Approved all together** (`"Okay write all the features that i and you suggest together"`): persistent WebView, full-screen bottom-up sheet, deterministic offline `>_` Terminal (AI Posture A — no `eval`, no LLM key), Console tab, 3D/CSS/FPS inspector, Desktop viewport mode (`360/390/430/480/768/1280/1440/1920`, Landscape, Desktop UA), in-app Report/Fix-Diff viewer + base64 `report.html`, Settings screen, 200% font reflow, semantic `ScoreChip` colors, `#00A99D` launcher mark. `website/` remains parked.
- 2026-12-21 — Cleartext `http://` dev server toggle? — **Deferred**; `scripts/security-scan.sh:40` blocks `usesCleartextTraffic="true"` in `app/src/main/AndroidManifest.xml`, so Settings documents Android's cleartext restriction honestly instead of weakening transport security.

## Law waivers (owner-approved exceptions to this repo's `rule.md`)

- 2026-12-20 — *(superseded same day, see Owner decisions below)* `rule.md` §2 originally: owner executes every commit/push command.
- 2026-12-20 (evening) — **RULE CHANGE (owner instruction in chat, gate answered by owner):** the agent **runs commits and pushes to the session branch itself** and must verify everything via tests/code checks/Gradle/CI; the owner's checkpoint is the **APK build only** ("I will check only after apk build"). Still forbidden without explicit owner command: push to `main`, force-push, PRs, merges, tags, releases, deploys, Play submission. Author identity remains the designated address; committer stays on the owner's GitHub noreply.

## Agent decisions (reversible — object if wrong)

- 2026-12-20 — Reference-site stack = **Option A: Vite + Tailwind + Konsta UI (Material theme) + Lucide** — default per frozen `web-ui-references.md` §7 — reversible on objection (re-approval needed after phase 0-D)
- 2026-12-20 — Screenshot test library = **Roborazzi** (exactly one of Paparazzi/Roborazzi) — Apache-2.0, active 2026-12-20
- 2026-12-20 — Storage = **JSON audit index in `filesDir` via kotlinx.serialization**; Room deferred until a query need is evidenced
- 2026-12-20 — **No DI framework** (single-module, manual wiring)
- 2026-12-20 — Report artifacts fully self-contained (base64 thumbnails, no external assets); Fix-Diff compares against the most recent prior audit of the same normalized URL
- 2026-12-20 — detekt pinned **1.23.8** (latest stable, checked 2026-12-20; 2.0 alpha-only) — first CI run is the compatibility proof on Gradle 9.7.1; if it fails, bump/adjust in a dedicated fix (recorded)
- 2026-12-20 — Walker safety: never submit forms, purchase, delete, or log in; cross-origin iframe interiors out of scope
- 2026-12-20 — Bootstrap CI adds `lintDebug` + `detekt` + `scripts/security-scan.sh` to the AppFlow CI template (fast-quality §1 gate)

## Third-party licences (everything shipped, per reuse-first §3)

- 2026-12-20 — AppFlow native-android starter + knowledge snapshot @ `87d1ba2` — MIT — ADAPT/DEPEND (provenance line kept in README/rule.md)
- 2026-12-20 — Gradle wrapper, AGP, Kotlin, Compose BOM pins (from android/nowinandroid, Apache-2.0) — versions in `gradle/libs.versions.toml`
- 2026-12-20 — detekt 1.23.8 (Apache-2.0) — DEPEND, CI only (not in APK)
- 2026-12-20 — *(APK dependencies: kotlinx.serialization, Roborazzi, Turbine/Truth/MockK to be added+logged as their phases ship)*

## Open (decide-once items not yet asked)

- Galaxy A35 Android version (ask at release device pass — fact, not decide-once)
- Official Play title → AppFlow `APP_LIST.md` only when confirmed
- Support contact email for README/store listing
- BYO-key / on-device AI — closed for v1 (posture A); reopening needs a new DECIDE-ONCE
- Design direction **frozen 2026-12-21** (`docs/UI-REFERENCE.md`) — any later change = GATE
