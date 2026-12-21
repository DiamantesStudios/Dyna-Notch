package com.diamantes_lab.dyna_notch.overlay.components

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable

/** Pill / notch / expanded-notch background. Extracted unchanged. */
internal class NotchBackgroundDrawable(
    var isNotchMode: Boolean,
    var currentRadiusDp: Float,
    var isExpanded: Boolean,
    private val density: Float,
    private val fillColor: Int = 0xFF000000.toInt(),
    private val borderColor: Int = 0xFF23232A.toInt(),
    private val hardwareDetailColor: Int = 0xFF14141A.toInt()
) : Drawable() {

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = hardwareDetailColor
        style = Paint.Style.FILL
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var glowColor = 0
    private var stackGlows: IntArray? = null

    // HyperOS card layout: the compact pill stays at the top and the card sits below it.
    private var hyperBand = 0f
    private var hyperPillW = 0f
    private var hyperPillH = 0f
    private var hyperPillRadiusDp = 0f
    private val pillFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    private val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    // The HyperOS card is a touch lighter than the pill, like the translucent card in HyperOS.
    private val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF0E0E14.toInt()
        style = Paint.Style.FILL
    }
    private val pillPath = Path()
    private val pillRect = RectF()

    // HyperOS stack: several separate cards instead of one connected card.
    private var stackWeights: FloatArray? = null
    private var stackGapPx = 0f

    fun setHyperStack(weights: FloatArray?, gapPx: Float, glows: IntArray? = null) {
        stackWeights = if (weights != null && weights.size > 1) weights else null
        stackGlows = if (stackWeights != null) glows else null
        stackGapPx = gapPx
        invalidateSelf()
    }

    /** bandPx = height reserved above the card for the pill + gap (0 = normal island shape). */
    fun setHyperCard(bandPx: Float, pillWPx: Float, pillHPx: Float, pillRadiusDp: Float) {
        hyperBand = bandPx
        hyperPillW = pillWPx
        hyperPillH = pillHPx
        hyperPillRadiusDp = pillRadiusDp
        invalidateSelf()
    }

    private fun drawHyperCard(canvas: Canvas, path: Path, w: Float, h: Float) {
        val top = hyperBand.coerceAtMost(h)
        val cardH = h - top

        // The pill always stays on top: the card opens and closes below it.
        val pillAlpha = 1f
        if (pillAlpha > 0.02f) {
            val pw = hyperPillW.coerceAtMost(w)
            val left = (w - pw) / 2f
            val pr = (hyperPillRadiusDp * density).coerceAtMost(hyperPillH / 2f)
            pillRect.set(left, 0f, left + pw, hyperPillH)
            pillPath.reset()
            pillPath.addRoundRect(pillRect, pr, pr, Path.Direction.CW)
            pillFill.alpha = (pillAlpha * 255f).toInt()
            pillStroke.alpha = (pillAlpha * 255f).toInt()
            canvas.drawPath(pillPath, pillFill)
            canvas.drawPath(pillPath, pillStroke)
        }

        val weights = stackWeights
        if (weights != null && cardH >= 2f * density) {
            // Separate cards: split the card area by each card's share of the height, with a gap between them.
            val usable = (cardH - stackGapPx * (weights.size - 1)).coerceAtLeast(0f)
            val sum = weights.sum().coerceAtLeast(1f)
            var y = top
            for ((index, wgt) in weights.withIndex()) {
                val ch = usable * wgt / sum
                val r = (currentRadiusDp * density).coerceAtLeast(6f * density).coerceAtMost(ch / 2f)
                path.reset()
                path.addRoundRect(RectF(0f, y, w, y + ch), r, r, Path.Direction.CW)
                canvas.drawPath(path, cardFill)
                stackGlows?.getOrNull(index)?.takeIf { it != 0 }?.let { drawGlowColor(canvas, path, y, y + ch, it) }
                canvas.drawPath(path, borderPaint)
                y += ch + stackGapPx
            }
            return
        }

        if (cardH >= 2f * density) {
            val r = (currentRadiusDp * density).coerceAtLeast(6f * density).coerceAtMost(cardH / 2f)
            path.addRoundRect(RectF(0f, top, w, h), r, r, Path.Direction.CW)
            canvas.drawPath(path, cardFill)
            drawGlow(canvas, path, top, h)
            canvas.drawPath(path, borderPaint)
        }
    }

    private val baseBorderColor = borderColor

    /** HyperOS style: a soft accent glow along the bottom of the expanded island (0 = off). */
    fun setGlow(color: Int) {
        if (glowColor == color) return
        glowColor = color
        invalidateSelf()
    }

    private fun drawGlow(canvas: Canvas, path: Path, top: Float, h: Float) {
        if (glowColor == 0 || !isExpanded) return
        drawGlowColor(canvas, path, top, h, glowColor)
    }

    private fun drawGlowColor(canvas: Canvas, path: Path, top: Float, h: Float, color: Int) {
        val clear = color and 0x00FFFFFF
        val strong = clear or (0x66 shl 24)
        glowPaint.shader = LinearGradient(0f, top + (h - top) * 0.18f, 0f, h, clear, strong, Shader.TileMode.CLAMP)
        canvas.drawPath(path, glowPaint)
    }

    /** Accent outline used to show that several activities are running (0 = normal border). */
    fun setAccent(color: Int) {
        if (color == 0) {
            borderPaint.color = baseBorderColor
            borderPaint.strokeWidth = 1f * density
        } else {
            borderPaint.color = color
            borderPaint.strokeWidth = 1.8f * density
        }
        invalidateSelf()
    }

    // Extra transparent room around the shape (the window is larger while the card tilts).
    private var insetL = 0f
    private var insetT = 0f
    private var insetR = 0f
    private var insetB = 0f

    fun setInsets(l: Int, t: Int, r: Int, b: Int) {
        if (insetL == l.toFloat() && insetT == t.toFloat() && insetR == r.toFloat() && insetB == b.toFloat()) return
        insetL = l.toFloat()
        insetT = t.toFloat()
        insetR = r.toFloat()
        insetB = b.toFloat()
        invalidateSelf()
    }

    fun updateCornerRadius(radiusDp: Float) {
        currentRadiusDp = radiusDp
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return

        val path = Path()

        if (hyperBand > 0f && !isNotchMode && (isExpanded || h > hyperPillH + 1.5f * density)) {
            drawHyperCard(canvas, path, w, h)
            return
        }

        if (isNotchMode && !isExpanded) {
            val shoulderInset = (8f * density).coerceAtMost(w * 0.08f)
            val shoulderCurve = (7f * density).coerceAtMost(h * 0.25f)
            val bottomR = (currentRadiusDp * density)
                .coerceIn(6f * density, minOf(h * 0.5f, (w - shoulderInset * 2f) * 0.28f))

            val leftWallX = shoulderInset + shoulderCurve
            val rightWallX = w - shoulderInset - shoulderCurve
            val bottomArcStartY = (h - bottomR * 2f).coerceAtLeast(shoulderCurve)

            path.moveTo(0f, 0f)
            path.lineTo(shoulderInset, 0f)
            path.quadTo(leftWallX, 0f, leftWallX, shoulderCurve)
            path.lineTo(leftWallX, bottomArcStartY)
            path.arcTo(
                RectF(leftWallX, bottomArcStartY, leftWallX + bottomR * 2f, h),
                180f,
                -90f,
                false
            )
            path.lineTo(rightWallX - bottomR, h)
            path.arcTo(
                RectF(rightWallX - bottomR * 2f, bottomArcStartY, rightWallX, h),
                90f,
                -90f,
                false
            )
            path.lineTo(rightWallX, shoulderCurve)
            path.quadTo(rightWallX, 0f, w - shoulderInset, 0f)
            path.lineTo(w, 0f)
            path.close()

            canvas.drawPath(path, bgPaint)
            canvas.drawPath(path, borderPaint)

            val speakerW = minOf(34f * density, (rightWallX - leftWallX) * 0.28f)
            val speakerH = 3.2f * density
            val speakerX = (w - speakerW) * 0.5f
            val speakerY = (4.5f * density).coerceAtMost(h * 0.2f)
            canvas.drawRoundRect(
                RectF(speakerX, speakerY, speakerX + speakerW, speakerY + speakerH),
                speakerH * 0.5f,
                speakerH * 0.5f,
                detailPaint
            )

            val cameraR = (3.6f * density).coerceAtMost(h * 0.14f)
            val cameraX = rightWallX - (13f * density).coerceAtMost((rightWallX - leftWallX) * 0.2f)
            val cameraY = (6f * density).coerceAtMost(h * 0.28f)
            canvas.drawCircle(cameraX, cameraY, cameraR, detailPaint)
        } else if (isNotchMode && isExpanded) {
            val bottomR = (currentRadiusDp * density).coerceIn(14f * density, 40f * density)
            path.moveTo(0f, 0f)
            path.lineTo(w, 0f)
            path.lineTo(w, h - bottomR)
            path.arcTo(
                RectF(w - bottomR * 2f, h - bottomR * 2f, w, h),
                0f,
                90f,
                false
            )
            path.lineTo(bottomR, h)
            path.arcTo(
                RectF(0f, h - bottomR * 2f, bottomR * 2f, h),
                90f,
                90f,
                false
            )
            path.close()

            canvas.drawPath(path, bgPaint)
            drawGlow(canvas, path, 0f, h)
            canvas.drawPath(path, borderPaint)
        } else {
            val r = (currentRadiusDp * density).coerceAtLeast(6f * density)
            path.addRoundRect(RectF(insetL, insetT, w - insetR, h - insetB), r, r, Path.Direction.CW)
            canvas.drawPath(path, bgPaint)
            drawGlow(canvas, path, insetT, h - insetB)
            canvas.drawPath(path, borderPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        bgPaint.alpha = alpha
        borderPaint.alpha = alpha
        detailPaint.alpha = alpha
        glowPaint.alpha = alpha
        cardFill.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        bgPaint.colorFilter = colorFilter
        borderPaint.colorFilter = colorFilter
        detailPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
