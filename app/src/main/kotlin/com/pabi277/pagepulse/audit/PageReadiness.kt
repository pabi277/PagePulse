package com.pabi277.pagepulse.audit

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Pure Kotlin page-load & render-readiness evaluation (no Android deps) so
 * slow-network, SPA hydration, font/image wait, and blank-frame detection
 * rules are unit-testable off-device.
 */
object PageReadiness {

    const val MIN_CONTENT_TEXT_LEN = 20
    const val MIN_CONTENT_ELEMENTS = 15
    const val MIN_CONTENT_SCROLL_H = 200
    const val COMPLETE_CONTENT_WAIT_MS = 8_000L
    const val INTERACTIVE_SETTLE_MS = 4_000L
    const val INTERACTIVE_HARD_WAIT_MS = 8_000L
    const val MEDIA_WAIT_CAP_MS = 6_000L
    const val FONTS_WAIT_CAP_MS = 3_000L
    const val STABLE_WAIT_CAP_MS = 5_000L
    const val SPA_LOADING_WAIT_CAP_MS = 10_000L
    const val REQUIRED_STABLE_POLLS = 2
    const val INTERACTIVE_STABLE_POLLS = 3
    const val MIN_INTERACTIVE_PROGRESS = 90
    const val BLANK_CHANNEL_TOLERANCE = 4
    const val BLANK_UNIFORM_RATIO = 0.996
    const val SAME_FRAME_RATIO = 0.985

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    data class ReadinessSnapshot(
        val rs: String = "loading",
        val textLen: Int = 0,
        val media: Int = 0,
        val pendingImgs: Int = 0,
        val fonts: String = "loaded",
        val elCount: Int = 0,
        val scrollH: Int = 0,
        val href: String = "",
        val loading: Boolean = false,
        val contentSig: String = "",
    ) {
        val hasVisibleContent: Boolean
            get() = textLen >= MIN_CONTENT_TEXT_LEN ||
                media >= 1 ||
                (elCount >= MIN_CONTENT_ELEMENTS && scrollH >= MIN_CONTENT_SCROLL_H)
    }

    enum class ReadinessVerdict(val stageLabel: String) {
        READY("Ready"),
        WAITING_DOCUMENT("Waiting for document…"),
        WAITING_CONTENT("Waiting for content…"),
        WAITING_MEDIA("Waiting for images & fonts…"),
        WAITING_STABLE("Waiting for layout to settle…"),
    }

    enum class LoadOutcome { LOADED, SLOW_LOADED, TIMED_OUT, ERROR }

    data class LoadResult(
        val outcome: LoadOutcome,
        val verdict: ReadinessVerdict,
        val blankFrame: Boolean = false,
        val elapsedMs: Long = 0L,
        val detail: String? = null,
    ) {
        val isUsable: Boolean
            get() = outcome == LoadOutcome.LOADED || outcome == LoadOutcome.SLOW_LOADED
    }

