package com.pabi277.pagepulse.audit.report

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import com.pabi277.pagepulse.audit.checks.ScoreResult
import java.io.File

/**
 * Renders the score card as a PNG (shareable without the HTML report).
 * Plain android.graphics — Robolectric-testable, no Compose.
 */
object ScoreCardRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 780
    private const val PAD = 64f
    private const val BRAND = 0xFF00A99D.toInt()
    private const val BG = 0xFF0B1220.toInt()
    private const val CARD = 0xFF111A2A.toInt()
    private const val INK = 0xFFE2E8F0.toInt()
    private const val MUTED = 0xFF94A3B8.toInt()
    private const val OK = 0xFF22C55E.toInt()
    private const val ERR = 0xFFE5484D.toInt()
    private const val GATE = 0xFFF5A524.toInt()
    private const val GOOD_TOTAL = 80
    private const val MID_TOTAL = 60
    private const val TRACK = 0xFF0B1220.toInt()
    private const val BAR_HEIGHT = 26f
    private const val BAR_GAP = 58f
    private const val TOTAL_SIZE = 150f
    private const val LABEL_SIZE = 34f

    /** Writes a 1080-wide PNG; returns the file for convenience. */
    @Suppress("MagicNumber") // pixel geometry of one fixed-size card
    fun render(input: ReportInput, out: File): File {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BG)
        val cardPaint = Paint().apply { color = CARD }
        canvas.drawRoundRect(PAD, PAD, WIDTH - PAD, HEIGHT - PAD, 28f, 28f, cardPaint)

        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MUTED; textSize = 32f }
        var y = PAD + 90f
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BRAND
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("PagePulse · Feel Score", PAD + 40f, y, title)
        y += 64f
        canvas.drawText(trimToWidth(input.url, muted, WIDTH - 2 * PAD - 80f), PAD + 40f, y, muted)
        y = drawTotal(canvas, input, y + TOTAL_SIZE + 10f)
        drawDims(canvas, input.score, y)

        out.parentFile?.mkdirs()
        out.outputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        bitmap.recycle()
        return out
    }

    /** Big score number (+ gate note); returns the next baseline y. */
    @Suppress("MagicNumber")
    private fun drawTotal(canvas: Canvas, input: ReportInput, y: Float): Float {
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MUTED; textSize = 32f }
        val score = input.score
        val totalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = TOTAL_SIZE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = when {
                score == null -> MUTED
                score.total >= GOOD_TOTAL -> OK
                score.total >= MID_TOTAL -> BRAND
                else -> ERR
            }
        }
        val totalText = score?.total?.toString() ?: "—"
        canvas.drawText(totalText, PAD + 40f, y, totalPaint)
        val totalWidth = totalPaint.measureText(totalText)
        canvas.drawText("/100", PAD + 40f + totalWidth + 16f, y, muted)
        if (score?.motionGated == true) {
            val gate = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = GATE
                textSize = 30f
            }
            canvas.drawText("motion gate active", PAD + 40f + totalWidth + 170f, y - 10f, gate)
        }
        return y + 70f
    }

    /** Six dim bars; returns the next baseline y. */
    @Suppress("MagicNumber")
    private fun drawDims(canvas: Canvas, score: ScoreResult?, y0: Float): Float {
        var y = y0
        if (score == null) {
            val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK
                textSize = 44f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("score unavailable", PAD + 40f, y, bold)
            return y
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = 32f }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val track = Paint().apply { color = TRACK }
        val fill = Paint().apply { color = BRAND }
        val barLeft = PAD + 260f
        val barRight = WIDTH - PAD - 120f
        for ((dim, value) in score.dims) {
            canvas.drawText(dim, PAD + 40f, y + 26f, labelPaint)
            canvas.drawRoundRect(barLeft, y, barRight, y + BAR_HEIGHT, 13f, 13f, track)
            val pct = (value * 10).toInt().coerceIn(0, 100) / 100f
            if (pct > 0f) {
                val right = barLeft + (barRight - barLeft) * pct
                canvas.drawRoundRect(barLeft, y, right, y + BAR_HEIGHT, 13f, 13f, fill)
            }
            val v = String.format(java.util.Locale.US, "%.1f", value)
            canvas.drawText(v, barRight + 16f, y + 26f, valuePaint)
            y += BAR_GAP
        }
        return y
    }

    /** Cut text so it fits the given pixel width (single line, ellipsis). */
    private fun trimToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val builder = StringBuilder()
        for (c in text) {
            builder.append(c)
            if (paint.measureText(builder.toString() + ellipsis) > maxWidth) {
                builder.deleteCharAt(builder.length - 1)
                return builder.toString() + ellipsis
            }
        }
        return builder.toString()
    }
}
