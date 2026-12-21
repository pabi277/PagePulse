# Research — PagePulse

> Evidence-backed. Every claim links its source and its check date. Rejected
> options stay listed so nobody re-litigates them. (Rules: `rule.md` in this repo.)

## Niche verdict line

**On-device website QA from your phone:** paste a URL → walk it like a user →
Feel Score + findings + four-width screenshots → share a self-contained
report (HTML/JSON/PNG/ZIP) into an AI chat. No server, no account, offline
after install. *PageSpeed tells you how fast. PagePulse tells you how it
feels — and whether your fix worked.*

## Options compared (app-direction level)

The owner arrived with the direction (starter prompt, 2026-12-20) — no
direction search was needed. The honest alternative evaluated during the
plan chat:

| Option | Shape | Evidence | Verdict |
|---|---|---|---|
| **PagePulse (chosen)** | Native Android app: WebView fidelity, offline instrument, share-out artifacts, shippable product | Owner direction 2026-12-20; build scope in starter prompt | **CHOSEN** — gate-approved 2026-12-20 |
| "Just use the Arena sandbox" (agent audits pages in-chat via fetch/Chromium/node/python) | Zero build; session-bound, desktop Chromium, dies with the chat, no product | Discussed in plan chat 2026-12-20 | **REJECTED for the product** — wrong engine (desktop ≠ Android WebView), no offline/on-demand use, no owned artifact, nothing to ship; still valid for one-off checks *inside* a chat |

## Play Store UI comparables (after app-direction selection)

