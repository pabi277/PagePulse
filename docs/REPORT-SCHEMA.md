# PagePulse — Report Bundle & Schema Reference

Exact contract for `report.zip` produced by `ReportPackager` and `ReportSuite`
(`app/src/main/kotlin/com/pabi277/pagepulse/audit/report/`).

---

## 1. Archive layout (`report.zip`)

**Save ZIP to Downloads** names the file:
```
PagePulse-<sanitized-host>-<last-6-alnum-of-auditId>.zip
```
(Fallback host: `audit`; fallback suffix: `report`; host truncated to `40` chars, lowercased, non-`[a-z0-9.-]` replaced with `-`.)

`ReportPackager.packageAudit()` zips every regular file inside `filesDir/audits/<auditId>/shots/` flat at the archive root:

| Entry | Format | Description |
|---|---|---|
| `report.html` | HTML5 | Human-readable self-contained report with Fix-Diff, **Copy summary for AI**, and (when enabled) deduplicated inline base64 PNG screenshots (max `2,000,000` B per image, `12,000,000` B total data-URI budget). |
| `meta.json` | JSON | Full structured audit record (`SavedReportMeta`). **Read this first** in scripts and AI agents. |
| `findings.json` | JSON | Pretty-printed array of `Finding` objects (same list as `meta.json`'s `findings`). |
| `score-card.png` | PNG | Rendered shareable score card image. |
| `w<dp>.png` | PNG | Primary viewport capture at width `<dp>` (e.g., `w360.png`, `w390.png`, `w430.png`, `w480.png`, `w1280.png`). |
| `page-<num>-<slug>.png` | PNG | Crawled page or manual-session screen capture (`SiteCrawler.kt`). |
| `<label>.png` or `s<widthDp>-<suffix>.png` | PNG | Terminal `shot` capture (optional custom label `1–28` chars `[a-zA-Z0-9_-]`). |
| `<label\|w>-<dp>.png` | PNG | Terminal `shot widths` sweep capture. |

*(Unzipped into one directory, `report.html`'s relative image references resolve locally.)*

---

## 2. Feel Score & Motion Gate (`Score.kt`)

- **Six equal-weight dimensions** (`0.0..10.0`, floor `0.0`):
  `spacing`, `colour`, `typography`, `consistency`, `state`, `motion`.
- **Per-finding deduction** inside its dimension:
  - `ERROR`: **`-2.0`**
  - `WARN`: **`-1.0`**
  - `INFO`: **`-0.5`**
- **Total score:** `round(mean(dims.values) * 10)` clamped to **`0..100`**.
- **Motion Gate caps** (unresolved motion issues cannot be hidden by good spacing):
  - Any `motion` finding with `severity == "ERROR"`: `dims.motion <= 4.0`, **`total <= 70`**, `motionGated = true`.
  - Else any `motion` finding with `severity == "WARN"`: `dims.motion <= 7.0`, **`total <= 85`**, `motionGated = true`.

---

## 3. `meta.json` (`SavedReportMeta`)

```json
{
  "url": "https://example.com/",
  "pageTitle": "Example Domain",
  "createdAtEpochMs": 1766300000000,
  "score": {
    "dims": {
      "spacing": 10.0,
      "colour": 10.0,
      "typography": 10.0,
      "consistency": 10.0,
      "state": 10.0,
      "motion": 10.0
    },
    "total": 100,
    "motionGated": false
  },
  "findings": [],
  "shotNames": ["w360.png", "w390.png", "w430.png", "w480.png", "w1280.png"],
  "motionReport": { ... },
  "deepHealth": { ... },
  "pages": [],
  "brokenLinks": [],
  "pinnedNotes": [],
  "terminalLines": [],
  "previousAuditId": null,
  "previousScore": null,
  "previousFindingIds": [],
  "runMode": "auto"
}
```

### Top-level fields
| Field | Type | Default | Description |
|---|---|---|---|
| `url` | `string` | required | Audited URL |
| `pageTitle` | `string?` | `null` | Document `<title>` |
| `createdAtEpochMs` | `long` | required | Unix timestamp in milliseconds |
| `score` | `ScoreResult?` | `null` | `{ dims: Map<String, Double>, total: Int, motionGated: Boolean }` |
| `findings` | `Finding[]` | `[]` | All stable-ID findings |
| `shotNames` | `string[]` | `[]` | Filenames of screenshots inside the archive |
| `motionReport` | `MotionReport?` | `null` | 3D/WebGL/animation/FPS telemetry |
| `deepHealth` | `DeepHealthReport?` | `null` | SEO, CWV proxies, image, form, contrast, link inventory |
| `pages` | `PageAuditSummary[]` | `[]` | Multi-page crawl or manual-session screens |
| `brokenLinks` | `BrokenLink[]` | `[]` | Broken links found during crawl |
| `pinnedNotes` | `string[]` | `[]` | Manual notes added via Terminal `flag <note>` |
| `terminalLines` | `CommandLine[]` | `[]` | Transcript of Terminal commands and outputs |
| `previousAuditId` | `string?` | `null` | Prior audit ID for the same URL (Fix-Diff baseline) |
| `previousScore` | `int?` | `null` | Prior Feel Score (0–100) |
| `previousFindingIds` | `string[]` (set) | `[]` | Prior finding `id`s used to compute `+new / −fixed / unchanged` |
| `runMode` | `string` | `"auto"` | `"auto"` (scripted walker) or `"manual"` (Manual watch session) |

### `Finding` (`findings.json` items)
| Field | Type | Description |
|---|---|---|
| `id` | `string` | Stable identifier across runs (Fix-Diff matches by `id`) |
| `dim` | `string` | One of `spacing`, `colour`, `typography`, `consistency`, `state`, `motion` |
| `severity` | `string` | `"ERROR"`, `"WARN"`, or `"INFO"` |
| `message` | `string` | Human-readable explanation with observed counts/values |
| `widthDp` | `int?` | Viewport width in dp when width-scoped, else `null` |

### `MotionReport`
| Field | Type | Default | Description |
|---|---|---|---|
| `transforms3d` | `int` | `0` | Elements with 3D CSS transforms (`matrix3d`, `translate3d`, `rotateX/Y/Z`, etc.) |
| `preserve3d` | `int` | `0` | Elements using `transform-style: preserve-3d` |
| `perspectiveCount` | `int` | `0` | Elements declaring `perspective` |
| `backfaceHidden` | `int` | `0` | Elements using `backface-visibility: hidden` |
| `webglCanvases` | `int` | `0` | WebGL `<canvas>` count |
| `oversizedCanvases` | `int` | `0` | Oversized canvas/WebGL surfaces |
| `activeAnimations` | `int` | `0` | Live Web Animations count |
| `compositorProps` | `int` | `0` | Compositor-friendly animated properties |
| `layoutThrashProps` | `int` | `0` | Layout-thrashing animated properties (`top/left/width/height/margin/padding/filter/box-shadow`) |
| `backdropFilters` | `int` | `0` | Elements with `backdrop-filter` blur |
| `willChangeCount` | `int` | `0` | Elements declaring `will-change` |
| `modernCssFeatures` | `string[]` | `[]` | Detected modern CSS features |
| `samples3d` | `string[]` | `[]` | Sample 3D element descriptors |
| `fps` | `int?` | `null` | Measured on-device FPS |
| `droppedFrames` | `int?` | `null` | Dropped frames counted during FPS probe |

### `DeepHealthReport`
| Field | Type | Default | Description |
|---|---|---|---|
| `title` | `string` | `""` | Document title |
| `metaDescription` | `boolean` | `false` | `<meta name="description">` present |
| `canonical` | `boolean` | `false` | `<link rel="canonical">` present |
| `lang` | `string` | `""` | `<html lang="...">` value |
| `h1Count` | `int` | `0` | Count of `<h1>` elements |
| `headingSkips` | `int` | `0` | Skipped heading level jumps (e.g. `H1 → H3`) |
| `domNodes` | `int` | `0` | Total DOM node count |
| `ttfbMs`, `dclMs`, `loadMs`, `lcpMs` | `int` | `0` | Navigation/paint timing proxies in milliseconds |
| `cls` | `double` | `0.0` | Cumulative Layout Shift proxy |
| `longTasks` | `int` | `0` | Observed long tasks count |
| `brokenImages` | `int` | `0` | Loaded `<img>` elements with `naturalWidth === 0` |
| `missingAlt` | `int` | `0` | Images >24×24px lacking `alt` attribute |
| `oversizedImages` | `int` | `0` | Images with `naturalWidth > renderedWidth * 2.2` |
| `missingFormLabels` | `int` | `0` | Inputs/selects/textareas lacking associated label or ARIA label |
| `lowContrastCount` | `int` | `0` | Sampled elements below WCAG AA contrast |
| `stickyHeaderPct` | `int` | `0` | Sticky/fixed header share of viewport height (%) |
| `internalLinks` | `string[]` | `[]` | Discovered same-origin links |
| `externalLinks` | `string[]` | `[]` | Discovered external links |

### `PageAuditSummary` (`pages[]`)
| Field | Type | Default | Description |
|---|---|---|---|
| `url` | `string` | required | Page URL |
| `path` | `string` | required | URL path |
| `depth` | `int` | `0` | Crawl depth (`0` = start URL) |
| `statusCode` | `int?` | `null` | HTTP response status if recorded |
| `title` | `string?` | `null` | Page `<title>` |
| `h1Count` | `int` | `0` | `<h1>` count |
| `score` | `int?` | `null` | Per-page Feel Score |
| `findingCount` | `int` | `0` | Findings on this page |
| `errorCount` | `int` | `0` | `ERROR` findings on this page |
| `overflowWidths` | `int[]` | `[]` | Widths (dp) with horizontal overflow |
| `shotName` | `string?` | `null` | Screenshot filename for this page |
| `source` | `string` | `"auto"` | Origin of entry (`auto`, `manual`, etc.) |
| `host` | `string?` | `null` | Page host |

### `BrokenLink` (`brokenLinks[]`) & `CommandLine` (`terminalLines[]`)
- `BrokenLink`: `{ sourcePage: string, targetUrl: string, status: string }`
- `CommandLine`: `{ id: long, text: string, isCommand: boolean = false, ok: boolean = true }`

---

## 4. Complete stable finding ID catalog

### Core checks (`ChecksJs.kt`)
| ID | Dim | Severity | Trigger |
|---|---|---|---|
| `viewport-meta` | `spacing` | `ERROR` / `WARN` | Missing viewport meta (`ERROR`) or missing `width=device-width` (`WARN`) |
| `overflow-<widthDp>` | `spacing` | `ERROR` | `scrollWidth > clientWidth + 1` at `<widthDp>` |
| `tap-small-<widthDp>` | `spacing` | `WARN` / `ERROR` | Visible interactive elements `< 48dp` (`ERROR` when `> 5`) |
| `type-clipped` | `typography` | `WARN` | Text elements clipping horizontally (`scrollWidth > clientWidth`) |
| `motion-transition-all` | `motion` | `ERROR` | Stylesheet uses `transition: all` (**gates total ≤ 70**) |
| `motion-no-reduced` | `motion` | `WARN` | Transitions present without `prefers-reduced-motion` (**gates total ≤ 85**) |
| `motion-cross-origin` | `motion` | `INFO` | Cross-origin stylesheets unreadable for CSS inspection |
| `a11y-img-alt` | `consistency` | `WARN` | Images missing `alt` text |
| `a11y-lang` | `consistency` | `WARN` | `<html>` missing `lang` attribute |
| `a11y-h1` | `consistency` | `WARN` / `INFO` | `0` H1s (`WARN`) or `> 1` H1s (`INFO`) |
| `a11y-landmark-main` | `consistency` | `INFO` | Missing `<main>` / `[role=main]` |
| `a11y-contrast` | `colour` | `WARN` / `ERROR` | Sampled text pairs below WCAG AA (`ERROR` when `> 3`) |
| `hygiene-title` | `state` | `WARN` | Missing `<title>` |
| `hygiene-meta-desc` | `state` | `INFO` | Missing `<meta name="description">` |
| `state-focus-style` | `state` | `WARN` | No `:focus` style rule found in readable stylesheets |

### Engine, readiness & transport (`AuditEngine.kt`, `ReportSuite.kt`)
| ID | Dim | Severity | Trigger |
|---|---|---|---|
| `load-slow` | `state` | `WARN` | Page rendered slowly (`SLOW_LOADED`) while background requests remained active |
| `textzoom-overflow` | `spacing` | `WARN` | Horizontal overflow at `200%` WebView text zoom |
| `transport-redirect` | `state` | `INFO` | Main URL redirected during load |
| `transport-http` | `state` | `ERROR` | HTTP error loading main page |
| `transport-ssl` | `state` | `ERROR` | SSL error aborted load |
| `hygiene-console` | `state` | `WARN` | One or more browser console errors |

### Motion, 3D & CSS inspector (`MotionCssInspector.kt`)
| ID | Dim | Severity | Trigger |
|---|---|---|---|
| `css-layout-animation` | `motion` | `WARN` | `>= 1` rule animates layout properties (`top/left/width/height/margin/padding/filter/box-shadow`) (**gates total ≤ 85**) |
| `css-backdrop-heavy` | `motion` | `INFO` | `>= 4` `backdrop-filter` blurs |
| `css-will-change-excess` | `motion` | `INFO` | `>= 8` elements declaring `will-change` |
| `motion-webgl-oversized` | `motion` | `WARN` | `>= 1` oversized canvas/WebGL surface (**gates total ≤ 85**) |
| `motion-3d-detected` | `motion` | `INFO` | 3D CSS transforms or WebGL canvases present |
| `motion-fps-drop` | `motion` | `WARN` | Measured FPS `< 45` or dropped frames `>= 4` (**gates total ≤ 85**) |

### Deep health probes (`DeepAuditJs.kt`)
| ID | Dim | Severity | Trigger |
|---|---|---|---|
| `img-broken` | `state` | `ERROR` | `brokenImages > 0` |
| `img-missing-alt` | `typography` | `WARN` | `missingAlt > 0` |
| `img-oversized` | `motion` | `INFO` | `oversizedImages > 0` (`naturalWidth > 2.2×` rendered width) |
| `a11y-contrast` | `colour` | `WARN` | `lowContrastCount > 0` |
| `a11y-form-labels` | `state` | `WARN` | `missingFormLabels > 0` |
| `a11y-heading-skip` | `typography` | `INFO` | `headingSkips > 0` |
| `layout-sticky-heavy` | `spacing` | `WARN` | `stickyHeaderPct >= 18%` |
| `seo-meta-desc` | `consistency` | `INFO` | Missing `<meta name="description">` |
| `a11y-missing-lang` | `consistency` | `INFO` | Missing `<html lang>` |
| `perf-lcp-slow` | `motion` | `WARN` | `lcpMs > 2500` (**gates total ≤ 85**) |
| `perf-cls-shift` | `spacing` | `WARN` | `cls > 0.1` |
| `perf-dom-large` | `motion` | `INFO` | `domNodes > 1500` |

### Multi-page site crawl (`SiteCrawler.kt`)
| ID | Dim | Severity | Trigger |
|---|---|---|---|
| `seo-duplicate-titles` | `consistency` | `WARN` | Two or more crawled pages share the same `<title>` |
| `seo-missing-h1-pages` | `typography` | `WARN` | One or more crawled pages lack an `<h1>` |
| `site-http-errors` | `state` | `ERROR` | One or more crawled pages returned HTTP `>= 400` |
| `site-broken-links` | `state` | `WARN` | One or more broken links detected across the crawl |

*(Note: some rules appear in both `ChecksJs` and `DeepAuditJs` under distinct IDs — e.g. `a11y-img-alt` vs `img-missing-alt`, `a11y-lang` vs `a11y-missing-lang`, `hygiene-meta-desc` vs `seo-meta-desc`. Treat duplicate signals on the same root cause as one real fix item. **Scoring follows that rule:** `Score.compute` collapses each root cause to one representative (`Score.ROOT_CAUSE_ALIASES` — canonical IDs `a11y-img-alt`, `a11y-lang`, `hygiene-meta-desc`; the most severe signal wins), so the Feel Score never double-penalises one problem. The report and `findings.json` still list every signal unchanged.)*
