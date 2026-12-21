package com.diamantes_lab.dyna_notch.overlay.components

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.diamantes_lab.dyna_notch.IslandEventContract
import java.util.Locale
import java.util.concurrent.TimeUnit

/*
 * Shared View helpers for Island renderers. These are Context extensions so
 * existing call sites inside IslandOverlayService (a Context) and future
 * per-activity renderers use identical code. Bodies were moved unchanged from
 * IslandOverlayService; only `this@IslandOverlayService` became the receiver.
 */

internal fun Context.dp(value: Int): Int =
    (value * resources.displayMetrics.density).toInt()

internal fun Context.dp(value: Float): Int =
    (value * resources.displayMetrics.density).toInt()

internal fun Context.createText(
    value: String,
    size: Float,
    color: Int,
    bold: Boolean = false
): TextView {
    return TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        includeFontPadding = false
        typeface = if (bold) {
            Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        } else {
            Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }
}

internal fun Context.rounded(
    color: Int,
    radius: Float
): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

internal fun Context.createWaveformBars(
    color: Int = IslandColors.AMBER,
    barCount: Int = 5,
    active: Boolean = true
): View {
    val ctx = this
    val heights = listOf(10, 16, 12, 18, 11)
    // Each bar bounces at its own speed/phase so it reads like a live equalizer.
    val durations = longArrayOf(430L, 560L, 380L, 620L, 470L)
    val minScale = floatArrayOf(0.35f, 0.25f, 0.4f, 0.3f, 0.35f)
    val bars = ArrayList<View>()

    val container = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        for (i in 0 until barCount) {
            if (i > 0) ctx.addSpace(this, 2)
            val barH = if (active) heights[i % heights.size] else 6
            val bar = View(ctx).apply {
                background = ctx.rounded(
                    if (active) color else IslandColors.TEXT_SECONDARY,
                    3f
                )
                layoutParams = LinearLayout.LayoutParams(ctx.dp(2), ctx.dp(barH))
            }
            bars.add(bar)
            addView(bar)
        }
    }

    val eqOn = com.diamantes_lab.dyna_notch.overlay.AnimationPrefs.equalizer(
        ctx.getSharedPreferences(
            com.diamantes_lab.dyna_notch.IslandEventContract.PREFS_NAME,
            android.content.Context.MODE_PRIVATE
        )
    )
    if (active && eqOn) {
        val animators = ArrayList<ValueAnimator>()
        container.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                if (animators.isNotEmpty()) return
                bars.forEachIndexed { i, bar ->
                    val animator = ValueAnimator.ofFloat(minScale[i % minScale.size], 1f).apply {
                        duration = durations[i % durations.size]
                        repeatCount = ValueAnimator.INFINITE
                        repeatMode = ValueAnimator.REVERSE
                        interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                        addUpdateListener { bar.scaleY = it.animatedValue as Float }
                    }
                    animators.add(animator)
                    animator.start()
                    // Different phase per bar (no start delay, so a re-render never flashes full height).
                    animator.currentPlayTime = (i * 137L) % durations[i % durations.size]
                }
            }

            override fun onViewDetachedFromWindow(v: View) {
                animators.forEach { it.cancel() }
                animators.clear()
                bars.forEach { it.scaleY = 1f }
            }
        })
    }

    return container
}

internal fun Context.createProgress(
    progress: Float,
    indeterminate: Boolean,
    accentColor: Int = android.graphics.Color.WHITE
): View {
    val ctx = this
    val track = FrameLayout(ctx).apply {
        background = ctx.rounded(0xFF2B2B30.toInt(), 10f)
        clipToOutline = true
    }

    val fill = View(ctx).apply {
        background = ctx.rounded(accentColor, 10f)
    }

    track.addView(
        fill,
        FrameLayout.LayoutParams(
            if (indeterminate) ctx.dp(48) else 0,
            -1,
            Gravity.START
        )
    )

    if (indeterminate) {
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1150L
            repeatCount = ValueAnimator.INFINITE
            interpolator = DecelerateInterpolator()

            addUpdateListener {
                val fraction = it.animatedValue as Float
                val width = track.width
                val fillWidth = ctx.dp(48)
                val x = ((width + fillWidth) * fraction) - fillWidth

                fill.layoutParams = FrameLayout.LayoutParams(
                    fillWidth,
                    -1
                ).apply {
                    leftMargin = x.toInt()
                }
            }
        }

        track.addOnAttachStateChangeListener(
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    animator.start()
                }

                override fun onViewDetachedFromWindow(v: View) {
                    animator.cancel()
                }
            }
        )
    } else {
        track.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
            val width = (right - left).coerceAtLeast(0)
            val fillWidth = (width * progress.coerceIn(0f, 1f)).toInt()

            fill.layoutParams = FrameLayout.LayoutParams(
                fillWidth,
                -1,
                Gravity.START
            )
        }
    }

    return track
}

