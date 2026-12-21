package com.diamantes_lab.dyna_notch.overlay.components

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract

/** Unlock states carried in the activity description. */
internal object UnlockState {
    const val SCAN = "scan"          // screen on, locked, face scan animation
    const val LOCKED = "locked"      // screen on, locked, no scan animation
    const val UNLOCKED = "unlocked"  // unlocked after a scan animation
    const val OPEN = "open"          // unlocked, no scan animation

    fun isUnlocked(state: String) = state == UNLOCKED || state == OPEN
    fun showsFace(state: String) = state == SCAN || state == UNLOCKED
}

/** Padlock. When created open, the shackle lifts with a small animation. */
internal class LockGlyphView(
    context: Context,
    private val open: Boolean,
    private val color: Int
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val rect = RectF()
    private var lift = if (open) 0f else 0f

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (open) {
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 380L
                startDelay = 60L
                interpolator = OvershootInterpolator(1.6f)
                addUpdateListener {
                    lift = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val stroke = h * 0.11f
        paint.color = color

        // Body
        paint.style = Paint.Style.FILL
        rect.set(w * 0.2f, h * 0.46f, w * 0.8f, h * 0.94f)
        canvas.drawRoundRect(rect, h * 0.14f, h * 0.14f, paint)

        // Shackle
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        val left = w * 0.32f
        val right = w * 0.68f
        val base = h * 0.46f
        val top = h * 0.08f
        val r = (right - left) / 2f
        path.reset()
        path.moveTo(left, base)
        path.lineTo(left, top + r)
        path.arcTo(left, top, right, top + r * 2f, 180f, 180f, false)
        path.lineTo(right, base - lift * h * 0.15f)
        canvas.drawPath(path, paint)
    }
}

/** Face ID style glyph: corner brackets, plus a smiling face once it has succeeded. */
internal class FaceGlyphView(
    context: Context,
    private val success: Boolean,
    private val color: Int
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rect = RectF()
    private var pulse = 1f
    private var face = if (success) 0f else 0f
    private val animators = mutableListOf<ValueAnimator>()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (success) {
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 420L
                interpolator = OvershootInterpolator(2f)
                addUpdateListener {
                    face = it.animatedValue as Float
                    invalidate()
                }
                start()
                animators.add(this)
            }
        } else {
            ValueAnimator.ofFloat(0.35f, 1f).apply {
                duration = 700L
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    pulse = it.animatedValue as Float
                    invalidate()
                }
                start()
                animators.add(this)
            }
        }
    }

    override fun onDetachedFromWindow() {
        animators.forEach { it.cancel() }
        animators.clear()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val s = minOf(width, height).toFloat()
        val cx = width / 2f
        val cy = height / 2f
        val stroke = s * 0.09f
        paint.strokeWidth = stroke
        paint.color = color
        paint.alpha = if (success) 255 else (255 * pulse).toInt()

        // Four rounded corner brackets.
        val m = stroke
        val l = s * 0.28f
        val x0 = cx - s / 2f + m
        val x1 = cx + s / 2f - m
        val y0 = cy - s / 2f + m
        val y1 = cy + s / 2f - m
        val p = Path()
        p.moveTo(x0, y0 + l); p.lineTo(x0, y0 + l * 0.35f); p.quadTo(x0, y0, x0 + l * 0.35f, y0); p.lineTo(x0 + l, y0)
        p.moveTo(x1 - l, y0); p.lineTo(x1 - l * 0.35f, y0); p.quadTo(x1, y0, x1, y0 + l * 0.35f); p.lineTo(x1, y0 + l)
        p.moveTo(x1, y1 - l); p.lineTo(x1, y1 - l * 0.35f); p.quadTo(x1, y1, x1 - l * 0.35f, y1); p.lineTo(x1 - l, y1)
        p.moveTo(x0 + l, y1); p.lineTo(x0 + l * 0.35f, y1); p.quadTo(x0, y1, x0, y1 - l * 0.35f); p.lineTo(x0, y1 - l)
        canvas.drawPath(p, paint)

        if (success) {
            canvas.save()
            canvas.scale(face, face, cx, cy)
            paint.alpha = 255
            // Eyes
            canvas.drawLine(cx - s * 0.17f, cy - s * 0.2f, cx - s * 0.17f, cy - s * 0.08f, paint)
            canvas.drawLine(cx + s * 0.17f, cy - s * 0.2f, cx + s * 0.17f, cy - s * 0.08f, paint)
            // Nose
            val nose = Path()
            nose.moveTo(cx, cy - s * 0.12f)
            nose.lineTo(cx, cy + s * 0.04f)
            nose.lineTo(cx - s * 0.05f, cy + s * 0.04f)
            canvas.drawPath(nose, paint)
            // Smile
            rect.set(cx - s * 0.2f, cy - s * 0.02f, cx + s * 0.2f, cy + s * 0.26f)
            canvas.drawArc(rect, 25f, 130f, false, paint)
            canvas.restore()
        } else {
            // Scan line sweeping with the pulse.
            paint.alpha = (200 * pulse).toInt()
            val y = cy - s * 0.2f + s * 0.4f * pulse
            canvas.drawLine(cx - s * 0.2f, y, cx + s * 0.2f, y, paint)
        }
    }
}

/** Circular battery ring. Unknown level (negative) draws a full ring. */
internal class BatteryRingView(
    context: Context,
    private val percent: Int,
    private val color: Int
) : View(context) {
    private val stroke = context.dp(2.5f).toFloat()
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        this.color = 0x33FFFFFF
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
        this.color = this@BatteryRingView.color
    }
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val pad = stroke / 2f + 0.5f
        rect.set(pad, pad, width - pad, height - pad)
        canvas.drawOval(rect, track)
        val sweep = if (percent < 0) 360f else 360f * percent.coerceIn(0, 100) / 100f
        canvas.drawArc(rect, -90f, sweep, false, arc)
    }
}

/** Compact pill for a connected audio device: device icon left, battery ring right. */
internal fun Context.renderCompactAudio(container: LinearLayout, percent: Int) {
    val green = IslandColors.GREEN
    container.addView(
        ImageView(this).apply {
            setImageDrawable(EventIconDrawable(IslandEventContract.EVENT_AUDIO, green))
        },
        LinearLayout.LayoutParams(dp(20), dp(20))
    )
    container.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
    container.addView(BatteryRingView(this, percent, green), LinearLayout.LayoutParams(dp(18), dp(18)))
}

/** Compact pill for the unlock animation: padlock left, face glyph right. */
internal fun Context.renderCompactUnlock(container: LinearLayout, state: String) {
    container.addView(
        LockGlyphView(this, UnlockState.isUnlocked(state), 0xFFFFFFFF.toInt()),
        LinearLayout.LayoutParams(dp(18), dp(20))
    )
    container.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
    if (UnlockState.showsFace(state)) {
        container.addView(
            FaceGlyphView(this, UnlockState.isUnlocked(state), IslandColors.GREEN),
            LinearLayout.LayoutParams(dp(20), dp(20))
        )
    }
}
