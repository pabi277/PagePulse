package com.pabi277.pagepulse.audit.checks

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Parsed report from [MotionCssInspector.JS_INSPECT] — tracks 3D CSS
 * transforms, WebGL canvases, live Web Animations, compositor vs
 * layout-thrashing properties, modern CSS usage, and measured FPS.
 */
@Serializable
data class MotionReport(
    val transforms3d: Int = 0,
    val preserve3d: Int = 0,
    val perspectiveCount: Int = 0,
    val backfaceHidden: Int = 0,
    val webglCanvases: Int = 0,
    val oversizedCanvases: Int = 0,
    val activeAnimations: Int = 0,
    val compositorProps: Int = 0,
    val layoutThrashProps: Int = 0,
    val backdropFilters: Int = 0,
    val willChangeCount: Int = 0,
    val modernCssFeatures: List<String> = emptyList(),
    val samples3d: List<String> = emptyList(),
    val fps: Int? = null,
    val droppedFrames: Int? = null,
)

@Serializable
data class FpsResult(
    val fps: Int? = null,
    val dropped: Int? = null,
    val frames: Int? = null,
)

object MotionCssInspector {

    private const val LAYOUT_THRASH_WARN = 1
    private const val OVERSIZED_CANVAS_WARN = 1
    private const val BACKDROP_WARN = 4
    private const val WILL_CHANGE_WARN = 8
    private const val LOW_FPS_THRESHOLD = 45
    private const val DROPPED_FRAME_WARN = 4

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseReport(payload: String?): MotionReport? {
        if (payload.isNullOrBlank() || payload == "null") return null
        return try {
            json.decodeFromString(MotionReport.serializer(), payload)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun parseFps(payload: String?): FpsResult? {
        if (payload.isNullOrBlank() || payload == "null") return null
        return try {
            json.decodeFromString(FpsResult.serializer(), payload)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** Convert 3D/CSS/FPS metrics into stable-id findings (motion dim). */
    fun toFindings(r: MotionReport): List<Finding> = cssFindings(r) + motionFindings(r)

    private fun cssFindings(r: MotionReport): List<Finding> = buildList {
        if (r.layoutThrashProps >= LAYOUT_THRASH_WARN) {
            add(
                Finding(
                    id = "css-layout-animation",
                    dim = Score.DIM_MOTION,
                    severity = Severity.WARN,
                    message = "${r.layoutThrashProps} rule(s) animate layout properties " +
                        "(top/left/width/height/margin/padding/filter/box-shadow)",
                ),
            )
        }
        if (r.backdropFilters >= BACKDROP_WARN) {
            add(
                Finding(
                    id = "css-backdrop-heavy",
                    dim = Score.DIM_MOTION,
                    severity = Severity.INFO,
                    message = "${r.backdropFilters} backdrop-filter blur(s) detected — verify scroll smoothness",
                ),
            )
        }
        if (r.willChangeCount >= WILL_CHANGE_WARN) {
            add(
                Finding(
                    id = "css-will-change-excess",
                    dim = Score.DIM_MOTION,
                    severity = Severity.INFO,
                    message = "${r.willChangeCount} elements set will-change — excess layers raise memory use",
                ),
            )
        }
    }

    private fun motionFindings(r: MotionReport): List<Finding> = buildList {
        if (r.oversizedCanvases >= OVERSIZED_CANVAS_WARN) {
            add(
                Finding(
                    id = "motion-webgl-oversized",
                    dim = Score.DIM_MOTION,
                    severity = Severity.WARN,
                    message = "${r.oversizedCanvases} oversized canvas/WebGL surface(s) may stress phone GPUs",
                ),
            )
        }
        if (r.transforms3d > 0 || r.webglCanvases > 0) {
            add(
                Finding(
                    id = "motion-3d-detected",
                    dim = Score.DIM_MOTION,
                    severity = Severity.INFO,
                    message = "3D layer activity: ${r.transforms3d} 3D transform(s), " +
                        "${r.preserve3d} preserve-3d, ${r.webglCanvases} WebGL canvas(es)",
                ),
            )
        }
        val fps = r.fps
        if (fps != null && (fps < LOW_FPS_THRESHOLD || (r.droppedFrames ?: 0) >= DROPPED_FRAME_WARN)) {
            add(
                Finding(
                    id = "motion-fps-drop",
                    dim = Score.DIM_MOTION,
                    severity = Severity.WARN,
                    message = "Measured $fps fps on device (${r.droppedFrames ?: 0} dropped frame(s))",
                ),
            )
        }
    }

    /** Deep CSS level + 3D transform + WebGL + live Web Animations probe. */
    val JS_INSPECT: String = """
        (function(){
          var d = document, els = d.querySelectorAll('*');
          var t3d = 0, p3d = 0, persp = 0, bf = 0, blur = 0, wc = 0;
          var samples = [];
          var re3d = /matrix3d|translate3d|translateZ|rotateX|rotateY|rotateZ|scale3d/i;
          var cap = Math.min(els.length, 800);
          for (var i = 0; i < cap; i++) {
            var el = els[i], cs = getComputedStyle(el);
            if (re3d.test(cs.transform || '')) {
              t3d++;
              if (samples.length < 5) {
                var cls = (el.className && typeof el.className === 'string')
                  ? '.' + el.className.split(' ')[0] : '';
                samples.push((el.tagName + cls).slice(0, 40));
              }
            }
            if (cs.transformStyle === 'preserve-3d') p3d++;
            if (cs.perspective && cs.perspective !== 'none') persp++;
            if (cs.backfaceVisibility === 'hidden') bf++;
            if (cs.backdropFilter && cs.backdropFilter !== 'none') blur++;
            if (cs.willChange && cs.willChange !== 'auto') wc++;
          }
          var canvases = d.querySelectorAll('canvas'), wgl = 0, over = 0;
          var maxPx = window.innerWidth * window.innerHeight * 2;
          for (var c = 0; c < canvases.length; c++) {
            var cv = canvases[c];
            var px = cv.width * cv.height;
            if (px > maxPx && maxPx > 0) over++;
            var cls = (cv.className || '').toLowerCase() + ' ' + (cv.id || '').toLowerCase();
            if (/webgl|three|spline|shader|gl/.test(cls) || px >= 300 * 300) wgl++;
          }
          var activeAnims = 0;
          try { activeAnims = d.getAnimations ? d.getAnimations().length : 0; } catch (e) {}
          var comp = 0, thrash = 0, feats = {};
          var reComp = /\b(transform|opacity|clip-path)\b/;
          var reThrash = /\b(top|left|right|bottom|width|height|margin|padding|border|filter|box-shadow)\b/;
          try {
            for (var s = 0; s < d.styleSheets.length; s++) {
              var rules;
              try { rules = d.styleSheets[s].cssRules; } catch (e) { continue; }
              if (!rules) continue;
              for (var k = 0; k < rules.length; k++) {
                var ru = rules[k], txt = ru.cssText || '';
                if (txt.indexOf('display: grid') >= 0 || txt.indexOf('display:grid') >= 0) feats['grid'] = 1;
                if (txt.indexOf('subgrid') >= 0) feats['subgrid'] = 1;
                if (txt.indexOf(':has(') >= 0) feats[':has()'] = 1;
                if (txt.indexOf('@container') >= 0) feats['@container'] = 1;
                if (txt.indexOf('@supports') >= 0) feats['@supports'] = 1;
                if (txt.indexOf('--') >= 0) feats['css-vars'] = 1;
                if (ru.style) {
                  var tp = ru.style.transitionProperty || ru.style.getPropertyValue('transition-property') || '';
                  if (tp && reComp.test(tp)) comp++;
                  if (tp && reThrash.test(tp)) thrash++;
                }
              }
            }
          } catch (e) {}
          return JSON.stringify({
            transforms3d: t3d, preserve3d: p3d, perspectiveCount: persp,
            backfaceHidden: bf, webglCanvases: wgl, oversizedCanvases: over,
            activeAnimations: activeAnims, compositorProps: comp,
            layoutThrashProps: thrash, backdropFilters: blur, willChangeCount: wc,
            modernCssFeatures: Object.keys(feats), samples3d: samples
          });
        })()
    """.trimIndent()

    /** Start a short 600 ms requestAnimationFrame probe; poll result via [JS_FPS_READ]. */
    val JS_FPS_START: String = """
        (function(){
          window.__ppFps = null;
          var frames = 0, dropped = 0, last = performance.now(), start = last;
          function tick(now) {
            frames++;
            var dt = now - last;
            if (dt > 34) dropped++;
            last = now;
            if (now - start < 600) { requestAnimationFrame(tick); }
            else {
              var secs = Math.max(0.001, (now - start) / 1000);
              window.__ppFps = JSON.stringify({fps: Math.round(frames / secs), dropped: dropped, frames: frames});
            }
          }
          requestAnimationFrame(tick);
          return 'started';
        })()
    """.trimIndent()

    const val JS_FPS_READ: String = "window.__ppFps || ''"

    /** Safe read-only Manual Watch observer: logs taps, SPA route changes, errors, rejections. */
    val JS_MANUAL_OBSERVER: String = """
        (function(){
          if (window.__ppObserved) return 'already';
          window.__ppObserved = true;
          window.__ppQueue = [];
          function push(kind, msg, src, line) {
            if (window.__ppQueue.length > 120) return;
            window.__ppQueue.push({k: kind, m: String(msg || '').slice(0, 180), s: src || '', l: line || 0});
          }
          function reportNav() { push('nav', location.href, '', 0); }
          window.addEventListener('hashchange', reportNav);
          window.addEventListener('popstate', reportNav);
          if (!window.__ppNavPatched && window.history) {
            window.__ppNavPatched = true;
            ['pushState', 'replaceState'].forEach(function(fn) {
              var orig = history[fn];
              if (typeof orig === 'function') {
                history[fn] = function() {
                  var ret = orig.apply(this, arguments);
                  try { setTimeout(reportNav, 50); } catch (e) {}
                  return ret;
                };
              }
            });
          }
          document.addEventListener('click', function(ev) {
            var el = ev.target;
            if (!el) return;
            var tag = (el.tagName || '').toLowerCase();
            if (tag === 'input' || tag === 'textarea' || tag === 'select') {
              push('tap', tag + ' field', '', 0);
              return;
            }
            var raw = (el.getAttribute && el.getAttribute('aria-label')) || el.textContent || '';
            var lbl = raw.trim().replace(/\s+/g, ' ').slice(0, 50);
            push('tap', tag + (lbl ? ' "' + lbl + '"' : ''), '', 0);
          }, true);
          window.addEventListener('error', function(ev) {
            if (ev.target && ev.target !== window) {
              var u = ev.target.src || ev.target.href || '';
              if (u) push('res-err', 'failed resource: ' + u.slice(0, 100), '', 0);
              return;
            }
            push('js-err', ev.message || 'uncaught error', ev.filename || '', ev.lineno || 0);
          }, true);
          window.addEventListener('unhandledrejection', function(ev) {
            push('js-err', 'unhandled promise: ' + (ev.reason ? String(ev.reason) : 'unknown'), '', 0);
          });
          return 'ok';
        })()
    """.trimIndent()

    const val JS_DRAIN_QUEUE: String =
        "(function(){ var q = window.__ppQueue || []; window.__ppQueue = []; return JSON.stringify(q); })()"

    /** Draw bounding boxes on overflow + small (<48dp) tap targets. */
    val JS_HIGHLIGHT_ISSUES: String = """
        (function(){
          var old = document.getElementById('__pp-overlay');
          if (old) old.remove();
          var box = document.createElement('div');
          box.id = '__pp-overlay';
          box.style.cssText = 'position:fixed;inset:0;pointer-events:none;z-index:2147483646;';
          var vw = document.documentElement.clientWidth, count = 0;
          function mark(rect, color, label) {
            if (count > 40 || rect.width <= 0 || rect.height <= 0) return;
            count++;
            var d = document.createElement('div');
            d.style.cssText = 'position:fixed;border:2px solid ' + color + ';' +
              'background:' + color + '1a;box-sizing:border-box;' +
              'left:' + Math.max(0, rect.left) + 'px;top:' + Math.max(0, rect.top) + 'px;' +
              'width:' + Math.min(rect.width, vw) + 'px;height:' + rect.height + 'px;';
            var tag = document.createElement('span');
            tag.textContent = label;
            tag.style.cssText = 'position:absolute;top:0;left:0;color:#fff;' +
              'background:' + color + ';font:600 9px sans-serif;padding:1px 3px;';
            d.appendChild(tag);
            box.appendChild(d);
          }
          var els = document.querySelectorAll('a,button,[role=button],input[type=submit]');
          for (var i = 0; i < els.length && i < 200; i++) {
            var r = els[i].getBoundingClientRect();
            if (r.width > 0 && r.height > 0 && (r.width < 48 || r.height < 48)) {
              mark(r, '#f5a524', Math.round(r.width) + 'x' + Math.round(r.height));
            }
          }
          var all = document.querySelectorAll('*');
          for (var j = 0; j < all.length && j < 400; j++) {
            var er = all[j].getBoundingClientRect();
            if (er.right > vw + 2 && er.width < vw * 3) mark(er, '#e5484d', 'overflow');
          }
          document.body.appendChild(box);
          return String(count);
        })()
    """.trimIndent()

    /** Highlight a validated CSS selector on the live page. */
    fun jsHighlightSelector(selector: String): String = """
        (function(){
          var old = document.getElementById('__pp-overlay');
          if (old) old.remove();
          var matches = [];
          try { matches = document.querySelectorAll('$selector'); } catch (e) { return 'bad-selector'; }
          var box = document.createElement('div');
          box.id = '__pp-overlay';
          box.style.cssText = 'position:fixed;inset:0;pointer-events:none;z-index:2147483646;';
          for (var i = 0; i < matches.length && i < 30; i++) {
            var r = matches[i].getBoundingClientRect();
            var d = document.createElement('div');
            d.style.cssText = 'position:fixed;border:2px solid #00a99d;background:#00a99d26;box-sizing:border-box;' +
              'left:' + r.left + 'px;top:' + r.top + 'px;width:' + r.width + 'px;height:' + r.height + 'px;';
            box.appendChild(d);
          }
          document.body.appendChild(box);
          return String(matches.length);
        })()
    """.trimIndent()

    const val JS_CLEAR_HIGHLIGHTS: String =
        "(function(){ var o = document.getElementById('__pp-overlay'); if (o) o.remove(); return 'cleared'; })()"
}
