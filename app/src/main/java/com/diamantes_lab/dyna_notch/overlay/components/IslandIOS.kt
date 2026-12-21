package com.diamantes_lab.dyna_notch.overlay.components

import com.diamantes_lab.dyna_notch.ActivityModuleRegistry
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * iOS Live Activity / Dynamic Island styling helpers (typography, tinted circular
 * badges, pill buttons). Shared by every module so the whole Island looks consistent.
 */
internal object IOSType {
    const val MEDIUM = "sans-serif-medium"
    const val LIGHT = "sans-serif-light"
    const val REGULAR = "sans-serif"
}

/** Accent at ~22% alpha, the soft tint iOS puts behind glyphs. */
internal fun tint(color: Int, alpha: Int = 56): Int =
    (alpha shl 24) or (color and 0x00FFFFFF)

internal fun Context.iosText(
    value: String,
    sizeSp: Float,
    color: Int,
    family: String = IOSType.REGULAR,
    bold: Boolean = false,
    tabular: Boolean = false
): TextView = TextView(this).apply {
    text = value
    textSize = sizeSp
    setTextColor(color)
    includeFontPadding = false
    typeface = Typeface.create(family, if (bold) Typeface.BOLD else Typeface.NORMAL)
    if (tabular) fontFeatureSettings = "tnum"
    maxLines = 1
    ellipsize = android.text.TextUtils.TruncateAt.END
}

/**
 * Round, tinted badge. Known module glyphs are swapped for the shared vector icons; anything else
 * falls back to the text glyph.
 */
internal fun Context.iosBadge(symbol: String, accent: Int, sizeDp: Int, glyphSp: Float): View {
    val eventId = ActivityModuleRegistry.getAll().firstOrNull { it.symbol == symbol }?.id
    return android.widget.FrameLayout(this).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(tint(accent))
        }
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        if (eventId != null) {
            val iconSize = dp((sizeDp * 0.58f).toInt())
            addView(
                android.widget.ImageView(context).apply {
                    setImageDrawable(EventIconDrawable(eventId, accent))
                },
                android.widget.FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER)
            )
        } else {
            addView(
                TextView(context).apply {
                    text = symbol
                    textSize = glyphSp
                    setTextColor(accent)
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    typeface = Typeface.create(IOSType.MEDIUM, Typeface.NORMAL)
                },
                android.widget.FrameLayout.LayoutParams(-1, -1)
            )
        }
    }
}

/** Two-line text block: primary (white, medium) + secondary (grey). */
internal fun Context.iosTextColumn(
    title: String,
    subtitle: String?,
    scale: Float,
    titleColor: Int = Color.WHITE
): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    gravity = Gravity.CENTER_VERTICAL
    addView(iosText(title, (15f * scale).coerceIn(12f, 18f), titleColor, IOSType.MEDIUM))
    if (!subtitle.isNullOrBlank()) {
        addView(
            iosText(subtitle, 12.5f, IslandColors.TEXT_SECONDARY),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) }
        )
    }
}

internal fun Context.iosPill(label: String, bg: Int, fg: Int = Color.WHITE, iconView: View? = null): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(8), dp(16), dp(8))
        background = rounded(bg, 50f)
        if (iconView != null) {
            addView(iconView, LinearLayout.LayoutParams(dp(13), dp(13)).apply { rightMargin = dp(6) })
        }
        addView(iosText(label, 13f, fg, IOSType.MEDIUM))
    }

/** Standard iOS expanded padding. */
internal fun Context.applyIosPadding(parent: LinearLayout) =
    parent.setPadding(dp(20), dp(16), dp(20), dp(16))

/** Small rounded status chip (Confirmed, Delayed, Gate B12 ...). */
internal fun Context.iosChip(label: String, color: Int): TextView =
    iosText(label, 11.5f, color, IOSType.MEDIUM).apply {
        setPadding(dp(10), dp(4), dp(10), dp(4))
        background = rounded(tint(color, 46), 50f)
    }

/** Standard header: tinted badge, title/subtitle column, optional trailing view. */
internal fun Context.iosHeaderRow(
    symbol: String,
    accent: Int,
    title: String,
    subtitle: String?,
    scale: Float,
    trailing: View? = null
): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    addView(iosBadge(symbol, accent, 44, 19f))
    addView(
        iosTextColumn(title, subtitle, scale),
        LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(12); rightMargin = dp(8) }
    )
    if (trailing != null) addView(trailing)
}

/** Horizontal row of chips with spacing. */
internal fun Context.iosChipRow(vararg chips: TextView): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        chips.forEachIndexed { i, chip ->
            addView(chip, LinearLayout.LayoutParams(-2, -2).apply { if (i > 0) leftMargin = dp(6) })
        }
    }


/** iOS-style contact avatar: grey gradient circle with the first letter of [name]. */
internal fun Context.iosAvatar(name: String, sizeDp: Int): View {
    val letter = name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString()
    if (letter == null) {
        return iosBadge("\u260E", IslandColors.GREEN, sizeDp, 19f)
    }
    return TextView(this).apply {
        text = letter
        textSize = sizeDp * 0.42f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        includeFontPadding = false
        typeface = Typeface.create(IOSType.MEDIUM, Typeface.NORMAL)
        background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFFA5A5AB.toInt(), 0xFF6D6D73.toInt())
        ).apply { shape = GradientDrawable.OVAL }
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    }
}

/** Press feedback: shrinks slightly while held, springs back on release. Click still works. */
@android.annotation.SuppressLint("ClickableViewAccessibility")
internal fun <T : View> T.withPressScale(pressed: Float = 0.86f): T {
    setOnTouchListener { v, event ->
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN ->
                v.animate().scaleX(pressed).scaleY(pressed).setDuration(70L).start()
            android.view.MotionEvent.ACTION_UP,
            android.view.MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(180L)
                    .setInterpolator(android.view.animation.OvershootInterpolator(2.2f)).start()
        }
        false
    }
    return this
}
