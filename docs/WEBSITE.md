# Website spec — PagePulse

> Page-by-page spec for the dedicated website (frozen AppFlow requirement:
> one repo carries every part of the product). Built in phase 1 under
> `website/`. Deploy (e.g. GitHub Pages) is an owner action, never the agent's.

## Principles

- No claims not present in the shipped build (README rule applies here too)
- No fake screenshots, invented ratings, or unverified numbers
- AI-facing pages answer questions directly, structured for answer engines
- ₹0 hosting; static files only; no analytics scripts, no cookies

## Pages

### `/` — human landing page (rich face)

- **Purpose:** what PagePulse is, in one screen; drive APK download / repo visit
- **Content:** headline ("Know how your site *feels* — from your phone"), the
  30-second flow (paste → walk → Feel Score → share to AI), the five check
  groups as cards, artifact formats (HTML/JSON/PNG/ZIP + Fix-Diff), privacy
  line ("no server, no account, audits stay on your phone"), honest status
  badge (version/stage — never "published" before it is)
- **Key elements:** phone-shaped mock of the report (only from real build
  screenshots once phase 5 exists), MIT licence note, link to `answers.html`
- **SEO/AI notes:** semantic HTML, one h1, meta description, OG tags, fast
  (no heavy JS; animation optional and reduced-motion aware)

### `/answers.html` — AI-facing Q&A (simple face)

- **Purpose:** answer every question anyone asks an AI about PagePulse
- **Content:** plain Q&A blocks — What is it? Who is it for? Platforms?
  Does it need an account/server? What exactly does it check? What is the
  Feel Score? What is Fix-Diff? What does it NOT do (no login, no crawling,
  no in-app AI, no analytics)? Offline behaviour? Privacy? Licence? Current
  status/version? How do I install? Known limits (cross-origin iframes,
  canvas)? Where is the source?
- **SEO/AI notes:** static, crawlable text, no render-blocking assets;
  every answer self-contained (no "see above")

### `/llms.txt` — AI index

- **Purpose:** standard pointer file for answer engines
- **Content:** PagePulse one-liner + links to `answers.html`, README,
  `docs/ROADMAP.md` (status), `LICENSE`; dated last-updated line

### `/privacy.html` — privacy (stub until release)

- **Purpose:** truthful privacy page matching the shipped build
- **Content:** no accounts, no analytics, no data collection; network use =
  loading the audited page only; audit data stored app-private; share/export
  happens only when the user invokes it. Filled/verified at release phase
  with the Play Data Safety answers

## Out of scope for the site

Blog, docs site beyond the above, comments, counters, fonts/CDN dependencies
that break offline-ish loading, any backend.
