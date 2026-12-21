# Owner design inputs — captured reference sites and external mockups

> Two owner-supplied channels that raise styling quality on **both tracks**
> (web and Android). The agent cannot be trusted to invent great taste
> alone; the owner feeds it (a) real sites that already have good CSS and
> (b) high-quality design images the owner generates with external tools.
> Both channels are **inputs to the existing design flow** (plan chat →
> reference site → approval → tokens freeze → build) — they add no new
> question batches and change no approval gate.
>
> Governing doctrine: **adapt, never copy.** Companion files:
> [ui-reference-site.md](ui-reference-site.md),
> [web-ui-references.md](web-ui-references.md), reuse-first.md §3.

## 1. Channel A — captured reference sites (owner zips a good-CSS site)

**Flow:** the owner finds the most relevant existing site with good CSS,
captures it (any web-to-zip / save-page tool), uploads the zip to Drive or
the workspace, and says "use this as a reference."

**Agent procedure:**

1. **Fetch and unpack in temp space** (e.g. `/tmp`), never directly in the
   product repo. If zips landed in the workspace, delete them after
   unpacking — the working tree stays clean.
2. **Inventory:** file count, HTML files, CSS file count and total bytes,
   detectable frameworks (Bootstrap, Tailwind, Next.js chunks…), inline
   styles.
3. **Dedupe:** hash the CSS trees; identical or near-identical captures
   collapse to the fullest one. Re-uploads are common — expect them.
4. **Grade each unique capture:**
   - **REJECT — dead captures.** Empty documents (`<html><head></head>
     <body></body></html>`), "page has moved" placeholders, challenge/
     interstitial pages. They contain no design to study.
   - **STUDY (technique only) — dated or framework-default looks** (e.g.
     stock Bootstrap 3 styling). Useful for structure and section rhythm;
     never a beauty target — web-ui-references.md §6 warns how fast the
     default look reads as generic.
   - **STUDY (primary) — modern, well-crafted CSS:** component systems,
     design-token-style color/type/spacing scales, motion patterns,
     responsive behaviour. This is the material that raises output quality.
5. **Extract clean-room technique notes only** — spacing scale, type
   system, color roles, hover/motion patterns, layout idioms — into
   `docs/RESEARCH.md` (design direction section) or `docs/UI-REFERENCE.md`.
   **The captured code, text, assets, and distinctive composition never
   enter the product repo, the reference site, or the shipped app.**
   Patterns are studied; expression is re-authored in the project's own
   style ("my own style, with the app style — no full copy").
6. **Licence rule:** a capture is the owner's private study material.
   Site CSS is generally not licensed for reuse — verbatim copying is
   prohibited by this file, reuse-first.md §3, and the clean-room rules in
   PLAN.md. Keep captures ignored or outside git (Drive/temp); do not
   commit them without an explicit owner decision recorded in
   `docs/DECISIONS.md`.

## 2. Channel B — owner-generated mockup images (external image tools)

**Flow:** once the plan chat's brief exists (direction + scope +
`docs/UI-REFERENCE.md` skeleton), the owner generates high-quality design
images with an external tool of their choice (ChatGPT, Gemini, or any
other — the owner's account, the owner's call; the agent does not generate
these) and supplies them in chat or via Drive.

**Agent procedure:**

1. **Treat as private, temporary design input** — same hygiene as Play
   comparator screenshots (PLAN.md §1): never commit or push by default;
   if working copies are needed, add `design/private-mockups/` to
   `.gitignore` **before** copying and verify with `git check-ignore`.
   If the owner explicitly wants the mockups versioned as project design
   assets, that is an owner decision recorded in `docs/DECISIONS.md` first.
2. **Seed the reference site from them:** extract the color roles, type
   hierarchy, layout structure, spacing feel, and component style into a
   token draft — then build the reference site (Phase 0 / site build)
   to match, through the **existing** approval gate: present in chat, owner
   corrects, owner approves, tokens freeze (ui-reference-site.md §§3–4).
   Nothing about the gate changes.
3. **They are answers, not questions.** Supplying mockups counts as the
   design-direction input already covered by the DECIDE-ONCE design
   direction — no new question batch. If mockups contradict the recorded
   direction, that is a GATE-level change (ui-reference-site.md §3).
4. **Record provenance honestly** in `docs/UI-REFERENCE.md`: design seeded
   from owner-supplied mockups (date, external tool used if stated). Never
   claim the agent produced them.

## 3. How the two channels combine

```
plan chat (brief: direction, scope, screens)
   → owner generates mockup images externally (Channel B)
   → owner supplies captured good-CSS sites (Channel A)
   → agent: dedupe + grade captures, extract technique notes,
     draft tokens from mockups
   → reference site built (web: the site itself; app: design/reference/)
   → owner approves in chat → tokens freeze
   → build: web track ships it; Android maps it to Compose
```

Both channels feed **one** chosen visual language (web-ui-references.md
§7: one stack, one theme) — mixing several references into one product is
the exact failure this file exists to prevent.

## 4. Rules that never bend

- Adapt, never copy: no captured code, text, images, or distinctive
  composition in the repo or the shipped product.
- Captures and default-private mockups stay out of git unless the owner
  explicitly decides otherwise (recorded first).
- Dedupe and grade before anything is used; dead captures are discarded,
  not studied.
- The approval gate and token freeze are unchanged — inputs improve what
  reaches the gate, not whether the gate exists.
- No new question batches: these channels are answers the owner chooses
  to give, exercised under the ask-less, gate-always policy (PLAN.md §3).

## 5. Channel C — motion personality (aliveness)

**Flow:** with a capture or mockups, the owner also says how the site
should *feel* when it moves — a personality ("soft and calm" ↔ "loud and
cyber") and optionally 1–2 animated reference sites whose motion
character they like. Same ask-less policy: this is an answer the owner
chooses to give, not a new question batch.

**Agent procedure:**

1. Record the personality verbatim, with date, as a DECIDE-ONCE in
   `docs/DECISIONS.md` — it scopes `webplaybook/knowledge/motion-alive.md`
   rule R8 and what Visual Pass dimension 6 scores against.
2. From animated reference sites, extract clean-room motion notes only —
   loop types, durations, where motion lives (environment vs component),
   exit choreography — never code (Channel A steps 5–6 hygiene applies).
3. A calm personality is not a low score: "soft/calm" sites still must
   *move* (loops, exits, feedback) — stillness is the failure, not
   volume. Score against the recorded personality, not generic taste.
