package com.pabi277.pagepulse.audit.capture

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.webkit.WebView
import androidx.core.graphics.createBitmap
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Hardware-accelerated WebView screenshot helper.
 *
 * Uses [PixelCopy] on API 26+ clipped strictly to the Compose stage bounds and
 * transformed WebView window bounds so scaled desktop previews (430–1280dp+)
 * never leak PagePulse's top bar, bottom sheet, or backdrop. Also supports
 * delta-sliced full-page stitching that hides fixed/sticky bars across seams.
 */
@Suppress("TooManyFunctions")
object WebViewCapture {

    const val DEFAULT_AUDIT_MAX_SCROLLS = 4
    const val DESKTOP_MAX_SCROLLS = 2
    const val MAX_TERMINAL_BANDS = 8

    private const val PNG_QUALITY = 100
    private const val VISUAL_WAIT_MS = 600L
    private const val PIXEL_COPY_WAIT_MS = 900L
    private const val SCROLL_SETTLE_MS = 220L
    private const val MAX_STITCH_BYTES = 16L * 1024L * 1024L
    private const val MAX_STITCH_WIDTH_PX = 720
    private const val BYTES_PER_PIXEL = 4L
    private const val MIN_DIM = 1
    private const val MAX_ELEMENT_DIM = 2048
    private const val SCROLL_END_TOLERANCE_PX = 16
    private const val SCROLL_DONE_GAP_PX = 4
    private const val METRIC_PARTS = 3
    private const val FALLBACK_VIEW_H = 800
    private const val BLANK_GRID_COLS = 32
    private const val BLANK_GRID_ROWS = 24
    private const val BLANK_MARGIN_FRAC = 0.04f
    private const val PAINT_RETRY_MS = 350L
    private const val PAINT_MAX_RETRIES = 8
    private const val STALE_FRAME_RETRY_MS = 250L
    private const val STALE_FRAME_MAX_RETRIES = 5

    /** Live window-space bounds published by Compose `PersistentWebViewStage`. */
    @Volatile var stageWindowBounds: Rect? = null

    /** Live transformed window-space bounds published by Compose `AndroidView`. */
    @Volatile var webViewWindowBounds: Rect? = null

    data class CaptureResult(
        val ok: Boolean,
        val file: File? = null,
        val widthPx: Int = 0,
        val heightPx: Int = 0,
        val method: String = "none",
        val error: String? = null,
        val isBlank: Boolean = false,
    )

    private data class PageMetrics(val scrollH: Int, val innerH: Int, val scrollY: Int)

    private data class StitchContext(
        val canvas: Canvas,
        val outW: Int,
        val outScale: Float,
        val pxPerCss: Float,
        val targetTotalPxH: Int,
        val innerH: Int,
        val maxScrollY: Int,
    )

