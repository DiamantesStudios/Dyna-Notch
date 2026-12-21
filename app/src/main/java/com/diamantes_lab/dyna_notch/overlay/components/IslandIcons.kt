package com.diamantes_lab.dyna_notch.overlay.components

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

// TODO(phase 3): NavDirection moves to activities/map/MapData.kt and the nav
// icon moves to MapActivity once the Map activity is extracted.
internal enum class NavDirection {
    RIGHT,
    LEFT,
    SLIGHT_RIGHT,
    SLIGHT_LEFT,
    U_TURN,
    STRAIGHT
}

internal class VectorIconDrawable(
    private val tintColor: Int,
    private val drawBlock: (Canvas, RectF, Paint) -> Unit
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tintColor
        style = Paint.Style.FILL
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return
        val inset = minOf(b.width(), b.height()) * 0.14f
        val rect = RectF(
            b.left + inset,
            b.top + inset,
            b.right - inset,
            b.bottom - inset
        )
        drawBlock(canvas, rect, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

internal fun createNavTurnArrowIcon(
    direction: NavDirection,
    color: Int = IslandColors.GREEN
): Drawable = VectorIconDrawable(color) { canvas, rect, paint ->
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = maxOf(2.5f, rect.width() * 0.13f)

    val cx = rect.centerX()
    val cy = rect.centerY()
    val w = rect.width()
    val h = rect.height()

    when (direction) {
        NavDirection.RIGHT -> {
            val stemX = cx - w * 0.18f
            val turnY = cy - h * 0.10f
            val tipX = cx + w * 0.34f
            val path = Path().apply {
                moveTo(stemX, rect.bottom - h * 0.08f)
                lineTo(stemX, turnY)
                lineTo(tipX, turnY)
            }
            canvas.drawPath(path, paint)

            val headSize = w * 0.18f
            val head = Path().apply {
                moveTo(tipX, turnY - headSize)
                lineTo(tipX + headSize * 0.9f, turnY)
                lineTo(tipX, turnY + headSize)
                close()
            }
            paint.style = Paint.Style.FILL
            canvas.drawPath(head, paint)
        }

        NavDirection.LEFT -> {
            val stemX = cx + w * 0.18f
            val turnY = cy - h * 0.10f
            val tipX = cx - w * 0.34f
            val path = Path().apply {
                moveTo(stemX, rect.bottom - h * 0.08f)
                lineTo(stemX, turnY)
                lineTo(tipX, turnY)
            }
            canvas.drawPath(path, paint)

            val headSize = w * 0.18f
            val head = Path().apply {
                moveTo(tipX, turnY - headSize)
                lineTo(tipX - headSize * 0.9f, turnY)
                lineTo(tipX, turnY + headSize)
                close()
            }
            paint.style = Paint.Style.FILL
            canvas.drawPath(head, paint)
        }

        NavDirection.SLIGHT_RIGHT -> {
            val startX = cx - w * 0.22f
            val startY = rect.bottom - h * 0.10f
            val endX = cx + w * 0.28f
            val endY = rect.top + h * 0.18f
            canvas.drawLine(startX, startY, endX, endY, paint)

            val headSize = w * 0.17f
            val head = Path().apply {
                moveTo(endX - headSize * 0.9f, endY - headSize * 0.2f)
                lineTo(endX + headSize * 0.4f, endY - headSize * 0.2f)
                lineTo(endX + headSize * 0.4f, endY + headSize * 1.1f)
                close()
            }
            paint.style = Paint.Style.FILL
            canvas.drawPath(head, paint)
        }

        NavDirection.SLIGHT_LEFT -> {
            val startX = cx + w * 0.22f
            val startY = rect.bottom - h * 0.10f
            val endX = cx - w * 0.28f
            val endY = rect.top + h * 0.18f
            canvas.drawLine(startX, startY, endX, endY, paint)

            val headSize = w * 0.17f
            val head = Path().apply {
                moveTo(endX + headSize * 0.9f, endY - headSize * 0.2f)
                lineTo(endX - headSize * 0.4f, endY - headSize * 0.2f)
                lineTo(endX - headSize * 0.4f, endY + headSize * 1.1f)
                close()
            }
            paint.style = Paint.Style.FILL
            canvas.drawPath(head, paint)
        }

        NavDirection.U_TURN -> {
            val leftX = cx - w * 0.24f
            val rightX = cx + w * 0.24f
            val arcTop = rect.top + h * 0.12f
            val path = Path().apply {
                moveTo(leftX, rect.bottom - h * 0.08f)
                lineTo(leftX, arcTop + w * 0.24f)
                arcTo(
                    RectF(leftX, arcTop, rightX, arcTop + w * 0.48f),
                    180f,
                    180f,
                    false
                )
                lineTo(rightX, rect.bottom - h * 0.14f)
            }
            canvas.drawPath(path, paint)

            val headSize = w * 0.16f
            val head = Path().apply {
                moveTo(rightX - headSize, rect.bottom - h * 0.18f)
                lineTo(rightX + headSize, rect.bottom - h * 0.18f)
                lineTo(rightX, rect.bottom - h * 0.02f)
                close()
            }
            paint.style = Paint.Style.FILL
            canvas.drawPath(head, paint)
        }

        NavDirection.STRAIGHT -> {
            val topY = rect.top + h * 0.12f
            canvas.drawLine(cx, rect.bottom - h * 0.08f, cx, topY, paint)
            val headSize = w * 0.18f
            val head = Path().apply {
                moveTo(cx - headSize, topY + headSize * 0.4f)
                lineTo(cx, topY - headSize * 0.6f)
                lineTo(cx + headSize, topY + headSize * 0.4f)
                close()
            }
            paint.style = Paint.Style.FILL
            canvas.drawPath(head, paint)
        }
    }
}

internal fun createNavPointerIcon(color: Int = Color.WHITE): Drawable =
    VectorIconDrawable(color) { canvas, rect, paint ->
        paint.style = Paint.Style.FILL
        val path = Path().apply {
            moveTo(rect.left + rect.width() * 0.12f, rect.centerY() + rect.height() * 0.05f)
            lineTo(rect.right - rect.width() * 0.06f, rect.top + rect.height() * 0.10f)
            lineTo(rect.centerX() + rect.width() * 0.06f, rect.bottom - rect.height() * 0.06f)
            lineTo(rect.centerX() - rect.width() * 0.08f, rect.centerY() + rect.height() * 0.08f)
            close()
        }
        canvas.drawPath(path, paint)
    }

internal fun createSkipPreviousIcon(color: Int = Color.WHITE): Drawable =
    VectorIconDrawable(color) { canvas, rect, paint ->
        paint.style = Paint.Style.FILL
        val barW = rect.width() * 0.14f
        canvas.drawRoundRect(
            RectF(rect.left, rect.top, rect.left + barW, rect.bottom),
            barW * 0.5f,
            barW * 0.5f,
            paint
        )
        val path = Path().apply {
            moveTo(rect.right, rect.top + rect.height() * 0.06f)
            lineTo(rect.right, rect.bottom - rect.height() * 0.06f)
            lineTo(rect.left + barW * 1.45f, rect.centerY())
            close()
        }
        canvas.drawPath(path, paint)
    }

internal fun createSkipNextIcon(color: Int = Color.WHITE): Drawable =
    VectorIconDrawable(color) { canvas, rect, paint ->
        paint.style = Paint.Style.FILL
        val barW = rect.width() * 0.14f
        canvas.drawRoundRect(
            RectF(rect.right - barW, rect.top, rect.right, rect.bottom),
            barW * 0.5f,
            barW * 0.5f,
            paint
        )
        val path = Path().apply {
            moveTo(rect.left, rect.top + rect.height() * 0.06f)
            lineTo(rect.left, rect.bottom - rect.height() * 0.06f)
            lineTo(rect.right - barW * 1.45f, rect.centerY())
            close()
        }
        canvas.drawPath(path, paint)
    }

internal fun createPauseIcon(color: Int = Color.WHITE): Drawable =
    VectorIconDrawable(color) { canvas, rect, paint ->
        paint.style = Paint.Style.FILL
        val barW = rect.width() * 0.24f
        val gap = rect.width() * 0.22f
        val left1 = rect.centerX() - gap * 0.5f - barW
        val left2 = rect.centerX() + gap * 0.5f
        canvas.drawRoundRect(
            RectF(left1, rect.top + rect.height() * 0.06f, left1 + barW, rect.bottom - rect.height() * 0.06f),
            barW * 0.4f,
            barW * 0.4f,
            paint
        )
        canvas.drawRoundRect(
            RectF(left2, rect.top + rect.height() * 0.06f, left2 + barW, rect.bottom - rect.height() * 0.06f),
            barW * 0.4f,
            barW * 0.4f,
            paint
        )
    }

internal fun createPlayIcon(color: Int = Color.WHITE): Drawable =
    VectorIconDrawable(color) { canvas, rect, paint ->
        paint.style = Paint.Style.FILL
        val path = Path().apply {
            moveTo(rect.left + rect.width() * 0.14f, rect.top + rect.height() * 0.06f)
            lineTo(rect.right - rect.width() * 0.04f, rect.centerY())
            lineTo(rect.left + rect.width() * 0.14f, rect.bottom - rect.height() * 0.06f)
            close()
        }
        canvas.drawPath(path, paint)
    }

internal fun createOutputRouteIcon(color: Int = Color.WHITE): Drawable =
    VectorIconDrawable(color) { canvas, rect, paint ->
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = maxOf(2f, rect.width() * 0.11f)
        val r1 = rect.width() * 0.24f
        val r2 = rect.width() * 0.44f
        val cx = rect.centerX()
        val cy = rect.top + rect.height() * 0.44f
        canvas.drawArc(RectF(cx - r1, cy - r1, cx + r1, cy + r1), 130f, 280f, false, paint)
        canvas.drawArc(RectF(cx - r2, cy - r2, cx + r2, cy + r2), 130f, 280f, false, paint)

        paint.style = Paint.Style.FILL
        val tri = Path().apply {
            moveTo(cx, cy - r1 * 0.15f)
            lineTo(cx + rect.width() * 0.22f, rect.bottom)
            lineTo(cx - rect.width() * 0.22f, rect.bottom)
            close()
        }
        canvas.drawPath(tri, paint)
    }

internal fun createChatBubbleIcon(color: Int = Color.WHITE): Drawable =
    VectorIconDrawable(color) { canvas, rect, paint ->
        paint.style = Paint.Style.FILL
        val bubble = RectF(rect.left, rect.top, rect.right, rect.bottom - rect.height() * 0.18f)
        canvas.drawRoundRect(bubble, rect.width() * 0.28f, rect.width() * 0.28f, paint)
        val tail = Path().apply {
            moveTo(rect.left + rect.width() * 0.22f, bubble.bottom - 2f)
            lineTo(rect.left + rect.width() * 0.42f, bubble.bottom - 2f)
            lineTo(rect.left + rect.width() * 0.16f, rect.bottom)
            close()
        }
        canvas.drawPath(tail, paint)
    }
