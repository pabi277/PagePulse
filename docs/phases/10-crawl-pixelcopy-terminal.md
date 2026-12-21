# Phase 10 — PixelCopy Screenshots, Powerhouse Terminal, Multi-Page Crawler & Deep Auto-Audit

Date: `2026-12-21` · Branch: `arena/4d9377f0-pagepulse` · Owner approved: `"Ok start implementing"`

## Delivered

1. **Hardware-accelerated Screenshots (`WebViewCapture.kt`)**
   - API 26+ `PixelCopy` gated on `isAttachedToWindow` + `postVisualStateCallback` (captures WebGL/3D/canvas/video accurately; software `Canvas` fallback only on API 24–25 / detached views).
   - Modes: `shot` (viewport), `shot full` (band-stitched under a 24 MiB cap), `shot el <selector>` (crop), `shot annotated` (draw boxes → shoot → clear), `shot widths` (settled across configured widths).
   - Aliases: `shot`, `screenshot`, `ss`, `snap`, `capture`.
   - Inline thumbnail strip inside Terminal (`shots`), fullscreen preview dialog, **Save to Gallery** (`MediaStore`, `Pictures/PagePulse`, no storage permission), and **Share PNG** (`FileProvider`).

2. **Powerhouse Terminal DSL (`CommandRunner.kt` + `CommandAssertions.kt` + `TerminalTab.kt`)**
   - `&&` / `;` command chaining, `wait <ms>`, `waitload`, `waitidle`, `routes`, `sitemap`, `crawl [n]`, `links [internal|external|broken]`, `perf`, `net`, `contrast`, `headings`, `images`, `forms`, `css <sel>`, `text <sel>`, `assert <expr>`, `macro <name>`, `macros`.
   - Prefix autocomplete chips, `↑` history recall, Levenshtein `"Did you mean…"` hints, color-coded `PASS`/`FAIL` output. Zero arbitrary JS `eval`, zero in-app LLM keys (AI Posture A).

3. **Multi-Page Site Crawler (`SiteCrawler.kt` + `SiteFetcher.kt`)**
   - `robots.txt` (`Sitemap:` + `Disallow:`) + `sitemap.xml` / nested sitemap index + live rendered DOM internal links.
   - Safe path blocklist (`logout`, `delete`, `remove`, `unsubscribe`, `pay`, `checkout/confirm`), static asset filtering, tracking param stripping, template grouping (`/blog/:slug`, `/products/:id`).
   - `HomeScreen` `CrawlMode` chip strip: `Single`, `Smart 8`, `Deep 20`, `Custom` (extra routes textarea).
   - Per-page truthful findings/scores, Site Score capped by weak critical pages, cross-page duplicate `<title>`, missing `<h1>`, HTTP 4xx/5xx, and broken link checks.

4. **Deep Auto-Audit (`DeepAuditJs.kt` + `EngineOps.kt`)**
   - `document.fonts.ready` + double-rAF readiness settle; subresource 4xx/5xx tracking.
   - Core Web Vitals proxies (TTFB, DCL, Load, LCP, CLS, long tasks, DOM count), broken/missing-alt/oversized images, missing form labels, heading skips, WCAG AA contrast sampling, sticky header occlusion, SEO meta/lang hygiene.
   - Surfaced in Checks tab, `ReportViewerScreen`, and `report.html`.

## Verification

- Code commit `2b7e287` — CI run `50770945943` **SUCCESS** in `3m 15s` (`lintDebug`, `detekt`, `testDebugUnitTest`, `assembleDebug`, `security-scan.sh`, Visual Pass, APK inspect).
- Visual Pass commit `9f84651` (`docs/visual-pass/latest/`): verified `Single`/`Smart 8`/`Deep 20`/`Custom` strip, `"Manual watch — take your time"` peek copy, and `"1 finding"` pluralization. Fixed 200%-font right-edge clipping of `Custom` chip by switching `CrawlModeRow` to `FlowRow`.
- Progress APK zip artifact: `app-progress-apk` (`13,072,177 B`, `id=17424848650`, under 16 MiB cap).
- Visual Pass screenshots artifact: `visual-pass-screenshots` (`645,425 B`, `id=17425675033`).