    /** Lightweight read-only JS probe describing DOM, content, media, and font readiness. */
    val JS_READINESS_STATE: String = """
        (function(){
          try {
            var d = document, b = d.body;
            var rs = d.readyState || 'loading';
            var rawText = '';
            if (b && rs !== 'loading') {
              rawText = (b.innerText || '');
              if (rawText.length > 500) rawText = rawText.slice(0, 500);
            }
            var textLen = rawText.trim().length;
            var elCount = b ? b.getElementsByTagName('*').length : 0;
            var docEl = d.documentElement;
            var scrollH = Math.max(docEl ? docEl.scrollHeight : 0, b ? b.scrollHeight : 0);
            var vh = window.innerHeight || 800;
            var media = 0, pendingImgs = 0;
            var imgs = d.querySelectorAll('img');
            for (var i = 0; i < imgs.length && i < 80; i++) {
              var im = imgs[i], r = im.getBoundingClientRect();
              if (r.width >= 24 && r.height >= 24) {
                if (im.complete && im.naturalWidth > 0) media++;
                else if (!im.complete && r.top < vh * 1.5 && r.bottom > 0) {
                  var ld = (im.getAttribute('loading') || '').toLowerCase();
                  if (ld !== 'lazy' || r.top < vh) pendingImgs++;
                }
              }
            }
            var others = d.querySelectorAll('svg,canvas,video');
            for (var j = 0; j < others.length && j < 40; j++) {
              var o = others[j].getBoundingClientRect();
              if (o.width >= 24 && o.height >= 24) media++;
            }
            var fonts = (d.fonts && d.fonts.status) ? String(d.fonts.status) : 'loaded';
            var contentRoot = d.querySelector('main,[role="main"],article') || b;
            var rawContent = (contentRoot && rs !== 'loading') ? String(contentRoot.innerText || '').trim() : '';
            var rawContentLen = rawContent.length;
            var mainText = rawContent.slice(0, 240).replace(/\s+/g, ' ');
            var headingEl = d.querySelector('main h1, main h2, h1, h2, header h1, header h2');
            var headingText = headingEl ? String(headingEl.innerText || '').trim().slice(0, 80) : '';
            var hasBusy = false;
            var busyEls = d.querySelectorAll('[aria-busy="true"], [class*="skeleton" i], [class*="shimmer" i]');
            for (var m = 0; m < busyEls.length && m < 16; m++) {
              var br = busyEls[m].getBoundingClientRect();
              if (br.width >= 16 && br.height >= 12) { hasBusy = true; break; }
            }
            var hasVisibleSpinner = false;
            if (rawContentLen <= 220) {
              var sp = d.querySelectorAll('[class*="spinner" i], [role="progressbar"]');
              for (var k = 0; k < sp.length && k < 12; k++) {
                var sr = sp[k].getBoundingClientRect();
                if (sr.width >= 12 && sr.height >= 12) { hasVisibleSpinner = true; break; }
              }
            }
            var loadRe = new RegExp(
              '^(loading|fetching|please wait|initializing|preparing|hydrating)\\b' +
              '|\\bloading\\b.{0,40}(\\.{3}|…)', 'i'
            );
            var hasLoadingText = rawContentLen <= 200 && loadRe.test(mainText);
            var isLoading = rawContentLen <= 320 && (hasBusy || hasVisibleSpinner || hasLoadingText);
            var contentSig = (headingText + '|' + mainText.slice(0, 100)).slice(0, 140);
            return JSON.stringify({
              rs: rs,
              textLen: textLen,
              media: media,
              pendingImgs: pendingImgs,
              fonts: fonts,
              elCount: elCount,
              scrollH: Math.round(scrollH),
              href: String(location.href || '').slice(0, 200),
              loading: isLoading,
              contentSig: contentSig
            });
          } catch (e) {
            return '';
          }
        })()
    """.trimIndent()