| App / India Play listing + search phrase | Checked UTC | Evidence limits / rating or review themes | Owner-used? |
|---|---|---|---|
| [PageSpeed: SEO Checker & Audit](https://play.google.com/store/apps/details?id=com.bigballi.pagespeed&hl=en_IN) — com.bigballi.pagespeed (updated 6 Dec 2026) | 2026-12-20 | Via search-index content (no direct page fetch): URL→Lighthouse audit→history→PDF; free+premium IAP, no ads, no account for audits; server-side Google engine; **no rank claims** | No — owner supplies no external references (decision 2026-12-20); behavior notes only |
| [Website SEO Checker – Toolszu](https://play.google.com/store/apps/details?id=com.websiteseochecker.android&hl=en_IN) — com.websiteseochecker.android | 2026-12-20 | Via search index: SEO audits, meta scanner, keyword density; server-side; **no rank claims** | No — same decision |
| Behavior-only (not Play): Mobile Simulator Chrome extension (updated 6 Dec 2026) + responsive web testers (wtool.dev, tooladda) | 2026-12-20 | Multi-width preview + screenshots + built-in SEO/mobile/speed audit — closest *behavior* to PagePulse; browser extensions, not Android; no motion-gate, no report artifacts | No — cited only |

Owner install/use handoff: **waived by owner decision 2026-12-20** ("I will
not provide any real reference — AI can generate in chat"). The reference
step uses agent-generated designs approved in chat instead; the approval
gate and token freeze are unchanged (`rule.md` §5). No competitor assets
ever enter this repository.

## Reuse map (knowledge/reuse-first.md — scan before building)

Scanned 2026-12-20 via GitHub API (licence + activity verified same day).

| Capability | Candidate (link, checked date) | Licence | Activity | Verdict | Why |
|---|---|---|---|---|---|
| Architecture base | AppFlow `templates/native-android` @ `87d1ba2` (Gradle 9.7.1/AGP 9.3.2/Kotlin 2.3.0/Compose BOM 2025.09.01) | MIT | pinned 2026-12-20 | **DEPEND** (copied as frozen `templates/` + app skeleton) | Proven, CI-ready, one-file upgrade ritual |
| UI base (ONE sample) | [android/compose-samples](https://github.com/android/compose-samples) — JetNews list→detail shape | Apache-2.0 | active (catalogue check 2026-10-22; re-verify at use) | **ADAPT** | One coherent base for URL field + history list + report screens |
| Study target (UX) | [wangzan101/Mika](https://github.com/wangzan101/Mika) — on-device agent UX patterns | Apache-2.0 | 11.8k★, pushed 2026-12-20 | **STUDY** | Agent transcript/step-card/status UX for the walker; behaviour only, never code (owner clean-room rule) |
| Data / offline | [Kotlin/kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) JSON index in `filesDir` | Apache-2.0 | pushed 2026-12-18 | **DEPEND** | Small record set; Room deferred until a query need is evidenced |
| Screenshot tests | [takahirom/roborazzi](https://github.com/takahirom/roborazzi) | Apache-2.0 | pushed 2026-12-20 | **DEPEND** | Robolectric-based JVM gate; pick ONE of Paparazzi/Roborazzi |
| Static analysis (CI) | [detekt/detekt](https://github.com/detekt/detekt) `1.23.8` | Apache-2.0 | latest stable v1.23.8 (2025-02-21; 2.0 alpha-only as of 2026-12-20) | **DEPEND** | Lint (AGP-native) + detekt = fast-quality §1 gate; ktlint via detekt-formatting if later needed |
| WebView 4-width capture, JS injection, walker, `report.html`/JSON/PNG/ZIP, share pipeline, scheduled re-audit | platform APIs (WebView, WorkManager) + own templates | — | — | **BUILD** | Scan found nothing licence-clean that fits offline/self-contained/no-backend requirements |
| DI (Hilt/Koin), Coil, Retrofit/OkHttp, Paparazzi (2nd screenshot lib) | — | — | — | **REJECT** | Single-module manual DI; local files only (no image loader); WebView does networking; exactly one screenshot library |
| Test utilities | [cashapp/turbine](https://github.com/cashapp/turbine), Google Truth, [mockk/mockk](https://github.com/mockk/mockk) | Apache-2.0 | active (catalogue) | **DEPEND (tests)** | When ViewModel/repository tests arrive (phase 2+) |

[Studied clean-room: wangzan101/Mika + date 2026-12-20 — agent UX
behaviour taken; no code/assets copied.]

## Hosted service review (only when the product has an observed need)

| Capability + evidence | Candidate | Official pricing/terms (checked UTC) | Free-tier limits, overage, card | Privacy/security/region | Verdict, reason, fallback |
|---|---|---|---|---|---|
| CI builds + APK artifacts | GitHub Actions on the already-connected `pabi277/PagePulse` | github.com/pricing — owner's existing GitHub account; no new sign-up | Existing plan terms; no card added by this project | Standard GitHub processing; no app-user data involved | **USE** — zero new services, ₹0; fallback: local Termux builds are explicitly NOT the build machine (owner rule) |
| [none] any backend/API/DB/hosting | — | — | — | — | **NONE NEEDED** — offline-first, no observed need (free-tier-service-discovery §1, checked 2026-12-20). Re-open only with recorded evidence of need → owner GATE |

Community index provenance (discovery leads only, not decisions):
`ripienaar/free-for-dev @ 05dd12875e34a3fe64a9811849bfe3e8f6801e3a` per
AppFlow's free-tier guide (reviewed 2026-12-20).

## Chosen direction

PagePulse — chosen by the owner in the starter prompt; plan gate approved
**2026-12-20** (repo `pabi277/PagePulse`, MIT, package
`com.pabi277.pagepulse`, author designated). North star: **Feel Score +
Fix-Diff**; mechanism: **agent-as-tester walkthrough** (scripted walker +
manual watch mode); AI stays in the owner's chat (posture A); all Tier-1
additions (share-target, clipboard, score-card PNG, 200% text pass,
HTTP/SSL record, findings.json, headings/landmarks) + **ZIP export** in
v1; Tier-2 phase: scheduled re-audit + notification.

## Rejected, and why

- **Sandbox-only auditing** — rejected2026-12-20: wrong engine (desktop
  Chromium vs Android WebView), session-bound, no offline/on-demand use,
  no owned artifact, nothing to ship (reasons above).
- **SEO crawler / keyword / backlink features** — rejected 2026-12-20:
  commoditized (dozens of free tools with quotas), destroys focus.
- **In-app AI (BYO key or on-device model)** — rejected for v1 2026-12-20
  (posture A): network/key/privacy surface vs small-APK/offline rules;
  may return only via a new recorded DECIDE-ONCE.
- **Backend, accounts, analytics** — rejected by `rule.md` invariant
  (offline-first; no evidence of need).
- **Headless Chrome/Chromium in the APK** — rejected by owner build scope
  (APK size; WebView only).
- **Room, Hilt/Koin, Coil, Retrofit/OkHttp, second screenshot lib** —
  rejected in reuse scan above (reasons recorded).

## Kill test (pre-written, before results — never rewrite after seeing numbers)

Measured on the owner's Samsung Galaxy A35 after v1 is sideloaded:

1. **Retention:** within 14 days — ≥5 audits run **and** ≥1 report shared
   into an AI chat. If audits <5 → **shelve; next app** (RULES law 4).
2. **Budgets:** cold start ≤2 s and report generation ≤5 s. Missing after
   two fix passes → record honestly, then cut scope once or ship as-is —
   no third polish pass.
3. **Fix-Diff loop:** at least 1 audit→fix→re-audit→diff cycle in those 14
   days. Zero loops → the north star failed; rethink before investing more.

## Sources checked

- pabi277/AppFlow @ `87d1ba2` — full knowledge base — read 2026-12-20
- play.google.com listings (PageSpeed, Toolszu) via search-index content — 2026-12-20 (evidence limits noted above)
- Chrome Web Store / responsive-tester pages (Mobile Simulator et al.) via search — 2026-12-20
- GitHub API: Mika, compose-samples, nowinandroid, roborazzi, paparazzi,
  kotlinx.serialization, detekt releases, turbine/mockk presence — 2026-12-20
- github.com/pricing (Actions terms for existing account) — referenced 2026-12-20
