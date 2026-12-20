# Free-tier service discovery — a lead list is not proof

> Use community lists to **find candidates**, not to claim a provider is free,
> safe, available, or suitable. Reviewed `ripienaar/free-for-dev` at commit
> [`05dd12875e34a3fe64a9811849bfe3e8f6801e3a`](https://github.com/ripienaar/free-for-dev/tree/05dd12875e34a3fe64a9811849bfe3e8f6801e3a)
> on 2026-12-20. The snapshot has no root `LICENSE` file, so AppFlow links to
> it but does not copy or vendor its service descriptions. Provider terms and
> official documentation are the source of truth.

## 1. Scope

`free-for.dev` is a community-maintained discovery index for hosted developer
services and free-tier offers, spanning areas such as source hosting, CI,
cloud/hosting, APIs, managed data, identity, messaging, testing, monitoring,
security, and design tools. Its maintainers describe a focus on infrastructure
and hosted services rather than self-hosted software. The index is useful for
surfacing options that AppFlow's smaller verified catalogues may not cover.

It is **not**:

- a current price list, endorsement, security review, or guarantee that an
  entry still exists;
- a substitute for `knowledge/reuse-first.md` when evaluating source code or
  software dependencies;
- a reason to introduce a backend, account, tracker, or third-party processor
  where the product has no demonstrated need.

The pinned link above is the exact snapshot reviewed. Re-check the upstream
repository for newer entries when researching, but verify every selected offer
against its provider before relying on it.

## 2. Discovery workflow

1. **Name the capability and the evidence for needing it.** For example,
   "deliver crash reports from release builds" or "host a private API" — not
   "find a free service." Keep the product static/offline-first until observed
   needs justify more.
2. **Check AppFlow's existing defaults first.** For a website host, start at
   `webplaybook/knowledge/hosting-deploy.md` in AppFlow; the app snapshot does
   not include the web-only host catalogue. For code, libraries, and samples,
   use [`reuse-first.md`](reuse-first.md) and
   [`open-source-references.md`](open-source-references.md).
3. **Use free-for.dev as a discovery index only.** Search the relevant category
   for leads; shortlist at most three. The index is community-maintained, may
   lag policy or product changes, and is not the source for a quota, licence,
   privacy, or security claim.
4. **Verify on provider-controlled pages.** Read the current pricing/plan
   page, terms, privacy/security documentation, API limits, and status page.
   Record exact URLs and the UTC check date in `docs/RESEARCH.md`. If a claim
   cannot be verified from an official source, mark it unverified and do not
   use it to make a decision.
5. **Compare fit and risk, not the word "free."** Evaluate each candidate
   against §3, AppFlow's privacy/security requirements, and the product's
   offline and low-end-device constraints. Reject offers that fail a hard
   requirement; record the reason so the option is not re-litigated.
6. **Choose only when the evidence supports it.** Record the selected service,
   its limits, fallback, and check date in `docs/DECISIONS.md`. A free-tier
   choice is still a DECIDE-ONCE. A required card, paid upgrade, overage
   exposure, domain purchase, or other spend is a money GATE — never inferred
   from a green CI run or the word "free."

## 3. Free-tier risk checklist

For every shortlisted service, verify and record:

| Question | What to capture |
|---|---|
| **Free or trial?** | Whether the offer is a lasting plan, a time-limited trial, a credit, or a new-account promotion; when it expires and what happens then |
| **Quota** | Included requests, builds, seats, storage, transfer, compute, regions, and how/when each meter resets |
| **Overage** | Hard stop, throttling, suspension, automatic upgrade, or billable overage; whether a billing instrument is required or can be attached later |
| **Eligibility** | Country/region, personal vs commercial use, project/user limits, verification and age requirements, custom-domain restrictions |
| **Lifecycle** | Idle sleep, pause, account/project expiry, deletion/retention window, recovery path, and whether local or database data survives |
| **Privacy and security** | Data collected, processing/storage regions, retention, subprocessors, TLS, MFA, access controls, token scopes, and incident disclosures relevant to the data handled |
| **Continuity** | Backups/export, portability, lock-in, status history, support and any SLA that actually applies to the free plan |

Do not assume a free tier has a hard spend cap: budget alerts can notify without
blocking usage. Prefer a clear pause or hard stop over a billable overage, and
do not add a payment method without the owner's explicit money-gate approval.
Never put API keys, account identifiers, private user data, or payment details
in research notes, prompts, or Git.

## 4. Decision record

In `docs/RESEARCH.md` record the capability, up to three candidates, the official
source URLs and check dates, verified plan conditions, privacy/cost risks, and
why the rejected options lost. Note the discovery index and pinned commit only
as provenance, for example:

```text
Discovery lead: ripienaar/free-for-dev @ 05dd12875e34a3fe64a9811849bfe3e8f6801e3a
Provider terms verified: <official URL>, checked <YYYY-MM-DD UTC>
```

In `docs/DECISIONS.md` record the chosen provider, what the free plan does and
does not include, relevant quotas and overage behavior, a fallback/export plan,
and the next review date. Keep secrets out. A free-tier offer can change or be
withdrawn; re-check it before launch and before any deadline that depends on it.

## 5. Source hygiene

- Source: [ripienaar/free-for-dev](https://github.com/ripienaar/free-for-dev)
  — pinned snapshot reviewed above; the upstream `README.md` is a community
  index, not a vendor policy document.
- No root licence file was present in the reviewed tree. Per
  [`reuse-first.md` §3](reuse-first.md), do not reproduce its prose or list
  entries in AppFlow. Link to the upstream index and write original, dated
  verification notes from official provider sources instead.
- This guide intentionally contains no provider quotas or promises. A passing
  entry in any free-service list is a **research lead**, never a plan decision.
