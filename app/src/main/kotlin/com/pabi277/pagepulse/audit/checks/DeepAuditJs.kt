package com.pabi277.pagepulse.audit.checks

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
data class DeepHealthReport(
    val title: String = "",
    val metaDescription: Boolean = false,
    val canonical: Boolean = false,
    val lang: String = "",
    val h1Count: Int = 0,
    val headingSkips: Int = 0,
    val domNodes: Int = 0,
    val ttfbMs: Int = 0,
    val dclMs: Int = 0,
    val loadMs: Int = 0,
    val lcpMs: Int = 0,
    val cls: Double = 0.0,
    val longTasks: Int = 0,
    val brokenImages: Int = 0,
    val missingAlt: Int = 0,
    val oversizedImages: Int = 0,
    val missingFormLabels: Int = 0,
    val lowContrastCount: Int = 0,
    val stickyHeaderPct: Int = 0,
    val internalLinks: List<String> = emptyList(),
    val externalLinks: List<String> = emptyList(),
)

/**
 * Phase 12 deep read-only auto-audit JS probes & pure parsers:
 * Core Web Vitals proxies, broken/oversized images, SEO meta hygiene,
 * heading skips, form label coverage, WCAG contrast sampling, sticky header
 * occlusion, internal/external links, and computed CSS inspection.
 */
object DeepAuditJs {

    private val json = Json { ignoreUnknownKeys = true }
    private const val SLOW_LCP_MS = 2_500
    private const val HIGH_CLS = 0.1
    private const val STICKY_WARN_PCT = 18
    private const val DOM_WARN_NODES = 1_500

    /** Wait for webfonts + two animation frames before measuring/capturing. */
    val JS_WAIT_READY: String = """
        (function(){
          window.__ppReady = false;
          var done = function(){ requestAnimationFrame(function(){
            requestAnimationFrame(function(){ window.__ppReady = true; });
          }); };
          if (document.fonts && document.fonts.ready) {
            Promise.race([document.fonts.ready, new Promise(function(r){ setTimeout(r, 800); })])
              .then(done).catch(done);
          } else { done(); }
          return 'waiting';
        })()
    """.trimIndent()

    const val JS_IS_READY: String = "window.__ppReady === true ? 'yes' : 'no'"

