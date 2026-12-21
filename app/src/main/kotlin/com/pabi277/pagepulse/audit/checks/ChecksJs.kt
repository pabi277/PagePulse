package com.pabi277.pagepulse.audit.checks

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Parsed payload of [ChecksJs.FULL] (tolerant: every field optional). */
@Serializable
data class ChecksPayload(
    val viewport: ViewportInfo? = null,
    val overflow: OverflowInfo? = null,
    val tap: TapInfo? = null,
    val motion: MotionInfo? = null,
    val a11y: A11yInfo? = null,
    val contrast: ContrastInfo? = null,
    val hygiene: HygieneInfo? = null,
    val focusRule: Boolean? = null,
    val clippedText: Int? = null,
)

@Serializable data class ViewportInfo(val hasMeta: Boolean? = null, val content: String? = null)
@Serializable data class OverflowInfo(val scrollW: Int? = null, val clientW: Int? = null, val over: Boolean? = null)
@Serializable data class TapInfo(val count: Int? = null, val small: Int? = null, val sample: List<String> = emptyList())
@Serializable data class MotionInfo(
    val transCount: Int? = null,
    val transitionAll: Int? = null,
    val keyframeBlocks: Int? = null,
    val crossOriginSheets: Int? = null,
    val reducedMotionRule: Boolean? = null,
    val transitions: List<TransitionEntry> = emptyList(),
)
@Serializable data class TransitionEntry(val sel: String? = null, val prop: String? = null, val dur: String? = null)
@Serializable data class A11yInfo(
    val imgs: Int? = null,
    val noAlt: Int? = null,
    val lang: String? = null,
    val h1: Int? = null,
    val landmarks: Landmarks? = null,
)
@Serializable data class Landmarks(val main: Boolean? = null, val nav: Boolean? = null)
@Serializable data class ContrastInfo(val checked: Int? = null, val low: Int? = null)
@Serializable data class HygieneInfo(val title: String? = null, val metaDesc: Boolean? = null)

/**
 * The injected audit script (starter scope: layout/viewport/tap targets,
 * motion inventory incl. banned `transition: all`, a11y alt/lang/contrast/
 * headings/landmarks, hygiene title/meta, focus rule, text clipping).
 * Runs in the page at the audited width; returns a JSON string.
 */
object ChecksJs {

    /** Small-tap-target count above which the finding escalates to ERROR. */
    private const val TAP_ERROR_THRESHOLD = 5

