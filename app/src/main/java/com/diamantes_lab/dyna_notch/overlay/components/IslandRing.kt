package com.diamantes_lab.dyna_notch.overlay.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** Circular progress ring with a small rounded "stop" square in the middle (download style). */
internal class IslandRingView(
    context: Context,
    private val color: Int,
    private val progress: Float,
    private val indeterminate: Boolean
) : View(context) {
    private val stroke = context.dp(4).toFloat()
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        this.color = 0x33FFFFFF
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
        this.color = this@IslandRingView.color
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = this@IslandRingView.color }
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val pad = stroke / 2f + 1f
        rect.set(pad, pad, width - pad, height - pad)
        canvas.drawOval(rect, track)
        val sweep = if (indeterminate || progress <= 0f) 90f else 360f * progress.coerceIn(0f, 1f)
        canvas.drawArc(rect, -90f, sweep, false, arc)
        val s = width * 0.18f
        val c = width / 2f
        canvas.drawRoundRect(c - s, c - s, c + s, c + s, s * 0.35f, s * 0.35f, fill)
    }
}

/** Compact Downloads / file-transfer pill: round accent badge on the left, progress ring on the right. */
internal fun Context.renderCompactDownload(
    container: android.widget.LinearLayout,
    type: String,
    progress: Float,
    indeterminate: Boolean
) {
    val accent = accentColorForType(type)
    val badge = android.widget.ImageView(this).apply {
        background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(accent)
        }
        setPadding(dp(4), dp(4), dp(4), dp(4))
        setImageDrawable(EventIconDrawable(type, android.graphics.Color.WHITE))
    }
    container.addView(badge, android.widget.LinearLayout.LayoutParams(dp(22), dp(22)))
    container.addView(android.view.View(this), android.widget.LinearLayout.LayoutParams(0, 1, 1f))
    container.addView(
        IslandRingView(this, accent, progress, indeterminate),
        android.widget.LinearLayout.LayoutParams(dp(22), dp(22))
    )
}