    fun parseSnapshot(raw: String?): ReadinessSnapshot? {
        if (raw.isNullOrBlank()) return null
        return try {
            json.decodeFromString<ReadinessSnapshot>(raw)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** True when two consecutive snapshots match closely enough to consider hydration settled. */
    fun isStableStep(prev: ReadinessSnapshot?, curr: ReadinessSnapshot): Boolean {
        prev ?: return false
        val structureSame = prev.elCount == curr.elCount && prev.textLen == curr.textLen
        val contentSame = prev.media == curr.media && prev.contentSig == curr.contentSig
        return structureSame && contentSame
    }

    /** Evaluate whether a page is ready to audit/screenshot on a slow network or SPA. */
    fun evaluate(
        snap: ReadinessSnapshot,
        webProgress: Int,
        stablePolls: Int,
        sinceWaitStartMs: Long,
    ): ReadinessVerdict = when (snap.rs) {
        "loading" -> ReadinessVerdict.WAITING_DOCUMENT
        "interactive" -> evaluateInteractive(snap, webProgress, stablePolls, sinceWaitStartMs)
        else -> evaluateComplete(snap, stablePolls, sinceWaitStartMs)
    }

    private fun evaluateInteractive(
        snap: ReadinessSnapshot,
        webProgress: Int,
        stablePolls: Int,
        sinceWaitStartMs: Long,
    ): ReadinessVerdict {
        if (!snap.hasVisibleContent) return ReadinessVerdict.WAITING_CONTENT
        if (snap.loading && sinceWaitStartMs < SPA_LOADING_WAIT_CAP_MS) return ReadinessVerdict.WAITING_CONTENT
        val mediaDone = snap.pendingImgs == 0 || sinceWaitStartMs >= MEDIA_WAIT_CAP_MS
        val fontsDone = snap.fonts != "loading" || sinceWaitStartMs >= FONTS_WAIT_CAP_MS
        val progressReady = webProgress >= MIN_INTERACTIVE_PROGRESS &&
            stablePolls >= INTERACTIVE_STABLE_POLLS &&
            sinceWaitStartMs >= INTERACTIVE_SETTLE_MS
        val hardReady = sinceWaitStartMs >= INTERACTIVE_HARD_WAIT_MS
        val assetsDone = mediaDone && fontsDone
        val timeReady = progressReady || hardReady
        return if (assetsDone && timeReady) {
            ReadinessVerdict.READY
        } else {
            ReadinessVerdict.WAITING_DOCUMENT
        }
    }

    private fun evaluateComplete(
        snap: ReadinessSnapshot,
        stablePolls: Int,
        sinceWaitStartMs: Long,
    ): ReadinessVerdict = when {
        !snap.hasVisibleContent && sinceWaitStartMs < COMPLETE_CONTENT_WAIT_MS -> ReadinessVerdict.WAITING_CONTENT
        snap.loading && sinceWaitStartMs < SPA_LOADING_WAIT_CAP_MS -> ReadinessVerdict.WAITING_CONTENT
        snap.pendingImgs > 0 && sinceWaitStartMs < MEDIA_WAIT_CAP_MS -> ReadinessVerdict.WAITING_MEDIA
        snap.fonts == "loading" && sinceWaitStartMs < FONTS_WAIT_CAP_MS -> ReadinessVerdict.WAITING_MEDIA
        stablePolls < REQUIRED_STABLE_POLLS && sinceWaitStartMs < STABLE_WAIT_CAP_MS -> ReadinessVerdict.WAITING_STABLE
        else -> ReadinessVerdict.READY
    }

    /** True when sampled ARGB pixels are virtually all one solid/blank color (e.g. white page). */
    fun isUniformSamples(argbSamples: IntArray): Boolean {
        if (argbSamples.isEmpty()) return true
        val ref = argbSamples[0]
        var matching = 0
        for (px in argbSamples) {
            if (colorsClose(px, ref)) matching += 1
        }
        return matching.toDouble() / argbSamples.size.toDouble() >= BLANK_UNIFORM_RATIO
    }

    /** True when two equally sized sample grids represent virtually the same rendered frame. */
    fun isSameFrameSamples(prev: IntArray?, curr: IntArray): Boolean {
        if (prev == null || prev.isEmpty() || prev.size != curr.size) return false
        var matching = 0
        for (i in curr.indices) {
            if (colorsClose(prev[i], curr[i])) matching += 1
        }
        return matching.toDouble() / curr.size.toDouble() >= SAME_FRAME_RATIO
    }

    private fun colorsClose(a: Int, b: Int): Boolean {
        val dr = kotlin.math.abs(((a ushr RED_SHIFT) and BYTE_MASK) - ((b ushr RED_SHIFT) and BYTE_MASK))
        val dg = kotlin.math.abs(((a ushr GREEN_SHIFT) and BYTE_MASK) - ((b ushr GREEN_SHIFT) and BYTE_MASK))
        val db = kotlin.math.abs((a and BYTE_MASK) - (b and BYTE_MASK))
        return maxOf(dr, dg, db) <= BLANK_CHANNEL_TOLERANCE
    }

    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8
    private const val BYTE_MASK = 0xFF
}