    val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(payload: String?): ChecksPayload? {
        if (payload.isNullOrBlank() || payload == "null") return null
        return try {
            json.decodeFromString(ChecksPayload.serializer(), payload)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** Convert a parsed payload at one width into stable-id findings. */
    fun toFindings(p: ChecksPayload, widthDp: Int): List<Finding> =
        layoutFindings(p, widthDp) +
            motionFindings(p.motion) +
            a11yFindings(p.a11y) +
            colourFindings(p.contrast) +
            stateFindings(p)

    private fun List<Finding>.add(
        id: String, dim: String, sev: Severity, msg: String, width: Int? = null,
    ): List<Finding> = this + Finding(id, dim, sev, msg, width)

    private fun layoutFindings(p: ChecksPayload, widthDp: Int): List<Finding> {
        var out = emptyList<Finding>()
        p.viewport?.let {
            out = if (it.hasMeta != true) {
                out.add("viewport-meta", "spacing", Severity.ERROR,
                    "No viewport meta tag — mobile layout uncontrolled", widthDp)
            } else if (it.content?.contains("width=device-width") != true) {
                out.add("viewport-meta", "spacing", Severity.WARN,
                    "Viewport meta lacks width=device-width", widthDp)
            } else {
                out
            }
        }
        p.overflow?.let {
            if (it.over == true) {
                out = out.add(
                    "overflow-$widthDp", "spacing", Severity.ERROR,
                    "Horizontal overflow at ${widthDp}dp (${it.scrollW}px content vs ${it.clientW}px viewport)",
                    widthDp,
                )
            }
        }
        p.tap?.let {
            val small = it.small ?: 0
            if (small > 0) {
                out = out.add(
                    "tap-small-$widthDp", "spacing",
                    if (small > TAP_ERROR_THRESHOLD) Severity.ERROR else Severity.WARN,
                    "$small of ${it.count ?: 0} tap targets under 48dp" +
                        if (it.sample.isNotEmpty()) " (e.g. ${it.sample.joinToString(", ")})" else "",
                    widthDp,
                )
            }
        }
        val clipped = p.clippedText ?: 0
        if (clipped > 0) {
            out = out.add(
                "type-clipped", "typography", Severity.WARN,
                "$clipped text element(s) clip their content (scrollWidth exceeds clientWidth)",
                widthDp,
            )
        }
        return out
    }

    private fun motionFindings(m: MotionInfo?): List<Finding> {
        if (m == null) return emptyList()
        var out = emptyList<Finding>()
        val all = m.transitionAll ?: 0
        if (all > 0) {
            out = out.add(
                "motion-transition-all", "motion", Severity.ERROR,
                "$all rule(s) use banned `transition: all` (animates layout properties)",
            )
        }
        if ((m.transCount ?: 0) > 0 && m.reducedMotionRule != true) {
            out = out.add(
                "motion-no-reduced", "motion", Severity.WARN,
                "${m.transCount} transitions present but no prefers-reduced-motion stylesheet rule",
            )
        }
        if ((m.crossOriginSheets ?: 0) > 0) {
            out = out.add(
                "motion-cross-origin", "motion", Severity.INFO,
                "${m.crossOriginSheets} cross-origin stylesheet(s) could not be inspected",
            )
        }
        return out
    }

    private fun a11yFindings(a: A11yInfo?): List<Finding> {
        if (a == null) return emptyList()
        var out = emptyList<Finding>()
        val noAlt = a.noAlt ?: 0
        if (noAlt > 0) {
            out = out.add("a11y-img-alt", "consistency", Severity.WARN,
                "$noAlt of ${a.imgs ?: 0} images missing alt text")
        }
        if (a.lang.isNullOrBlank()) {
            out = out.add("a11y-lang", "consistency", Severity.WARN,
                "html element has no lang attribute")
        }
        val h1 = a.h1 ?: 0
        if (h1 != 1) {
            out = out.add(
                "a11y-h1", "consistency",
                if (h1 == 0) Severity.WARN else Severity.INFO,
                if (h1 == 0) "No h1 heading on the page" else "$h1 h1 headings (expected exactly 1)",
            )
        }
        if (a.landmarks?.main == false) {
            out = out.add("a11y-landmark-main", "consistency", Severity.INFO,
                "No main landmark (main/[role=main])")
        }
        return out
    }

    private fun colourFindings(c: ContrastInfo?): List<Finding> {
        val low = c?.low ?: 0
        val checked = c?.checked ?: 0
        if (low <= 0 || checked == 0) return emptyList()
        return listOf(
            Finding(
                id = "a11y-contrast", dim = "colour",
                severity = if (low > 3) Severity.ERROR else Severity.WARN,
                message = "$low of $checked sampled text pairs below WCAG AA contrast",
            ),
        )
    }

    private fun stateFindings(p: ChecksPayload): List<Finding> {
        var out = emptyList<Finding>()
        val h = p.hygiene
        if (h != null) {
            // An ABSENT section means unknown, not broken — only a present
            // section with missing values yields findings.
            if (h.title.isNullOrBlank()) {
                out = out.add("hygiene-title", "state", Severity.WARN, "Page has no title")
            }
            if (h.metaDesc != true) {
                out = out.add("hygiene-meta-desc", "state", Severity.INFO, "No meta description")
            }
        }
        if (p.focusRule == false) {
            out = out.add("state-focus-style", "state", Severity.WARN,
                "No :focus style rule found in stylesheets")
        }
        return out
    }

    /** The full injected script (kept as one evaluate for atomicity). */
    val FULL: String = """
        (function(){
          var r = {};
          var d = document, de = d.documentElement;
          var vm = d.querySelector('meta[name=viewport]');
          r.viewport = {hasMeta: !!vm, content: vm ? vm.content : ''};
          r.overflow = {scrollW: de.scrollWidth, clientW: de.clientWidth,
                        over: de.scrollWidth > de.clientWidth + 1};
          var els = d.querySelectorAll('a,button,[role=button],input[type=submit],input[type=button],select,textarea');
          var small = 0, sample = [];
          for (var i = 0; i < els.length && i < 400; i++) {
            var el = els[i];
            var ecs = getComputedStyle(el);
            if (ecs.display === 'none' || ecs.visibility === 'hidden' || parseFloat(ecs.opacity) === 0) continue;
            if (el.getAttribute('aria-hidden') === 'true') continue;
            if (ecs.clip === 'rect(0px, 0px, 0px, 0px)' || (ecs.clipPath || '').indexOf('inset(50%)') >= 0) continue;
            var b = el.getBoundingClientRect();
            var offscreen = b.right <= 0 || b.bottom <= 0 || b.left < -100 || b.top < -100;
            if (!offscreen && b.width > 2 && b.height > 2 && (b.width < 48 || b.height < 48)) {
              small++;
              if (sample.length < 5) {
                sample.push((el.tagName + '.' + String(el.className || '')).slice(0, 60));
              }
            }
          }
          r.tap = {count: els.length, small: small, sample: sample};
          var trans = [], keys = 0, allCount = 0, crossOrigin = 0;
          try {
            var ss = d.styleSheets;
            for (var s = 0; s < ss.length; s++) {
              var rules;
              try { rules = ss[s].cssRules; } catch (e) { crossOrigin++; continue; }
              if (!rules) continue;
              for (var k = 0; k < rules.length; k++) {
                var ru = rules[k];
                if (ru.type === 7) keys++;
                if (ru.style) {
                  var td = ru.style.transitionDuration || ru.style.getPropertyValue('transition-duration');
                  var tp = ru.style.transitionProperty || ru.style.getPropertyValue('transition-property');
                  if (td || tp) {
                    trans.push({sel: (ru.selectorText || '').slice(0, 50),
                                prop: (tp || '').slice(0, 60), dur: (td || '').slice(0, 30)});
                    if ((tp || '').indexOf('all') >= 0) allCount++;
                  }
                }
              }
            }
          } catch (e) {}
          var hasRm = false;
          try {
            for (var s2 = 0; s2 < d.styleSheets.length; s2++) {
              var r2;
              try { r2 = d.styleSheets[s2].cssRules; } catch (e) { continue; }
              if (!r2) continue;
              for (var q = 0; q < r2.length; q++) {
                if (r2[q].media && String(r2[q].media).indexOf('reduced-motion') >= 0) hasRm = true;
              }
            }
          } catch (e) {}
          r.motion = {transCount: trans.length, transitionAll: allCount,
                      keyframeBlocks: keys, crossOriginSheets: crossOrigin,
                      reducedMotionRule: hasRm, transitions: trans.slice(0, 30)};
          var imgs = d.querySelectorAll('img'), noAlt = 0;
          for (var m = 0; m < imgs.length; m++) {
            if (!imgs[m].hasAttribute('alt')) noAlt++;
          }
          var lmMain = !!d.querySelector('main,[role=main]');
          var lmNav = !!d.querySelector('nav,[role=navigation]');
          r.a11y = {imgs: imgs.length, noAlt: noAlt,
                    lang: de.getAttribute('lang') || '',
                    h1: d.querySelectorAll('h1').length,
                    landmarks: {main: lmMain, nav: lmNav}};
          function parseRgba(c) {
            var m2 = String(c).match(/rgba?\(\s*([\d.]+)[,\s]+([\d.]+)[,\s]+([\d.]+)(?:[,\/\s]+([\d.]+))?\s*\)/i);
            if (!m2) return null;
            var alpha = m2[4] === undefined ? 1 : parseFloat(m2[4]);
            if (isNaN(alpha)) alpha = 1;
            return [parseFloat(m2[1]), parseFloat(m2[2]), parseFloat(m2[3]), alpha];
          }
          function blend(fg, bg) {
            var a = fg[3], inv = 1 - a;
            return [fg[0] * a + bg[0] * inv, fg[1] * a + bg[1] * inv, fg[2] * a + bg[2] * inv, 1];
          }
          function lum(rgb) {
            var a = [rgb[0], rgb[1], rgb[2]].map(function(x){
              var v = x / 255;
              return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
            });
            return 0.2126 * a[0] + 0.7152 * a[1] + 0.0722 * a[2];
          }
          function effectiveBg(el) {
            var layers = [], cur = el, guard = 0;
            while (cur && cur !== d && guard++ < 40) {
              var bg = parseRgba(getComputedStyle(cur).backgroundColor);
              if (bg && bg[3] > 0) {
                layers.push(bg);
                if (bg[3] >= 0.99) break;
              }
              cur = cur.parentElement || (cur.getRootNode && cur.getRootNode().host) || null;
            }
            var acc = [255, 255, 255, 1];
            for (var li = layers.length - 1; li >= 0; li--) acc = blend(layers[li], acc);
            return acc;
          }
          var low = 0, checked = 0;
          try {
            var walker = d.createTreeWalker(d.body || de, NodeFilter.SHOW_TEXT);
            var n;
            while ((n = walker.nextNode()) && checked < 40) {
              var t = n.textContent.trim();
              if (t.length < 3) continue;
              var p = n.parentElement;
              if (!p) continue;
              var cs = getComputedStyle(p);
              if (cs.visibility === 'hidden' || cs.display === 'none' || parseFloat(cs.opacity) === 0) continue;
              var rawFg = parseRgba(cs.color);
              if (!rawFg || rawFg[3] === 0) continue;
              var bgRgb = effectiveBg(p);
              var fgRgb = rawFg[3] < 0.99 ? blend(rawFg, bgRgb) : rawFg;
              var fg = lum(fgRgb), bg = lum(bgRgb);
              checked++;
              var ratio = (Math.max(fg, bg) + 0.05) / (Math.min(fg, bg) + 0.05);
              var size = parseFloat(cs.fontSize);
              var bold = parseInt(cs.fontWeight, 10) >= 700;
              var need = (size >= 24 || (size >= 18.66 && bold)) ? 3 : 4.5;
              if (ratio < need) low++;
            }
          } catch (e) {}
          r.contrast = {checked: checked, low: low};
          r.hygiene = {title: (d.title || '').slice(0, 120),
                       metaDesc: !!d.querySelector('meta[name=description]')};
          var focusRule = false;
          try {
            for (var s3 = 0; s3 < d.styleSheets.length; s3++) {
              var r3;
              try { r3 = d.styleSheets[s3].cssRules; } catch (e) { continue; }
              if (!r3) continue;
              for (var f = 0; f < r3.length; f++) {
                if ((r3[f].cssText || '').indexOf(':focus') >= 0) focusRule = true;
              }
            }
          } catch (e) {}
          r.focusRule = focusRule;
          var clipped = 0, all = d.querySelectorAll('*');
          for (var c2 = 0; c2 < all.length && c2 < 1500; c2++) {
            var e2 = all[c2];
            if (e2.children.length === 0 && e2.clientWidth > 0 &&
                e2.scrollWidth > e2.clientWidth + 2) clipped++;
          }
          r.clippedText = clipped;
          return JSON.stringify(r);
        })()
    """.trimIndent()

    /** textZoom=200 overflow probe (Tier-1: 200% text pass). */
    val TEXT_ZOOM_OVERFLOW: String = """
        (function(){
          var de = document.documentElement;
          return JSON.stringify({over: de.scrollWidth > de.clientWidth + 1,
                                 scrollW: de.scrollWidth, clientW: de.clientWidth});
        })()
    """.trimIndent()
}
