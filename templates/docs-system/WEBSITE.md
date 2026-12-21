<!-- SPDX-License-Identifier: MIT -->

# Website — [APP_NAME]

> Produced at the reference step (phase 0 / phase-0 reference) — see
> knowledge/dedicated-website.md and PLAN.md §1. **Every page of the
> dedicated website is described here, fully, before the site is built.**
> The reference step covers the app's screens too (docs/UI-REFERENCE.md)
> and the dedicated website's pages. Facts come from the repo and the
> launch record — never invented.

## Pages at a glance (every page, in order)

| Page | Face | Purpose | Key content & elements | SEO / AI notes |
|---|---|---|---|---|
| index.html | Human | [short purpose — who/what this app is for] | [hero + CTA + benefits + screenshots + honest answers] | meta/OG, canonical, llms.txt link |
| answers.html | AI | [answers page — every question anyone asks, together] | [Q&A grouped by theme + FAQ JSON-LD + llms.txt] | FAQPage JSON-LD, llms.txt, crawlable |
| [about / privacy / ...] | Human | [purpose] | [...] | [...] |

## Human face (index.html)

- [Landing page design — colorful, images, heavy CSS, animation,
  filters. Follow the reference stack approved in docs/UI-REFERENCE.md;
  never copy competitor layouts.]
- [What the two faces share: brand, colors, type, honesty. What differs:
  depth (rich vs simple), facts (same), page structure.]

## AI face (answers.html + llms.txt)

- [Every question a real human/AI would ask about the app, answered in
  one place — what it is, who it is for, costs, account, offline,
  privacy, how to get it, honest caveats, comparison. All in the repo's
  own voice, no invented facts.]
- [JSON-LD: FAQPage + Organization — see templates/dedicated-site/answers.html]
- [llms.txt — see templates/dedicated-site/llms.txt]

## SEO & answer-engine hygiene

- [meta/OG, canonical, sitemap.xml, robots.txt — both faces indexable]
- [llms.txt — AI-readable summary, same facts as the human face]
- [robots.txt — do not block AI crawlers; they arrive because this site
  is public and honest]
- [sitemap.xml — every page listed]

## What is never done here

- No invented ratings, review counts, downloads, or launch dates.
- No competitor screenshots (private-design screenshots = Drive only).
- No fake badges or fake endorsements.
- The web URL is never a second tracker — it mirrors the repo.
