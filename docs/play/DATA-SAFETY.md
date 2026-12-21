# Play Data Safety — draft answers (owner reviews before submission)

Section-by-section answers for the Play Console Data safety form, derived
directly from `docs/PRIVACY.md`. **No data is collected or shared**, so
the form should say so consistently.

## Data collection

| Question | Answer |
| --- | --- |
| Does your app collect or share any user data? | **No** |
| Is all user data collected encrypted in transit? | N/A (nothing collected) |
| Can users request deletion of their data? | N/A — no data is collected; on-device history is deletable in-app (swipe-to-delete) |

## Data types checklist (all = NOT collected)

- Personal info (name/email/address/phone) — **no**
- Photos/videos/audio (user's own files) — **no** (app-generated screenshots stay on device unless shared)
- Files and docs — **no**
- Messages — **no**
- Photos/videos/audio (other people's) — **no**
- Web browsing history — **no** (the app audits URLs *you type/share*, stored locally as audit history, never transmitted)
- App activity — **no**
- App info and performance (crash/ANR/logs) — **no**
- Device IDs — **no**

## Permissions to declare

- `INTERNET` — core function: load the page you asked to audit.
- `POST_NOTIFICATIONS` (optional) — scheduled re-audit results; requested
  with in-app justification.

## Account deletion

No accounts exist → no in-app deletion flow required; state "N/A — no
account system" if the form demands a link.
