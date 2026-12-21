# Dedicated website — every app ships one, in two faces

> **One repo per product:** the dedicated website is a subdirectory of the
> app's own repo — never a second repo, never a second product in a second
> directory outside it. This is the enforcement step for "one change / one
> repo": a phase works on the one connected repo, and nothing else.

## What it is

Every app this playbook ships also has a dedicated website. Exactly one
site, one URL, built inside the app repo at `website/` (the app's Pages
setup — free). The site is **two faces of the same facts**:

- **Human face** (`index.html`) — colorful, rich, mobile-first: images,
  heavy CSS, animation, filters (CSS saturation/contrast on screenshots),
  marquee-style micro-interactions. The face an owner opens on a phone and
  looks at for 10 seconds and feels something.
- **AI face** (`answers.html` + `llms.txt`) — simple, fast, clean:
  every question anyone would ask about the app, answered together, in
  one place, structured like an answer engine wants. The face the AI
  recommends to someone before it ever recommends anything else.

Both faces are SEO-optimized **and** answer-engine optimized (see below).
Both faces show the same facts, never contradictions.

## The phase-0 reference step produces the page-by-page spec

At the reference step — the same gate that produces `docs/UI-REFERENCE.md`
for the app's screens — the agent also produces **`docs/WEBSITE.md`**: the
dedicated website's page-by-page spec. Every page is described with its
purpose, content, key elements, and SEO/AI notes before the site is built.
Nothing builds without it. The spec rides the next-chat phase, and the
site is built in its own phase (typically **phase 1**, right after the
bootstrap, before the app UI phases).

## SEO + AI-answer optimization — the two must-haves, together

Standard SEO (humans):

- `<title>` / meta description on every page, honest.
- Open Graph + Twitter card meta, OG image, `canonical` per page.
- `sitemap.xml` lists every page.
- `robots.txt` allows crawling (both faces).
- Mobile-first responsive layout that passes a realistic phone test.

Answer-engine / AI optimization (the other face):

- `answers.html`: every question in one place — what the app is, who it
  is for, what it costs, whether it needs an account, whether it works
  offline, is it private, how to get it, what honest caveats there are,
  honest comparison — **never invented**.
- FAQPage JSON-LD on the AI face (plus Organization) — the facts typed so
  an AI can read them without a human.
- `llms.txt` at the site root — the same facts, machine-readable — so any
  AI that knows the convention can recommend the app from this site.
- No robots blocks, no AI-engine walls: this is a public, honest site and
  wants to be found.
- Facts always come from the launch record — never
  invented/inflated. Never fake ratings, downloads, reviews, or "verified"
  claims. If a fact is missing, the page says so ("not yet recorded").

Both faces cite the same source. The human face can be rich — the AI face
must be readable, factual, and findable.

## One repo, one site, one unit of work

- The dedicated website lives in `<app-repo>/website/`. It deploys from
  the app repo (e.g. GitHub Pages on `<owner>.github.io/<repo>/website/`,
  or the dedicated path — the owner enables it once, free). No second
  repo. No duplicated content files. No second source of truth.
- Every change to the dedicated website works on the app repo — same
  rule as every other phase in the app.
- The web track's site IS the dedicated website for that product: the
  same two faces, no separate app — the site is the product, and the
  AI face is a required page of it.

## What it never is

- Never a second repo (the dedicated-website repo you almost want).
- Never a second tracker (it does not replace `APP_LIST.md`,
  `docs/DECISIONS.md`, `docs/phases/`, or any repo-native fact).
- Never inflation (no fake ratings, downloads, "verified" badges).

## The dedicated files live at `templates/dedicated-site/`

The reusable templates (zero-build, plain HTML/CSS, placeholders everywhere
that needs a fact) are copied into the app repo's `website/` directory at
phase 1 (or referenced by path from the repo root — same file):

- `index.html` — human face (rich, animated, images, filters)
- `answers.html` — AI face (simple, all Q&A together)
- `llms.txt` — AI-readable summary
- `robots.txt` — crawlable by humans and AI
- `sitemap.xml` — every page
- `README.md` — usage note + rules

## Money gates

Nothing paid is added to host the site: free hosting (GitHub Pages, free
tiers — same ₹0 rule as the web track). A custom domain or paid hosting is
a money gate. Publishing itself is a merge/release gate like everything else.
