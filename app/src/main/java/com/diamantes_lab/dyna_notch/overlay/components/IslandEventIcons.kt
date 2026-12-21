package com.diamantes_lab.dyna_notch.overlay.components

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.core.graphics.PathParser
import com.diamantes_lab.dyna_notch.EventIconData

/**
 * View-side renderer for the shared EventIconData (the in-app preview draws the same data with
 * Compose), so the real island and the preview use identical icons.
 */
internal class EventIconDrawable(
    eventId: String,
    color: Int
) : Drawable() {

    private val shapes: List<Pair<Path?, Boolean>> = EventIconData.parts(eventId).map { part ->
        val path = try {
            PathParser.createPathFromPathData(part.d)
        } catch (_: Exception) {
            null
        }
        Pair(path, part.filled)
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = EventIconData.STROKE_WIDTH
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return
        val side = minOf(b.width(), b.height()).toFloat()
        val s = side / EventIconData.GRID
        canvas.save()
        canvas.translate(b.left + (b.width() - side) / 2f, b.top + (b.height() - side) / 2f)
        canvas.scale(s, s)
        shapes.forEach { shape ->
            val path = shape.first ?: return@forEach
            canvas.drawPath(path, if (shape.second) fillPaint else strokePaint)
        }
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        strokePaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        strokePaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
