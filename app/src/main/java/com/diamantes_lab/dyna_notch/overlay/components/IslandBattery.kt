package com.diamantes_lab.dyna_notch.overlay.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract

/** Latest battery reading, written by the overlay service and read by the battery layouts. */
internal object BatteryState {
    @Volatile var percent: Int = -1
    @Volatile var charging: Boolean = false
}

/** Battery drawing: rounded body, level fill and the little tip on the right. */
internal class BatteryGlyphView(
    context: Context,
    private val percent: Int,
    private val fillColor: Int,
    private val outlineColor: Int
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val tipW = h * 0.12f
        val stroke = h * 0.09f
        val bodyW = w - tipW - 1f
        val radius = h * 0.32f

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.color = outlineColor
        rect.set(stroke / 2f, stroke / 2f, bodyW - stroke / 2f, h - stroke / 2f)
        canvas.drawRoundRect(rect, radius, radius, paint)

        val level = (percent.coerceIn(0, 100) / 100f)
        val inset = stroke * 1.6f
        val fillRight = inset + (bodyW - inset * 2f) * level
        paint.style = Paint.Style.FILL
        paint.color = fillColor
        rect.set(inset, inset, fillRight.coerceAtLeast(inset + radius), h - inset)
        canvas.drawRoundRect(rect, radius * 0.7f, radius * 0.7f, paint)

        paint.color = outlineColor
        rect.set(bodyW + 1f, h * 0.34f, w, h * 0.66f)
        canvas.drawRoundRect(rect, tipW / 2f, tipW / 2f, paint)
    }
}

/** Compact pill for Charging / Low battery: label on the left, "76%" + battery on the right. */
internal fun Context.renderCompactBattery(container: LinearLayout, type: String, percentOverride: Int? = null) {
    val low = type == IslandEventContract.EVENT_BATTERY
    val color = if (low) 0xFFFFD60A.toInt() else 0xFF8DF26C.toInt()
    val percent = percentOverride ?: BatteryState.percent
    container.addView(
        iosText(if (low) "Low battery" else "Charging", 13f, Color.WHITE, IOSType.MEDIUM),
        LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(4) }
    )
    if (percent >= 0) {
        container.addView(iosText("$percent%", 13f, color, IOSType.MEDIUM, tabular = true))
    }
    container.addView(
        BatteryGlyphView(this, percent.coerceAtLeast(0), color, 0x99FFFFFF.toInt()),
        LinearLayout.LayoutParams(dp(28), dp(14)).apply { leftMargin = dp(6); rightMargin = dp(2) }
    )
}

/** Expanded Charging / Low battery card. */
internal fun Context.renderBatteryExpanded(parent: LinearLayout, type: String, percentOverride: Int? = null) {
    applyIosPadding(parent)
    val low = type == IslandEventContract.EVENT_BATTERY
    val percent = percentOverride ?: BatteryState.percent
    val green = 0xFF8DF26C.toInt()
    val yellow = 0xFFFFD60A.toInt()

    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    if (low) {
        col.addView(iosText(if (percent >= 0) "$percent% Battery" else "Low Battery", 22f, Color.WHITE, IOSType.MEDIUM, bold = true))
        col.addView(
            iosText("Low Power Mode enabled", 13f, yellow, IOSType.MEDIUM),
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(3) }
        )
    } else {
        col.addView(iosText("Charging", 22f, Color.WHITE, IOSType.MEDIUM, bold = true))
        col.addView(
            iosText(if (percent >= 0) "$percent% Battery" else "Power connected", 13f, green, IOSType.MEDIUM),
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(3) }
        )
    }
    row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))

    if (low) {
        val badge = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(yellow)
            }
        }
        badge.addView(
            BatteryGlyphView(this, percent.coerceAtLeast(5), 0xFF000000.toInt(), 0xFF000000.toInt()),
            FrameLayout.LayoutParams(dp(42), dp(22), Gravity.CENTER)
        )
        row.addView(badge, LinearLayout.LayoutParams(dp(78), dp(44)))
    } else {
        row.addView(
            BatteryGlyphView(this, percent.coerceAtLeast(0), green, 0xCCFFFFFF.toInt()),
            LinearLayout.LayoutParams(dp(60), dp(30))
        )
    }
    parent.addView(row)
}
