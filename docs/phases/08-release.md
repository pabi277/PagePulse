# Phase 8 — release prep (stops before submit)

- Status: 🚧 **agent work complete; owner items pending** (device pass,
  signing secrets, submit click) · Date: 2026-12-21
- **APK:** `app-progress-apk` on run **50748673037** — 13,127,271 B,
  v0.1.0 (versionCode 1), targetSdk 37; signed release artifact appears
  once the owner configures the four `ANDROID_KEYSTORE_*` secrets (the
  branch run proved the path: notice + skip everywhere — a standing red
  over absent secrets would mask real failures; the signed artifact
  activates the moment the owner sets the four secrets)

## Completed (agent)

- 8.1 — **Pre-launch security review (safe summary)** →
  `docs/SECURITY-REVIEW.md`: no open Critical/High; two hardening fixes
  landed (`allowBackup=false` + scan guard; exported-provider scan
  guard); verified surfaces (share-target validation, WebView settings,
  walker safety, FileProvider scoping, no Log leakage, pinned deps);
  known limitations documented (http cleartext = platform default kept;
  worker only loads the scheduled URL) — ✅
- 8.2 — **Own-APK inspection + size budget**: CI `Inspect progress APK`
  step emits size/badging as check-run notices and **fails over 16 MiB**;
  evidence recorded in the security review — ✅
- 8.3 — **Privacy policy** `docs/PRIVACY.md` (local-only, no backend, no
  analytics, backup disabled) + **Data Safety answers**
  `docs/play/DATA-SAFETY.md` (all "not collected", consistent) — ✅
  (owner reviews before submission)
- 8.4 — **Play checklist** `docs/play/CHECKLIST.md` — repo-side items all
  ✅; owner-side items listed (listing copy, feature graphic, policy URL,
  secrets, device pass, submit) — ✅
- 8.5 — **Signed release artifact path**: release job now also runs on
  this branch (artifact only — **nothing is published**); graceful
  skip off-main when secrets absent, strict fail on main — ✅ path ready
- 8.6 — **Device pass (~15 min, A35)** — checklist written in
  `docs/HOWTO.md` §Device pass; ⏳ **owner runs it** (physical device —
  impossible from the sandbox)
- 8.7 — **One-page how-to** (starter-prompt exit deliverable) →
  `docs/HOWTO.md` — ✅

## Decisions

- **http:// targets**: platform cleartext default kept (an audit tool
  should not weaken transport integrity); http URLs surface as load
  errors. Owner may flip this as a GATE if legacy-http auditing matters.
- Signed-artifact gating: secrets-missing = **notice + skip on every
  branch** (no standing red run; no unsigned artifact is ever labeled
  "signed") — revised after merge planning: main would otherwise be
  permanently red until the owner configures the keystore.
- Size budget 16 MiB for the progress APK, enforced in CI (actual
  12.5 MiB).

## Owner items (close the phase)

1. Device pass per `docs/HOWTO.md` checklist (incl. cold-start ≤2 s via
   `am start -W`)
2. Set the four `ANDROID_KEYSTORE_*` secrets → signed AAB/APK on main
3. Review `docs/PRIVACY.md` + Data Safety answers; host the policy URL
4. Feature graphic + store copy (checklist)
5. **Submit is the owner's click — never the agent's**