internal fun formatElapsed(startedAt: Long): String {
    if (startedAt <= 0L) return ""

    val elapsed = (
            System.currentTimeMillis() - startedAt
            ).coerceAtLeast(0L)

    val seconds = TimeUnit.MILLISECONDS.toSeconds(elapsed)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remaining = seconds % 60

    return if (hours > 0) {
        String.format(
            Locale.getDefault(),
            "%d:%02d:%02d",
            hours,
            minutes,
            remaining
        )
    } else {
        String.format(
            Locale.getDefault(),
            "%02d:%02d",
            minutes,
            remaining
        )
    }
}

internal fun Context.createDot(color: Int, size: Int = 7): View =
    View(this).apply {
        background = rounded(color, 50f)
        layoutParams = LinearLayout.LayoutParams(
            dp(size),
            dp(size)
        )
    }

internal fun Context.addSpace(parent: LinearLayout, width: Int) {
    parent.addView(
        View(this),
        LinearLayout.LayoutParams(dp(width), 1)
    )
}

internal fun setTextAppearance(
    view: TextView,
    maxLines: Int = 1
) {
    view.maxLines = maxLines
    view.ellipsize = TextUtils.TruncateAt.END
}

/** A thin bar that grows while you drag it; letting go seeks the song to that spot. */
@android.annotation.SuppressLint("ClickableViewAccessibility")
internal fun Context.createSeekBar(progress: Float, color: Int = android.graphics.Color.WHITE, onTouch: (Boolean) -> Unit = {}, onSeek: (Float) -> Unit): FrameLayout {
    val bar = FrameLayout(this).apply {
        // The bar sits at the bottom of its touch area and may grow past it while dragging.
        clipChildren = false
        clipToPadding = false
    }
    val track = View(this).apply { background = rounded(0x33FFFFFF, 10f) }
    val fill = View(this).apply { background = rounded(color, 10f) }
    val thumb = View(this).apply {
        background = rounded(color, 10f)
        alpha = 0f
    }
    val idleH = dp(4)
    val dragH = dp(8)
    val thumbW = dp(6)
    val thumbH = dp(14)
    bar.addView(track, FrameLayout.LayoutParams(-1, idleH, Gravity.BOTTOM))
    bar.addView(fill, FrameLayout.LayoutParams(0, idleH, Gravity.BOTTOM or Gravity.START))
    bar.addView(thumb, FrameLayout.LayoutParams(thumbW, thumbH, Gravity.BOTTOM or Gravity.START).apply { bottomMargin = -(thumbH - idleH) / 2 })

    var fraction = progress.coerceIn(0f, 1f)
    fun layoutFill(dragging: Boolean) {
        val w = bar.width
        if (w <= 0) return
        val h = if (dragging) dragH else idleH
        track.layoutParams = (track.layoutParams as FrameLayout.LayoutParams).apply { height = h }
        fill.layoutParams = (fill.layoutParams as FrameLayout.LayoutParams).apply {
            width = (w * fraction).toInt()
            height = h
        }
        thumb.translationX = (w * fraction - thumbW / 2f).coerceIn(0f, (w - thumbW).toFloat())
        thumb.alpha = if (dragging) 1f else 0f
    }
    bar.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> layoutFill(false) }

    bar.setOnTouchListener { v, event ->
        fun update() {
            val w = v.width.coerceAtLeast(1)
            fraction = (event.x / w).coerceIn(0f, 1f)
            layoutFill(true)
        }
        when (event.action) {
            android.view.MotionEvent.ACTION_DOWN -> {
                // The card (scroll view) must not steal the drag.
                v.parent?.requestDisallowInterceptTouchEvent(true)
                onTouch(true)
                update()
                v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                true
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                update()
                true
            }
            android.view.MotionEvent.ACTION_UP -> {
                update()
                layoutFill(false)
                onSeek(fraction)
                onTouch(false)
                true
            }
            android.view.MotionEvent.ACTION_CANCEL -> {
                layoutFill(false)
                onTouch(false)
                true
            }
            else -> false
        }
    }
    return bar
}


/** "03:45" / "1:02:03". */
internal fun formatClock(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/** Where the track is now: last reported position plus the time since, while it is playing. */
internal fun mediaPositionMs(activity: com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity): Long {
    val duration = activity.durationMs
    if (duration <= 0L) return 0L
    var pos = (activity.progress * duration).toLong()
    if (activity.state != IslandEventContract.STATE_PAUSED && activity.updatedAt > 0L) {
        pos += (System.currentTimeMillis() - activity.updatedAt).coerceIn(0L, 5000L)
    }
    return pos.coerceIn(0L, duration)
}

/** Elapsed time on the left, track length on the right, under the seek bar. Empty when unknown. */
internal fun Context.createMediaTimeRow(activity: com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity): View {
    val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    if (activity.durationMs <= 0L) return row
    val secondary = IslandColors.TEXT_SECONDARY
    val left = iosText(formatClock(mediaPositionMs(activity)), 11f, secondary, IOSType.MEDIUM, tabular = true)
    val right = iosText(formatClock(activity.durationMs), 11f, secondary, IOSType.MEDIUM, tabular = true)
    row.addView(left, LinearLayout.LayoutParams(0, -2, 1f))
    row.addView(right, LinearLayout.LayoutParams(-2, -2))
    return row
}