    /** Deep read-only health & SEO & CWV & link inventory probe. */
    val JS_DEEP_HEALTH: String = """
        (function(){
          var d = document, nav = performance.getEntriesByType('navigation')[0];
          var ttfb = nav ? Math.round(nav.responseStart) : 0;
          var dcl = nav ? Math.round(nav.domContentLoadedEventEnd) : 0;
          var load = nav ? Math.round(nav.loadEventEnd) : 0;
          var lcp = 0, cls = 0, longT = 0;
          try {
            var le = performance.getEntriesByType('largest-contentful-paint');
            if (le && le.length) lcp = Math.round(le[le.length - 1].startTime);
            var ls = performance.getEntriesByType('layout-shift');
            for (var c = 0; c < ls.length; c++) if (!ls[c].hadRecentInput) cls += ls[c].value;
            var lt = performance.getEntriesByType('longtask');
            longT = lt ? lt.length : 0;
          } catch (e) {}
          var hs = d.querySelectorAll('h1,h2,h3,h4,h5,h6'), prev = 0, skips = 0, h1 = 0;
          for (var h = 0; h < hs.length; h++) {
            var lvl = Number(hs[h].tagName[1]);
            if (lvl === 1) h1++;
            if (prev > 0 && lvl > prev + 1) skips++;
            prev = lvl;
          }
          var imgs = d.querySelectorAll('img'), bImg = 0, noAlt = 0, bigImg = 0;
          for (var i = 0; i < imgs.length && i < 200; i++) {
            var im = imgs[i], rc = im.getBoundingClientRect();
            if (im.complete && im.naturalWidth === 0) bImg++;
            if (!im.hasAttribute('alt') && rc.width > 24 && rc.height > 24) noAlt++;
            if (rc.width > 20 && im.naturalWidth > rc.width * 2.2) bigImg++;
          }
          var inputs = d.querySelectorAll('input,select,textarea'), noLbl = 0;
          for (var f = 0; f < inputs.length && f < 100; f++) {
            var ip = inputs[f], tp = (ip.type || '').toLowerCase();
            if (tp === 'hidden' || tp === 'submit' || tp === 'button') continue;
            var hasL = (ip.id && d.querySelector('label[for="' + ip.id + '"]')) ||
              ip.getAttribute('aria-label') || ip.getAttribute('aria-labelledby') || ip.closest('label');
            if (!hasL) noLbl++;
          }
          function parseRgb(s) {
            var m = String(s).match(/rgba?\(\s*([\d.]+)[,\s]+([\d.]+)[,\s]+([\d.]+)(?:[,\/\s]+([\d.]+))?\s*\)/i);
            return m ? [+m[1], +m[2], +m[3], m[4] === undefined ? 1 : +m[4]] : null;
          }
          function blendRgb(fg, bg) {
            var a = fg[3], inv = 1 - a;
            return [fg[0] * a + bg[0] * inv, fg[1] * a + bg[1] * inv, fg[2] * a + bg[2] * inv, 1];
          }
          function lum(rgb) {
            return [0,1,2].reduce(function(acc, idx, j) {
              var v = rgb[idx] / 255;
              v = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
              return acc + v * (j === 0 ? 0.2126 : j === 1 ? 0.7152 : 0.0722);
            }, 0);
          }
          function bgOf(el) {
            var layers = [], cur = el, guard = 0;
            while (cur && cur !== d && guard++ < 40) {
              var bg = parseRgb(getComputedStyle(cur).backgroundColor);
              if (bg && bg[3] > 0) {
                layers.push(bg);
                if (bg[3] >= 0.99) break;
              }
              cur = cur.parentElement || (cur.getRootNode && cur.getRootNode().host) || null;
            }
            var acc = [255, 255, 255, 1];
            for (var li = layers.length - 1; li >= 0; li--) acc = blendRgb(layers[li], acc);
            return acc;
          }
          var txtEls = d.querySelectorAll('p,a,button,li,span,h1,h2,h3,h4'), lowC = 0;
          for (var t = 0; t < txtEls.length && t < 120; t++) {
            var te = txtEls[t];
            if (!te.innerText || te.offsetParent === null) continue;
            var cs = getComputedStyle(te), fg = parseRgb(cs.color), bg = bgOf(te);
            if (!fg || fg[3] === 0 || !bg) continue;
            var fgB = fg[3] < 0.99 ? blendRgb(fg, bg) : fg;
            var l1 = lum(fgB), l2 = lum(bg), ratio = (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
            var minR = parseFloat(cs.fontSize) >= 24 ? 3 : 4.5;
            if (ratio < minR) lowC++;
          }
          var stickyH = 0, vh = window.innerHeight || 1;
          var topEls = d.querySelectorAll('header,nav,[style*="fixed"],[style*="sticky"]');
          for (var s = 0; s < topEls.length && s < 40; s++) {
            var sc = getComputedStyle(topEls[s]), sr = topEls[s].getBoundingClientRect();
            if ((sc.position === 'fixed' || sc.position === 'sticky') && sr.top <= 4 && sr.height < vh * 0.6) {
              stickyH = Math.max(stickyH, sr.height);
            }
          }
          var ints = [], exts = [], seen = {}, host = location.host.replace(/^www\./, '');
          var as = d.querySelectorAll('a[href]');
          for (var a = 0; a < as.length && a < 200; a++) {
            var href = as[a].getAttribute('href') || '';
            if (!href || (href[0] === '#' && href[1] !== '/' && href[1] !== '!')) continue;
            var abs = as[a].href;
            if (!abs || seen[abs]) continue;
            seen[abs] = 1;
            try {
              var u = new URL(abs);
              if (u.host.replace(/^www\./, '') === host) ints.push(abs);
              else if (/^https?:/.test(u.protocol)) exts.push(abs);
            } catch (e) {}
          }
          return JSON.stringify({
            title: (d.title || '').slice(0, 120),
            metaDescription: !!d.querySelector('meta[name="description"]'),
            canonical: !!d.querySelector('link[rel="canonical"]'),
            lang: (d.documentElement.lang || '').slice(0, 20),
            h1Count: h1, headingSkips: skips, domNodes: d.getElementsByTagName('*').length,
            ttfbMs: ttfb, dclMs: dcl, loadMs: load, lcpMs: lcp,
            cls: Math.round(cls * 1000) / 1000, longTasks: longT,
            brokenImages: bImg, missingAlt: noAlt, oversizedImages: bigImg,
            missingFormLabels: noLbl, lowContrastCount: lowC,
            stickyHeaderPct: Math.round((stickyH / vh) * 100),
            internalLinks: ints.slice(0, 80), externalLinks: exts.slice(0, 40)
          });
        })()
    """.trimIndent()

