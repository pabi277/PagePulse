# Website spec — PagePulse

> Page-by-page spec for the dedicated website (frozen AppFlow requirement:
> one repo carries every part of the product). Built in `website/`. Deploy
> (e.g. GitHub Pages) is an owner action, never the agent's.

## Base URL

- Current base: `https://pabi277.github.io/PagePulse/` (placeholder — valid as
  long as the site is served from GitHub Pages).
- When a custom domain is chosen: replace the base in `sitemap.xml`,
  `robots.txt` (Sitemap line), and the `canonical` / `og:url` / `twitter` /
  JSON-LD URLs across `index.html`, `answers.html`, `privacy.html`,
  `how-it-works.html` — a single find-replace pass over `website/`.
- Update `docs/WEBSITE.md` in the same change.

## Principles

- No claims not present in the shipped build (README rule applies here too)
- No fake screenshots, invented ratings, or unverified numbers
- AI-facing pages answer questions directly, structured for answer engines
- ₹0 hosting; static files only; no analytics scripts, no cookies
- Images: real build screenshots live in `docs/visual-pass/latest/` and are
  copied into `website/img/` when used; generated illustrations (text-free) are
  allowed for decorative/hero art only

## Pages

### `/` — human landing page (rich face)

- **Purpose:** what PagePulse is, in one screen; drive APK download / repo visit
- **Content:** headline ("Know how your site *feels* — from your phone"), the
  30-second flow (paste → walk → Feel Score → share to AI), the five check
  groups as cards, artifact formats (HTML/JSON/PNG/ZIP + Fix-Diff), privacy
  line ("no server, no account, audits stay on your phone"), honest status
  badge (version/stage — never "published" before it is)
- **Key elements:** link to the rolling preview APK
  (`releases/tag/latest-debug`) and to `how-it-works.html`, MIT licence note,
  link to `answers.html`
- **SEO/AI notes:** semantic HTML, one h1, meta description, canonical, full
  OG/Twitter tags, JSON-LD (`WebSite` + `SoftwareApplication`), fast (no heavy
  JS; animation optional and reduced-motion aware)

### `/how-it-works.html` — step-by-step guide (creative face)

- **Purpose:** show the whole flow as a colourful picture story; the page
  someone lands on from search asking "how does X work?"
- **Content:** six numbered steps — install the preview APK → paste the URL →
  let it walk the page → read the Feel Score → open/share the report → fix,
  re-audit and compare (Fix-Diff). Each screen step embeds a real screenshot
  from the build; a generated text-free illustration serves as the hero.
  Closing sections: what each run checks (chips), four tips, privacy line
- **SEO/AI notes:** one h1, canonical, OG/Twitter, JSON-LD `HowTo`; images
  carry descriptive alt text and explicit width/height; lazy-load below fold

### `/answers.html` — AI-facing Q&A (simple face)

- **Purpose:** answer every question anyone asks an AI about PagePulse
- **Content:** plain Q&A blocks — What is it? Who is it for? Platforms?
  Does it need an account/server? What exactly does it check? What is the
  Feel Score? What is Fix-Diff? What does it NOT do (no login, no crawling,
  no in-app AI, no analytics)? Offline behaviour? Privacy? Licence? Current
  status/version? How do I install (→ `latest-debug` preview APK)? Known
  limits (cross-origin iframes, canvas)? Where is the source?
- **SEO/AI notes:** static, crawlable text, no render-blocking assets;
  every answer self-contained (no "see above"); FAQPage JSON-LD mirrors the
  visible Q&As; question headings are h2 (page h1 = "Questions & answers")

### `/llms.txt` — AI index

- **Purpose:** standard pointer file for answer engines
- **Content:** PagePulse one-liner + links to `how-it-works.html`,
  `answers.html`, README, `docs/ROADMAP.md` (status), `LICENSE`; dated
  last-updated line

### `/privacy.html` — privacy (stub until release)

- **Purpose:** truthful privacy page matching the shipped build
- **Content:** no accounts, no analytics, no data collection; network use =
  loading the audited page only; audit data stored app-private; share/export
  happens only when the user invokes it. Filled/verified at release phase
  with the Play Data Safety answers

### Plumbing files

- `robots.txt` — allow all + explicit AI-answer-engine agents + Sitemap line
- `sitemap.xml` — all four HTML pages, dated
- `favicon.svg` — teal rounded square with white pulse line
- `og-card.png` — generated text-free social card (used by every page's
  `og:image` / `twitter:image`)
- `site.css` — single stylesheet, light theme, system fonts

## Out of scope for the site

Blog posts, docs site beyond the above, comments, counters, fonts/CDN
dependencies that break offline-ish loading, any backend. Evergreen guides
(`how-it-works.html` and future picture walkthroughs of shipped features) are
**in scope** — see Pages.

## Deploy (owner action)

The agent never deploys. For the owner:

1. **GitHub Pages (automatic):** merge `website/` changes to `main` — the
   `.github/workflows/pages.yml` workflow builds and deploys the `website/`
   folder on every push to `main` (it requires a GitHub Pages site configured
   with Source = **GitHub Actions** in repo Settings → Pages). Subpath
   `/PagePulse/` is handled automatically for project sites; if a custom
   domain is added later, Pages serves from the domain root instead.
2. **GitHub Pages (manual alternative):** Settings → Pages → Source = Deploy
   from a branch → `main` / folder `/website`.
3. **Custom domain:** add a `CNAME` file in `website/` + DNS, then run the
   base-URL swap described in the Base URL section above.
