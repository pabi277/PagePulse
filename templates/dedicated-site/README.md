<!-- SPDX-License-Identifier: MIT -->

# dedicated-site — the two-face dedicated website

> A rich **human-facing** landing page (`index.html`) plus a simple **AI
> face** (`answers.html`) that answers every question anyone asks about
> the app, all together, structured for answer engines and AI
> recommendations. One site, one URL, both faces, honest facts only.

Built into every app repo as the dedicated website for that app — see
[knowledge/dedicated-website.md](../../knowledge/dedicated-website.md).

## Files

| File | What |
|---|---|
| `index.html` | Human face: rich, colorful, animated, images, CSS filters. Fill placeholders from the app's launch record. Never invent facts. |
| `answers.html` | AI face: simple, all Q&A together, FAQPage JSON-LD, updated with the launch record. |
| `llms.txt` | AI-readable summary (same facts; keep in sync). |
| `robots.txt` / `sitemap.xml` | SEO hygiene; both faces are indexable. |

## Rules

- One repo, one site — the dedicated website is a subdirectory of the
  app's own repo, never a separate repo.
- Facts only — no invented titles, ratings, downloads, or launch dates.
  Replace `[PLACEHOLDER]` wherever this file appears; never ship a
  placeholder to production.
- Both faces are SEO'd: meta/OG, sitemap, JSON-LD, `llms.txt`,
  honestly linked.