    fun parse(raw: String?): DeepHealthReport? {
        if (raw.isNullOrBlank()) return null
        return try {
            json.decodeFromString<DeepHealthReport>(raw)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** Convert deep audit metrics into findings with stable IDs. */
    fun toFindings(r: DeepHealthReport, widthDp: Int): List<Finding> =
        mediaFindings(r, widthDp) + a11ySeoFindings(r) + perfFindings(r)

    private fun mediaFindings(r: DeepHealthReport, widthDp: Int): List<Finding> = buildList {
        if (r.brokenImages > 0) {
            add(Finding("img-broken", Score.DIM_STATE, Severity.ERROR,
                "${r.brokenImages} broken image(s) (naturalWidth = 0)", widthDp))
        }
        if (r.missingAlt > 0) {
            add(Finding("img-missing-alt", Score.DIM_TYPOGRAPHY, Severity.WARN,
                "${r.missingAlt} image(s) missing alt text", widthDp))
        }
        if (r.oversizedImages > 0) {
            add(Finding("img-oversized", Score.DIM_MOTION, Severity.INFO,
                "${r.oversizedImages} oversized image(s) (>2.2× rendered width)", widthDp))
        }
    }

    private fun a11ySeoFindings(r: DeepHealthReport): List<Finding> = buildList {
        if (r.lowContrastCount > 0) {
            add(Finding("a11y-contrast", Score.DIM_COLOUR, Severity.WARN,
                "${r.lowContrastCount} element(s) below WCAG AA contrast"))
        }
        if (r.missingFormLabels > 0) {
            add(Finding("a11y-form-labels", Score.DIM_STATE, Severity.WARN,
                "${r.missingFormLabels} form field(s) missing associated label"))
        }
        if (r.headingSkips > 0) {
            add(Finding("a11y-heading-skip", Score.DIM_TYPOGRAPHY, Severity.INFO,
                "${r.headingSkips} skipped heading level(s) (e.g. H1→H3)"))
        }
        if (r.stickyHeaderPct >= STICKY_WARN_PCT) {
            add(Finding("layout-sticky-heavy", Score.DIM_SPACING, Severity.WARN,
                "Sticky/fixed header covers ${r.stickyHeaderPct}% of viewport height"))
        }
        if (!r.metaDescription) {
            add(Finding("seo-meta-desc", Score.DIM_CONSISTENCY, Severity.INFO,
                "Missing <meta name=\"description\">"))
        }
        if (r.lang.isBlank()) {
            add(Finding("a11y-missing-lang", Score.DIM_CONSISTENCY, Severity.INFO,
                "Missing lang attribute on <html>"))
        }
    }

    private fun perfFindings(r: DeepHealthReport): List<Finding> = buildList {
        if (r.lcpMs > SLOW_LCP_MS) {
            add(Finding("perf-lcp-slow", Score.DIM_MOTION, Severity.WARN,
                "Slow LCP proxy: ${r.lcpMs} ms (target ≤ $SLOW_LCP_MS ms)"))
        }
        if (r.cls > HIGH_CLS) {
            add(Finding("perf-cls-shift", Score.DIM_SPACING, Severity.WARN,
                "Layout shift CLS ${r.cls} (target ≤ $HIGH_CLS)"))
        }
        if (r.domNodes > DOM_WARN_NODES) {
            add(Finding("perf-dom-large", Score.DIM_MOTION, Severity.INFO,
                "Large DOM: ${r.domNodes} nodes (> $DOM_WARN_NODES)"))
        }
    }

    /** Computed CSS snapshot for a validated safe CSS selector. */
    fun jsCssInspect(selector: String): String = """
        (function(){
          try {
            var el = document.querySelector('$selector');
            if (!el) return 'not found';
            var cs = getComputedStyle(el), r = el.getBoundingClientRect();
            return [
              el.tagName.toLowerCase() + ' (' + Math.round(r.width) + 'x' + Math.round(r.height) + 'px)',
              'display: ' + cs.display + ' · position: ' + cs.position + ' · z: ' + cs.zIndex,
              'font: ' + cs.fontSize + ' ' + cs.fontFamily.slice(0, 40),
              'color: ' + cs.color + ' · bg: ' + cs.backgroundColor,
              'transform: ' + cs.transform + ' · anim: ' + cs.animationName
            ].join('\n');
          } catch (e) { return 'invalid selector'; }
        })()
    """.trimIndent()

    /** Scroll safe selector into view and return its viewport bounding box + viewport size JSON. */
    fun jsScrollAndRect(selector: String): String = """
        (function(){
          try {
            var el = document.querySelector('$selector');
            if (!el) return '';
            el.scrollIntoView({block:'center', inline:'nearest'});
            var r = el.getBoundingClientRect();
            return JSON.stringify({
              x:r.left, y:r.top, w:r.width, h:r.height,
              iw:window.innerWidth || 0, ih:window.innerHeight || 0
            });
          } catch (e) { return ''; }
        })()
    """.trimIndent()

    val JS_HEADINGS: String = """
        (function(){
          var hs = document.querySelectorAll('h1,h2,h3,h4,h5,h6'), out = [];
          for (var i = 0; i < hs.length && i < 40; i++) {
            out.push(hs[i].tagName + ': ' + (hs[i].textContent || '').trim().replace(/\s+/g,' ').slice(0, 60));
          }
          return out.length ? out.join('\n') : 'No headings found.';
        })()
    """.trimIndent()

    val JS_IMAGES: String = """
        (function(){
          var imgs = document.querySelectorAll('img'), out = [];
          for (var i = 0; i < imgs.length && i < 30; i++) {
            var im = imgs[i], r = im.getBoundingClientRect();
            var st = (im.complete && im.naturalWidth === 0) ? 'BROKEN' : (im.hasAttribute('alt') ? 'ok' : 'no-alt');
            out.push('[' + st + '] ' + im.naturalWidth + 'x' + im.naturalHeight + '->' +
              Math.round(r.width) + 'x' + Math.round(r.height) + ' ' + (im.src || '').slice(0, 50));
          }
          return out.length ? out.join('\n') : 'No images found.';
        })()
    """.trimIndent()

    val JS_FORMS: String = """
        (function(){
          var els = document.querySelectorAll('input,select,textarea'), out = [];
          for (var i = 0; i < els.length && i < 30; i++) {
            var el = els[i], t = el.type || el.tagName.toLowerCase();
            var lbl = el.getAttribute('aria-label') || el.name || el.id || '(unlabelled)';
            out.push(t + ': ' + lbl);
          }
          return out.length ? out.join('\n') : 'No form controls found.';
        })()
    """.trimIndent()

    fun jsTextOf(selector: String): String = """
        (function(){
          try {
            var el = document.querySelector('$selector');
            return el ? (el.innerText || '').trim().replace(/\s+/g,' ').slice(0, 300) : 'not found';
          } catch (e) { return 'invalid selector'; }
        })()
    """.trimIndent()

    fun formatPerf(r: DeepHealthReport): String = buildString {
        appendLine("Perf: TTFB=${r.ttfbMs}ms · DCL=${r.dclMs}ms · Load=${r.loadMs}ms")
        appendLine("CWV: LCP=${r.lcpMs}ms · CLS=${r.cls} · LongTasks=${r.longTasks} · DOM=${r.domNodes}")
        val langLabel = r.lang.ifBlank { "missing" }
        append("SEO: h1=${r.h1Count} · skips=${r.headingSkips} · desc=${r.metaDescription} · lang=$langLabel")
    }
}