    /** Wait for WebView compositor visual state callback before sampling pixels. */
    suspend fun awaitVisualReady(wv: WebView, timeoutMs: Long = VISUAL_WAIT_MS) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine<Unit> { cont ->
                    wv.postVisualStateCallback(
                        System.nanoTime(),
                        object : WebView.VisualStateCallback() {
                            override fun onComplete(requestId: Long) {
                                if (cont.isActive) cont.resume(Unit)
                            }
                        },
                    )
                }
            }
        } else {
            delay(SCROLL_SETTLE_MS)
        }
    }

    /** True when a captured frame is virtually all one solid color (blank/white unloaded page). */
    fun isLikelyBlankBitmap(bmp: Bitmap): Boolean {
        if (bmp.width < MIN_DIM || bmp.height < MIN_DIM) return true
        return com.pabi277.pagepulse.audit.PageReadiness.isUniformSamples(sampleGrid(bmp))
    }

    private fun sampleGrid(bmp: Bitmap): IntArray {
        val startX = (bmp.width * BLANK_MARGIN_FRAC).roundToInt().coerceIn(0, bmp.width - 1)
        val endX = (bmp.width * (1f - BLANK_MARGIN_FRAC)).roundToInt().coerceIn(startX, bmp.width - 1)
        val startY = (bmp.height * BLANK_MARGIN_FRAC).roundToInt().coerceIn(0, bmp.height - 1)
        val endY = (bmp.height * (1f - BLANK_MARGIN_FRAC)).roundToInt().coerceIn(startY, bmp.height - 1)
        val spanX = (endX - startX).coerceAtLeast(1)
        val spanY = (endY - startY).coerceAtLeast(1)
        val samples = IntArray(BLANK_GRID_COLS * BLANK_GRID_ROWS)
        var idx = 0
        for (row in 0 until BLANK_GRID_ROWS) {
            val y = startY + (row * spanY) / (BLANK_GRID_ROWS - 1)
            for (col in 0 until BLANK_GRID_COLS) {
                val x = startX + (col * spanX) / (BLANK_GRID_COLS - 1)
                samples[idx++] = bmp.getPixel(x, y)
            }
        }
        return samples
    }

    /** Grab a non-blank frame, retrying briefly while WebView compositor finishes painting. */
    private suspend fun grabPaintedBitmap(
        wv: WebView,
        retryWhenBlank: Boolean,
    ): Triple<Bitmap, String, Boolean>? {
        val attempts = if (retryWhenBlank) PAINT_MAX_RETRIES else 1
        var lastBmp: Bitmap? = null
        var lastMethod = "none"
        var attempt = 0
        while (attempt < attempts) {
            awaitVisualReady(wv)
            val pair = grabVisibleBitmap(wv)
            if (pair != null) {
                val (bmp, method) = pair
                val blank = isLikelyBlankBitmap(bmp)
                if (!retryWhenBlank || !blank) {
                    lastBmp?.recycle()
                    return Triple(bmp, method, blank)
                }
                lastBmp?.recycle()
                lastBmp = bmp
                lastMethod = method
            }
            attempt += 1
            if (attempt < attempts) delay(PAINT_RETRY_MS)
        }
        return lastBmp?.let { Triple(it, lastMethod, true) }
    }

    /** Check whether the current visible WebView frame has painted non-blank pixels. */
    suspend fun isCurrentFrameBlank(wv: WebView): Boolean {
        if (wv.width < MIN_DIM || wv.height < MIN_DIM) return true
        awaitVisualReady(wv)
        val (bmp, _) = grabVisibleBitmap(wv) ?: return true
        val blank = isLikelyBlankBitmap(bmp)
        bmp.recycle()
        return blank
    }

    /** Capture the exact visible viewport to [outFile]. Rejects blank/white frames when [retryWhenBlank] is true. */
    suspend fun captureViewport(
        wv: WebView,
        outFile: File,
        retryWhenBlank: Boolean = true,
    ): CaptureResult {
        if (wv.width < MIN_DIM || wv.height < MIN_DIM) {
            return CaptureResult(ok = false, error = "WebView viewport is zero-sized")
        }
        val (bmp, method, isBlank) = grabPaintedBitmap(wv, retryWhenBlank)
            ?: return CaptureResult(ok = false, error = "Could not capture WebView frame")
        if (retryWhenBlank && isBlank) {
            bmp.recycle()
            return CaptureResult(
                ok = false,
                method = method,
                isBlank = true,
                error = "Page is still blank/white (not finished rendering)",
            )
        }
        return writePng(bmp, outFile, method, isBlank = isBlank)
    }

    /**
     * Scroll-and-stitch full-page capture capped to [maxBands] viewports (default
     * [DEFAULT_AUDIT_MAX_SCROLLS]) using exact `window.scrollY` delta slicing so
     * bands never overlap and fixed/sticky headers or nav bars never repeat.
     */
    suspend fun captureFullPage(
        wv: WebView,
        outFile: File,
        pageCssHeight: Int,
        cssViewportHeight: Int,
        maxBands: Int = DEFAULT_AUDIT_MAX_SCROLLS,
    ): CaptureResult {
        if (wv.width < MIN_DIM || wv.height < MIN_DIM) {
            return CaptureResult(ok = false, error = "WebView viewport is zero-sized")
        }
        val metrics = readPageMetrics(wv, pageCssHeight, cssViewportHeight)
        val maxScrollY = (metrics.scrollH - metrics.innerH).coerceAtLeast(0)
        val safeBands = maxBands.coerceIn(1, MAX_TERMINAL_BANDS)
        if (maxScrollY <= SCROLL_END_TOLERANCE_PX || safeBands == 1) {
            return captureViewport(wv, outFile)
        }
        val bandCount = ceil(metrics.scrollH.toDouble() / metrics.innerH).toInt().coerceIn(2, safeBands)
        val prevVScroll = wv.isVerticalScrollBarEnabled
        val prevHScroll = wv.isHorizontalScrollBarEnabled
        wv.isVerticalScrollBarEnabled = false
        wv.isHorizontalScrollBarEnabled = false
        return try {
            stitchFullPage(wv, outFile, metrics, bandCount, maxScrollY)
        } finally {
            evalVoid(wv, JS_RESTORE_FIXED)
            evalVoid(wv, jsScrollInstant(metrics.scrollY))
            wv.isVerticalScrollBarEnabled = prevVScroll
            wv.isHorizontalScrollBarEnabled = prevHScroll
        }
    }

    private suspend fun stitchFullPage(
        wv: WebView,
        outFile: File,
        metrics: PageMetrics,
        bandCount: Int,
        maxScrollY: Int,
    ): CaptureResult {
        evalVoid(wv, jsScrollInstant(0))
        evalVoid(wv, jsHideFixed(bottomOnly = true))
        delay(SCROLL_SETTLE_MS)
        val (firstBmp, method, isBlank) = grabPaintedBitmap(wv, retryWhenBlank = true)
            ?: return CaptureResult(ok = false, error = "Could not capture WebView frame")
        if (isBlank) {
            firstBmp.recycle()
            return CaptureResult(
                ok = false,
                method = method,
                isBlank = true,
                error = "Page is still blank/white (not finished rendering)",
            )
        }
        val outW = min(firstBmp.width, MAX_STITCH_WIDTH_PX).coerceAtLeast(MIN_DIM)
        val outScale = outW.toFloat() / firstBmp.width.coerceAtLeast(MIN_DIM)
        val pxPerCss = firstBmp.height.toFloat() / metrics.innerH.coerceAtLeast(MIN_DIM)
        val bandOutH = (firstBmp.height * outScale).roundToInt().coerceAtLeast(MIN_DIM)
        val maxTotalPxH = (MAX_STITCH_BYTES / (outW.toLong() * BYTES_PER_PIXEL))
            .toInt()
            .coerceAtLeast(bandOutH)
        val targetCssH = min(metrics.scrollH, bandCount * metrics.innerH)
        val targetTotalPxH = (targetCssH * pxPerCss * outScale).roundToInt().coerceIn(bandOutH, maxTotalPxH)
        val stitched = createBitmap(outW, targetTotalPxH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(stitched)
        val firstSamples = sampleGrid(firstBmp)
        canvas.drawBitmap(firstBmp, Rect(0, 0, firstBmp.width, firstBmp.height), Rect(0, 0, outW, bandOutH), null)
        firstBmp.recycle()

        val ctx = StitchContext(canvas, outW, outScale, pxPerCss, targetTotalPxH, metrics.innerH, maxScrollY)
        evalVoid(wv, jsHideFixed(bottomOnly = false))
        val (finalY, bandsDrawn) = appendScrolledBands(wv, ctx, bandCount, bandOutH, firstSamples)
        val finalBmp = cropHeightIfShorter(stitched, finalY)
        return writePng(finalBmp, outFile, "$method-stitch($bandsDrawn)")
    }

    private suspend fun grabFreshScrolledBitmap(
        wv: WebView,
        prevSamples: IntArray,
        moved: Boolean,
    ): Pair<Bitmap, IntArray>? {
        var attempt = 0
        while (attempt <= STALE_FRAME_MAX_RETRIES) {
            val bmp = grabVisibleBitmap(wv)?.first
            if (bmp != null) {
                val samples = sampleGrid(bmp)
                val stale = moved &&
                    com.pabi277.pagepulse.audit.PageReadiness.isSameFrameSamples(prevSamples, samples)
                if (!stale || attempt == STALE_FRAME_MAX_RETRIES) return bmp to samples
                bmp.recycle()
            }
            attempt += 1
            delay(STALE_FRAME_RETRY_MS)
            awaitVisualReady(wv)
        }
        return null
    }

    private suspend fun appendScrolledBands(
        wv: WebView,
        ctx: StitchContext,
        bandCount: Int,
        initialDestTop: Int,
        initialSamples: IntArray,
    ): Pair<Int, Int> {
        var destTop = initialDestTop
        var prevBottomCss = ctx.innerH
        var prevSamples = initialSamples
        var prevActualY = 0
        var bandsDrawn = 1
        var i = 1
        var reachedEnd = false
        while (i < bandCount && destTop < ctx.targetTotalPxH && !reachedEnd) {
            val targetY = (i * ctx.innerH).coerceAtMost(ctx.maxScrollY)
            evalVoid(wv, jsScrollInstant(targetY))
            delay(SCROLL_SETTLE_MS)
            awaitVisualReady(wv)
            val actualY = readScrollY(wv)
            if (actualY > prevBottomCss - ctx.innerH) {
                val moved = actualY - prevActualY > SCROLL_END_TOLERANCE_PX
                val grabbed = grabFreshScrolledBitmap(wv, prevSamples, moved)
                if (grabbed != null) {
                    val (bmp, samples) = grabbed
                    val skipCss = (prevBottomCss - actualY).coerceAtLeast(0)
                    val srcTop = (skipCss * ctx.pxPerCss).roundToInt().coerceIn(0, bmp.height - 1)
                    val sliceOutH = ((bmp.height - srcTop) * ctx.outScale).roundToInt().coerceAtLeast(MIN_DIM)
                    val destBottom = (destTop + sliceOutH).coerceAtMost(ctx.targetTotalPxH)
                    val src = Rect(0, srcTop, bmp.width, bmp.height)
                    val dst = Rect(0, destTop, ctx.outW, destBottom)
                    ctx.canvas.drawBitmap(bmp, src, dst, null)
                    bmp.recycle()
                    destTop = destBottom
                    prevBottomCss = actualY + ctx.innerH
                    prevSamples = samples
                    prevActualY = actualY
                    bandsDrawn++
                    reachedEnd = actualY >= ctx.maxScrollY - SCROLL_DONE_GAP_PX
                }
            }
            i++
        }
        return destTop to bandsDrawn
    }

    private fun cropHeightIfShorter(stitched: Bitmap, usedHeight: Int): Bitmap {
        val h = usedHeight.coerceIn(MIN_DIM, stitched.height)
        if (h >= stitched.height) return stitched
        val cropped = Bitmap.createBitmap(stitched, 0, 0, stitched.width, h)
        if (cropped !== stitched) stitched.recycle()
        return cropped
    }

    data class ElementRect(
        val leftCss: Double,
        val topCss: Double,
        val widthCss: Double,
        val heightCss: Double,
        val viewportCssW: Double = 0.0,
        val viewportCssH: Double = 0.0,
    )

    private data class CropScale(val pxPerCssX: Double, val pxPerCssY: Double, val offsetX: Int, val offsetY: Int)

    private fun computeCropScale(
        full: Bitmap,
        method: String,
        rect: ElementRect,
        density: Double,
    ): CropScale {
        val webRect = if (method == "pixelcopy") webViewWindowBounds else null
        val stageRect = if (method == "pixelcopy") stageWindowBounds else null
        val refW = webRect?.width()?.takeIf { it > 0 }?.toDouble() ?: full.width.toDouble()
        val refH = webRect?.height()?.takeIf { it > 0 }?.toDouble() ?: full.height.toDouble()
        val pxPerCssX = if (rect.viewportCssW > 0.0) refW / rect.viewportCssW else density
        val pxPerCssY = if (rect.viewportCssH > 0.0) refH / rect.viewportCssH else density
        val offsetX = if (webRect != null && stageRect != null) (stageRect.left - webRect.left).coerceAtLeast(0) else 0
        val offsetY = if (webRect != null && stageRect != null) (stageRect.top - webRect.top).coerceAtLeast(0) else 0
        return CropScale(pxPerCssX, pxPerCssY, offsetX, offsetY)
    }

    /** Capture one element matching [rect] inside the current (possibly scaled desktop) view. */
    suspend fun captureCrop(
        wv: WebView,
        outFile: File,
        rect: ElementRect,
    ): CaptureResult {
        if (wv.width < MIN_DIM || wv.height < MIN_DIM) {
            return CaptureResult(ok = false, error = "WebView viewport is zero-sized")
        }
        awaitVisualReady(wv)
        val (full, method) = grabVisibleBitmap(wv)
            ?: return CaptureResult(ok = false, error = "Could not capture element frame")
        val density = wv.resources.displayMetrics.density.coerceAtLeast(1f).toDouble()
        val scale = computeCropScale(full, method, rect, density)
        val x = (rect.leftCss * scale.pxPerCssX - scale.offsetX).roundToInt().coerceIn(0, full.width - 1)
        val y = (rect.topCss * scale.pxPerCssY - scale.offsetY).roundToInt().coerceIn(0, full.height - 1)
        val w = (rect.widthCss * scale.pxPerCssX).roundToInt().coerceIn(1, min(MAX_ELEMENT_DIM, full.width - x))
        val h = (rect.heightCss * scale.pxPerCssY).roundToInt().coerceIn(1, min(MAX_ELEMENT_DIM, full.height - y))
        val crop = Bitmap.createBitmap(full, x, y, w, h)
        if (crop !== full) full.recycle()
        return writePng(crop, outFile, "$method-crop")
    }

    /** Save an internal PNG into the user's Pictures/PagePulse gallery via MediaStore. */
    fun saveToGallery(context: Context, sourcePng: File, displayName: String): Boolean {
        if (!sourcePng.exists()) return false
        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PagePulse")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                sourcePng.inputStream().use { input -> input.copyTo(out) }
            } ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        }.getOrDefault(false)
    }

    private suspend fun grabVisibleBitmap(wv: WebView): Pair<Bitmap, String>? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && wv.isAttachedToWindow) {
            val copied = pixelCopyView(wv)
            if (copied != null) return copied to "pixelcopy"
        }
        return runCatching {
            val bmp = createBitmap(wv.width, wv.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(canvas)
            bmp to "canvas"
        }.getOrNull()
    }

    private suspend fun pixelCopyView(wv: WebView): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val activityWindow = findActivityWindow(wv.context) ?: return null
        val rect = computeCaptureRect(wv, activityWindow.decorView.width, activityWindow.decorView.height)
            ?: return null
        val bmp = createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
        val result = withTimeoutOrNull(PIXEL_COPY_WAIT_MS) {
            suspendCancellableCoroutine<Int> { cont ->
                PixelCopy.request(
                    activityWindow,
                    rect,
                    bmp,
                    { copyResult -> if (cont.isActive) cont.resume(copyResult) },
                    Handler(Looper.getMainLooper()),
                )
            }
        }
        return if (result == PixelCopy.SUCCESS) {
            bmp
        } else {
            bmp.recycle()
            null
        }
    }

    /** Intersect Compose WebView bounds, stage bounds, and window bounds (fallback to View rect). */
    private fun computeCaptureRect(wv: WebView, winW: Int, winH: Int): Rect? {
        if (winW < MIN_DIM || winH < MIN_DIM) return null
        val target = webViewWindowBounds?.let { Rect(it) } ?: Rect().also {
            if (!wv.getGlobalVisibleRect(it)) return null
        }
        stageWindowBounds?.let { if (!target.intersect(it)) return null }
        if (!target.intersect(0, 0, winW, winH)) return null
        return if (target.width() >= MIN_DIM && target.height() >= MIN_DIM) target else null
    }

    private fun findActivityWindow(context: Context): android.view.Window? {
        var ctx = context
        while (ctx is android.content.ContextWrapper) {
            if (ctx is android.app.Activity) return ctx.window
            ctx = ctx.baseContext
        }
        return null
    }

    private fun writePng(bmp: Bitmap, outFile: File, method: String, isBlank: Boolean = false): CaptureResult {
        outFile.parentFile?.mkdirs()
        return try {
            FileOutputStream(outFile).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out) }
            val w = bmp.width
            val h = bmp.height
            bmp.recycle()
            CaptureResult(ok = true, file = outFile, widthPx = w, heightPx = h, method = method, isBlank = isBlank)
        } catch (e: java.io.IOException) {
            bmp.recycle()
            CaptureResult(ok = false, error = e.message ?: "Write failed")
        }
    }

    private suspend fun readPageMetrics(wv: WebView, fallbackPageH: Int, fallbackViewH: Int): PageMetrics =
        suspendCancellableCoroutine { cont ->
            wv.evaluateJavascript(JS_PAGE_METRICS) { raw ->
                val parts = raw?.trim('"')?.split(',') ?: emptyList()
                val sh = if (parts.size == METRIC_PARTS) parts[0].toIntOrNull() else null
                val ih = if (parts.size == METRIC_PARTS) parts[1].toIntOrNull() else null
                val sy = if (parts.size == METRIC_PARTS) parts[2].toIntOrNull() else null
                val safeIh = (ih ?: fallbackViewH).coerceAtLeast(1)
                val safeSh = (sh ?: fallbackPageH).coerceAtLeast(safeIh)
                val result = PageMetrics(safeSh, safeIh, (sy ?: 0).coerceAtLeast(0))
                if (cont.isActive) cont.resume(result)
            }
        }

    private suspend fun readScrollY(wv: WebView): Int =
        suspendCancellableCoroutine { cont ->
            wv.evaluateJavascript("Math.round(window.scrollY || 0)") { raw ->
                val y = raw?.trim('"')?.toIntOrNull() ?: 0
                if (cont.isActive) cont.resume(y)
            }
        }

    private suspend fun evalVoid(wv: WebView, js: String) {
        suspendCancellableCoroutine<Unit> { cont ->
            wv.evaluateJavascript(js) { if (cont.isActive) cont.resume(Unit) }
        }
    }

    private fun jsScrollInstant(y: Int): String =
        "try{window.scrollTo({top:$y,behavior:'instant'});}catch(e){window.scrollTo(0,$y);}"

    private fun jsHideFixed(bottomOnly: Boolean): String = """
        (function(){
          var bottomOnly = $bottomOnly;
          var vh = window.innerHeight || $FALLBACK_VIEW_H;
          if (!document.getElementById('pp-hide-scrollbars')) {
            var st = document.createElement('style');
            st.id = 'pp-hide-scrollbars';
            st.textContent = 'html,body,*{scrollbar-width:none!important}' +
              '::-webkit-scrollbar{display:none!important;width:0!important;height:0!important}';
            (document.head || document.documentElement).appendChild(st);
          }
          var store = window.__ppHiddenFixed || (window.__ppHiddenFixed = []);
          var seen = new Set(store.map(function(x){ return x.el; }));
          var visited = 0;
          function hideEl(el) {
            if (!el || el.nodeType !== 1 || seen.has(el)) return;
            var cs = window.getComputedStyle(el);
            if (cs.position !== 'fixed' && cs.position !== 'sticky') return;
            var r = el.getBoundingClientRect();
            if (r.height >= vh * 0.75 && cs.position === 'fixed') return;
            if (bottomOnly && (cs.position !== 'fixed' || (r.top < vh / 2 && r.bottom < vh - 8))) return;
            seen.add(el);
            store.push({
              el: el,
              vis: el.style.getPropertyValue('visibility'),
              visPrio: el.style.getPropertyPriority('visibility'),
              op: el.style.getPropertyValue('opacity'),
              opPrio: el.style.getPropertyPriority('opacity')
            });
            el.style.setProperty('visibility', 'hidden', 'important');
            el.style.setProperty('opacity', '0', 'important');
          }
          function walkRoot(root) {
            if (!root || visited >= 20000) return;
            var els = root.querySelectorAll ? root.querySelectorAll('*') : [];
            for (var i = 0; i < els.length && visited < 20000; i++) {
              visited++;
              var el = els[i];
              hideEl(el);
              if (el.shadowRoot) walkRoot(el.shadowRoot);
            }
          }
          if (document.body) {
            var fast = document.querySelectorAll(
              'header,nav,footer,aside,[role="navigation"],[role="banner"],' +
              '[class*="nav"],[class*="sticky"],[class*="fixed"],[class*="fab"],' +
              '[class*="bar"],[class*="cookie"],[class*="consent"],[class*="banner"]'
            );
            for (var f = 0; f < fast.length; f++) hideEl(fast[f]);
            walkRoot(document.body);
          }
        })();
    """.trimIndent()

    private const val JS_PAGE_METRICS = """
        (function(){
          var d = document.documentElement, b = document.body;
          var sh = Math.max(d ? d.scrollHeight : 0, b ? b.scrollHeight : 0);
          var ih = window.innerHeight || (d ? d.clientHeight : 0) || $FALLBACK_VIEW_H;
          return Math.round(sh) + ',' + Math.round(ih) + ',' + Math.round(window.scrollY || 0);
        })();
    """

    private const val JS_RESTORE_FIXED = """
        (function(){
          var st = document.getElementById('pp-hide-scrollbars');
          if (st && st.parentNode) st.parentNode.removeChild(st);
          var store = window.__ppHiddenFixed || [];
          for (var i = 0; i < store.length; i++) {
            var item = store[i], el = item.el;
            if (!el || !el.style) continue;
            if (item.vis) el.style.setProperty('visibility', item.vis, item.visPrio || '');
            else el.style.removeProperty('visibility');
            if (item.op) el.style.setProperty('opacity', item.op, item.opPrio || '');
            else el.style.removeProperty('opacity');
          }
          window.__ppHiddenFixed = [];
        })();
    """
}
