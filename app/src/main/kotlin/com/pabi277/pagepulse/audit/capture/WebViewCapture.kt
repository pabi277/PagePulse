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
 * Uses [PixelCopy] on API 26+ when the WebView is attached to a visible window
 * so WebGL/3D/canvas/video layers and scrolled offsets match real screen pixels
 * (software `wv.draw(Canvas)` drops hardware layers and shifts on scroll).
 * Falls back to `wv.draw(Canvas)` only on API 24-25 or detached/test views.
 */
object WebViewCapture {

    private const val PNG_QUALITY = 100
    private const val VISUAL_WAIT_MS = 600L
    private const val PIXEL_COPY_WAIT_MS = 900L
    private const val SCROLL_SETTLE_MS = 180L
    private const val MAX_STITCH_BYTES = 24L * 1024L * 1024L // 24 MiB hard cap
    private const val BYTES_PER_PIXEL = 4L
    private const val MAX_BANDS = 8
    private const val MIN_DIM = 1
    private const val MAX_ELEMENT_DIM = 2048

    data class CaptureResult(
        val ok: Boolean,
        val file: File? = null,
        val widthPx: Int = 0,
        val heightPx: Int = 0,
        val method: String = "none",
        val error: String? = null,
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

    /** Capture the exact visible viewport to [outFile]. */
    suspend fun captureViewport(wv: WebView, outFile: File): CaptureResult {
        if (wv.width < MIN_DIM || wv.height < MIN_DIM) {
            return CaptureResult(ok = false, error = "WebView viewport is zero-sized")
        }
        awaitVisualReady(wv)
        val (bmp, method) = grabVisibleBitmap(wv)
            ?: return CaptureResult(ok = false, error = "Could not capture WebView frame")
        return writePng(bmp, outFile, method)
    }

    /**
     * Scroll-and-stitch full page capture bounded by [MAX_STITCH_BYTES] and
     * [MAX_BANDS] so very long pages never crash with OOM.
     */
    suspend fun captureFullPage(
        wv: WebView,
        outFile: File,
        pageCssHeight: Int,
        cssViewportHeight: Int,
    ): CaptureResult {
        val viewW = wv.width
        val viewH = wv.height
        if (viewW < MIN_DIM || viewH < MIN_DIM) {
            return CaptureResult(ok = false, error = "WebView viewport is zero-sized")
        }
        val origScrollY = readScrollY(wv)
        val density = wv.resources.displayMetrics.density.coerceAtLeast(1f)
        val safeViewCssH = cssViewportHeight.coerceAtLeast(1)
        val maxScrollableCssH = (MAX_STITCH_BYTES / (viewW.toLong() * BYTES_PER_PIXEL) / density).toInt()
        val targetCssH = min(pageCssHeight.coerceAtLeast(safeViewCssH), maxScrollableCssH)
        val bandCount = ceil(targetCssH.toDouble() / safeViewCssH).toInt().coerceIn(1, MAX_BANDS)
        val totalPxH = (bandCount * viewH).coerceAtMost(
            (MAX_STITCH_BYTES / (viewW.toLong() * BYTES_PER_PIXEL)).toInt().coerceAtLeast(viewH),
        )
        val stitched = createBitmap(viewW, totalPxH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(stitched)
        var usedMethod = "pixelcopy"
        for (i in 0 until bandCount) {
            val yCss = (i * safeViewCssH).coerceAtMost((targetCssH - safeViewCssH).coerceAtLeast(0))
            evalVoid(wv, "window.scrollTo(0, $yCss);")
            delay(SCROLL_SETTLE_MS)
            awaitVisualReady(wv)
            val grab = grabVisibleBitmap(wv) ?: continue
            usedMethod = grab.second
            val destTop = (i * viewH).coerceAtMost(totalPxH - grab.first.height.coerceAtLeast(1))
            canvas.drawBitmap(grab.first, 0f, destTop.coerceAtLeast(0).toFloat(), null)
            grab.first.recycle()
        }
        evalVoid(wv, "window.scrollTo(0, $origScrollY);")
        return writePng(stitched, outFile, "$usedMethod-stitch($bandCount)")
    }

    /** Capture one element matching [rectJson] (`{"x","y","w","h"}` CSS px) inside current view. */
    @Suppress("LongParameterList")
    suspend fun captureCrop(
        wv: WebView,
        outFile: File,
        leftCss: Double,
        topCss: Double,
        widthCss: Double,
        heightCss: Double,
    ): CaptureResult {
        if (wv.width < MIN_DIM || wv.height < MIN_DIM) {
            return CaptureResult(ok = false, error = "WebView viewport is zero-sized")
        }
        awaitVisualReady(wv)
        val (full, method) = grabVisibleBitmap(wv)
            ?: return CaptureResult(ok = false, error = "Could not capture element frame")
        val density = wv.resources.displayMetrics.density.coerceAtLeast(1f)
        val x = (leftCss * density).roundToInt().coerceIn(0, full.width - 1)
        val y = (topCss * density).roundToInt().coerceIn(0, full.height - 1)
        val w = (widthCss * density).roundToInt().coerceIn(1, min(MAX_ELEMENT_DIM, full.width - x))
        val h = (heightCss * density).roundToInt().coerceIn(1, min(MAX_ELEMENT_DIM, full.height - y))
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
        val decor = activityWindow.decorView
        val winW = decor.width
        val winH = decor.height
        if (winW < MIN_DIM || winH < MIN_DIM) return null
        // getGlobalVisibleRect honors Compose graphicsLayer scale/clip and keeps
        // PixelCopy strictly inside the WebView bounds (no top bar, sheet, or backdrop).
        val rect = Rect()
        if (!wv.getGlobalVisibleRect(rect)) return null
        if (!rect.intersect(0, 0, winW, winH)) return null
        if (rect.width() < MIN_DIM || rect.height() < MIN_DIM) return null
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

    private fun findActivityWindow(context: Context): android.view.Window? {
        var ctx = context
        while (ctx is android.content.ContextWrapper) {
            if (ctx is android.app.Activity) return ctx.window
            ctx = ctx.baseContext
        }
        return null
    }

    private fun writePng(bmp: Bitmap, outFile: File, method: String): CaptureResult {
        outFile.parentFile?.mkdirs()
        return try {
            FileOutputStream(outFile).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out) }
            val w = bmp.width
            val h = bmp.height
            bmp.recycle()
            CaptureResult(ok = true, file = outFile, widthPx = w, heightPx = h, method = method)
        } catch (e: java.io.IOException) {
            bmp.recycle()
            CaptureResult(ok = false, error = e.message ?: "Write failed")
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
}
