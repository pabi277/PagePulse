# Play submission checklist (owner executes — PagePulse stops BEFORE submit)

Status legend: ✅ done in repo/CI · ⏳ owner action · N/A not applicable.

## Store listing

- ✅ App name: **PagePulse** · Package: `com.pabi277.pagepulse` (GATE-frozen)
- ⏳ Short description (≤80 chars) — draft: "Audit any page's feel: layout, motion, a11y — then prove your fix worked."
- ⏳ Full description (≤4000 chars) — can be generated from `prompt.md` positioning line + phase records
- ⏳ Screenshots: use `docs/visual-pass/latest/` frames (phone set: home, audit run, walk, score, report, dialog — 6+ of the 17)
- ⏳ Feature graphic (50:180 — not yet made; owner or follow-up chat)
- ⏳ App icon: ships in APK (mipmap) — confirm Play upload accepts it at required densities

## Technical

- ✅ CI green: unit + lint + detekt + security scan + `app-progress-apk` (16 MiB budget asserted)
- ✅ Release build config (bundleRelease/assembleRelease job, signing via 4 secrets — strict on main)
- ⏳ **Signing secrets**: owner sets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` in repo secrets → signed AAB/APK artifact appears on next main build
- ✅ targetSdk current (37), minSdk 24
- ✅ No ads/billing → no Ads declaration
- ✅ No background location, no SMS, no contacts — permission list is INTERNET + POST_NOTIFICATIONS only

## Policy & privacy

- ✅ Privacy policy drafted: `docs/PRIVACY.md` (owner review)
- ✅ Data Safety form answers drafted: `docs/play/DATA-SAFETY.md`
- ⏳ Host the privacy policy at a public URL (owner — e.g. the project website once deployed; Play requires a link)
- ✅ Data collection = none (consistent across policy, form, app)

## Pre-launch review

- ✅ Security review safe summary: `docs/SECURITY-REVIEW.md` (no open Critical/High)
- ✅ Own-APK inspection: size + badging emitted by CI (`::notice` annotations each run)
- ⏳ **Device pass (~15 min)**: walk `docs/HOWTO.md` §Device pass on the Galaxy A35 — airplane-mode core flow, cold start `adb am start -W`, share target, scheduled re-audit
- ⏳ Closed testing track (or production) → **owner clicks submit — never the agent**
