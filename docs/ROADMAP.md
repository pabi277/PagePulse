# Roadmap — PagePulse

Bootstrapped from AppFlow @ `87d1ba2259e7f554efb2045817e03a3f06f3522f` on 2026-12-20

> One phase = one chat (`rule.md` §4). A phase is a decent chunk: one whole
> capability, 2–4 parts listed in its `docs/phases/NN-<slug>.md` record.
> Time budget: **no hard default** (owner, 2026-12-20) — default sizing, no
> forced merges. Status: 📋 planned · 🚧 in progress · ✅ done ·
> ✅* **agent work done, pending review-chat** (the review fixes or adds
> whatever is left) · ❌ cancelled (keep the row).
> Every phase row (0–7) is currently ✅* or 🚧 (phase 8) pending that
> review; **0-D is ✅ (owner approved & tokens frozen 2026-12-21)**.
> "Done means" always includes a green CI run whose
> **`app-progress-apk` artifact installs and shows the phase's increment**.
> North star: **Feel Score + Fix-Diff**. Mechanism: agent-as-tester
> walkthrough. AI stays in the owner's chat (posture A).

| # | Phase (2–4 parts) | Done means | Status |
|---|---|---|---|
| 0 | **Bootstrap + hello** — frozen AppFlow snapshot (`knowledge/`+`templates/`) · docs set + LICENSE (MIT) + README · renamed starter (`com.pabi277.pagepulse`) · CI: unit + lint + detekt + security scan + `app-progress-apk` | CI green; APK opens on the hello screen | ✅* |
| 0-D | **UI reference (agent-generated)** — agent designs options in chat (owner supplies no external references — decision 2026-12-20) · owner approves/corrects in chat · tokens + mapping frozen in `docs/UI-REFERENCE.md`, site at `design/reference/` | Approval recorded with date (2026-12-21); tokens frozen (reconciled to v0.1.0); reference site previewable (15 states) | ✅ |
| 1 | **Dedicated website (two faces)** — build per `docs/WEBSITE.md`: human landing + `answers.html` + `llms.txt` in `website/` | Site complete per spec; CI green with APK artifact (deploy is owner's call) | ✅* |
| 2 | **Home + entry** — URL field + Audit button + local history list · clipboard detection · Share → PagePulse target · four states (content/loading/empty/error) + dark + large-font · tap-to-reopen | APK audits from share sheet and clipboard in one tap; screenshot tests pass | ✅* |
| 3 | **Exploration engine** — scripted walker + manual watch mode · records safe clicks, animations (+frame drops), text/image overflow, scroll problems · HTTP status/redirects/SSL for main doc · 200% large-text pass | APK walks a live page and records every safe interaction with evidence | ✅* |
| 4 | **Audit engine + Feel Score** — 5 check groups (layout, motion inventory/v1.8 gate, contract violations, a11y incl. headings/landmarks/focus, hygiene) · feel metrics aggregated into the six-dimension score | APK scores a page 0–100 across six dimensions; unit tests cover scoring/parsing | ✅* |
| 5 | **Report suite** — `report.html` (score card, findings by severity, 4 thumbnails) · `findings.json` · score-card PNG · **ZIP export** (screenshots + report + JSON, structured) · **Fix-Diff** vs previous audit of the same URL · copy-summary · share intent · reopen | APK produces all four artifact formats; diff shows ±; report ≤5 s | ✅* |
| 6 | **Scheduled re-audit + notification** — WorkManager re-run · "Feel score improved 62 → 78" notification · history trend | APK re-audits on schedule and notifies with the delta; permission justified in UI | ✅* |
| 7 | **Polish, motion & budgets** — motion personality applied · a11y/TalkBack pass · dark/large-font complete · cold start ≤2 s / report ≤5 s measured | Visual Pass ≥7 each, ≥48/60; budgets measured (A35 expectations) | ✅* |
| 8 | **Release prep** — pre-launch security review (safe summary only) · own-APK inspection + size budget · privacy policy + Data Safety · Play checklist · signed release artifact · one ~15-min device pass (airplane-mode core flow; no ads/billing applicable) | No open Critical/High; checklist green; stopped **before** submit — owner's command | 🚧 |
| 9 | **Full-screen Inspector, `>_` Terminal, 3D/CSS, Desktop Mode, Report & Settings** — single persistent WebView (fixes manual watch white screen) · draggable bottom-up sheet (Steps/Checks/Console/Terminal `>_`) · allowlisted offline command DSL + batch paste · 3D/WebGL/CSS/FPS probe · 360/480/desktop widths + Landscape + Desktop UA · in-app Report/Fix-Diff + base64 HTML shots · Settings + History reflow + semantic ScoreChip + `#00A99D` icon | CI green (`lintDebug detekt testDebugUnitTest assembleDebug` + `≤16 MiB` APK); unit tests for DSL, 3D/CSS parser, Settings, inline report | ✅ |
| 10 | **PixelCopy Screenshots, Powerhouse Terminal, Multi-Page Crawler & Deep Auto-Audit** — API 26+ `PixelCopy` viewport / full-page stitched / element / annotated / multi-width capture + `shots` gallery (MediaStore Save + Share PNG) · `&&`/`;` chaining, waits, `perf`, `net`, `contrast`, `headings`, `images`, `forms`, `css`, `text`, `assert`, `macro`, autocomplete & typo hints · `robots.txt` + `sitemap.xml` + rendered-DOM same-origin crawler + template sampling + `Single/Smart 8/Deep 20/Custom` + Site Score cap + cross-page findings · readiness wait, subresource 4xx/5xx, CWV/SEO/WCAG contrast/sticky header | CI green (`lintDebug detekt testDebugUnitTest assembleDebug` + `≤16 MiB` APK); unit tests for DSL, assertions, crawler, deep audit, multi-page report | 🚧 |

## Held / cancelled (keep visible)

- *(none yet — cancelled rows stay, never deleted)*

## Backlog (recorded, not planned)

Sitemap multi-page audit · compare-two-URLs · PDF export · home-screen
widget · BYO-key AI insights (needs new DECIDE-ONCE) · on-device model ·
Play official title → AppFlow `APP_LIST.md` when confirmed · optional
cleartext `http://` debug-only networkSecurityConfig (separate review).
