package com.diamantes_lab.dyna_notch.overlay.activities.device

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.components.BatteryGlyphView
import com.diamantes_lab.dyna_notch.overlay.components.EventIconDrawable
import com.diamantes_lab.dyna_notch.overlay.components.IOSType
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.components.applyIosPadding
import com.diamantes_lab.dyna_notch.overlay.components.createDot
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.formatElapsed
import com.diamantes_lab.dyna_notch.overlay.components.iosText

private fun makeSample(type: String, title: String, subtitle: String, description: String, started: Long = 0L) =
    IslandActivity(
        id = "sample:$type",
        type = type,
        title = title,
        subtitle = subtitle,
        description = description,
        progress = 0f,
        indeterminate = true,
        artworkUri = null,
        startedAt = started,
        updatedAt = System.currentTimeMillis(),
        priority = 50,
        ongoing = true
    )

// ------------------------------------------------------------------ Sports

internal object SportsModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_SPORTS
    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? = 124f

    override fun renderExpanded(
        context: Context, parent: LinearLayout, activity: IslandActivity, scale: Float, host: IslandHost
    ) = context.renderSports(parent, activity)

    override fun sample(type: String): IslandActivity =
        makeSample(type, "Lakers vs Celtics", "LIVE · 3rd Qtr 08:42", "102 - 98")
}

private val SCORE = Regex("(\\d{1,3})\\s*[-–:]\\s*(\\d{1,3})")
private val TEAMS = Regex("(.+?)\\s+(?:vs\\.?|v|-|–|@)\\s+(.+)", RegexOption.IGNORE_CASE)

internal fun Context.renderSports(parent: LinearLayout, activity: IslandActivity) {
    applyIosPadding(parent)
    val accent = IslandColors.RED
    val all = listOf(activity.title, activity.subtitle, activity.description).joinToString(" ")
    val score = SCORE.find(all)
    val teams = TEAMS.find(activity.title.replace(SCORE, "").trim())
    val status = listOf(activity.subtitle, activity.description)
        .map { it.replace(SCORE, "").trim() }.firstOrNull { it.isNotBlank() } ?: "Live"

    val top = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    top.addView(createDot(accent, 8))
    top.addView(
        iosText(status, 13f, accent, IOSType.MEDIUM),
        LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(7) }
    )
    top.addView(iosText("Sports", 12f, IslandColors.TEXT_SECONDARY))
    parent.addView(top)

    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    if (score != null && teams != null) {
        fun teamBlock(name: String, points: String, end: Boolean) = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (end) Gravity.END else Gravity.START
            addView(iosText(points, 34f, Color.WHITE, IOSType.MEDIUM, bold = true, tabular = true))
            addView(iosText(name.trim(), 13f, IslandColors.TEXT_SECONDARY))
        }
        row.addView(teamBlock(teams.groupValues[1], score.groupValues[1], false), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(iosText("–", 26f, IslandColors.TEXT_SECONDARY))
        row.addView(teamBlock(teams.groupValues[2], score.groupValues[2], true), LinearLayout.LayoutParams(0, -2, 1f))
    } else {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(iosText(activity.title.ifBlank { "Live score" }, 20f, Color.WHITE, IOSType.MEDIUM, bold = true))
        val sub = activity.description.ifBlank { activity.subtitle }
        if (sub.isNotBlank()) {
            col.addView(
                iosText(sub, 14f, IslandColors.TEXT_SECONDARY),
                LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(3) }
            )
        }
        row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
    }
    parent.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
}

// ------------------------------------------------------------- Screen cast

internal object CastModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_SCREEN_CAST
    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? = 104f

    override fun renderExpanded(
        context: Context, parent: LinearLayout, activity: IslandActivity, scale: Float, host: IslandHost
    ) = context.renderCast(parent, activity)

    override fun sample(type: String): IslandActivity =
        makeSample(type, "Casting screen", "Living Room TV", "", System.currentTimeMillis() - 95_000L)
}

internal fun Context.renderCast(parent: LinearLayout, activity: IslandActivity) {
    applyIosPadding(parent)
    val accent = IslandColors.BLUE
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    row.addView(iconRing(activity.type, accent, 48), LinearLayout.LayoutParams(dp(48), dp(48)))
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    col.addView(iosText(activity.title.ifBlank { "Casting screen" }, 17f, Color.WHITE, IOSType.MEDIUM, bold = true))
    val sub = activity.subtitle.ifBlank { activity.description }
    if (sub.isNotBlank()) {
        col.addView(
            iosText(sub, 13f, IslandColors.TEXT_SECONDARY),
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(2) }
        )
    }
    row.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14); rightMargin = dp(8) })
    if (activity.startedAt > 0L) {
        row.addView(iosText(formatElapsed(activity.startedAt), 18f, accent, IOSType.MEDIUM, tabular = true))
    }
    parent.addView(row)
}

// ------------------------------------------------------------ Audio device

internal object AudioDeviceModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_AUDIO
    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? = 108f

    override fun renderExpanded(
        context: Context, parent: LinearLayout, activity: IslandActivity, scale: Float, host: IslandHost
    ) = context.renderAudioDevice(
        parent,
        activity.title.ifBlank { "Audio device" },
        activity.subtitle.ifBlank { activity.description }
    )

    override fun sample(type: String): IslandActivity =
        makeSample(type, "AirPods Pro", "Connected · 82%", "")
}

private val PERCENT = Regex("(\\d{1,3})\\s*%")

/** Shared by the structured module and the legacy "audio device connected" event. */
internal fun Context.renderAudioDevice(parent: LinearLayout, name: String, detail: String) {
    applyIosPadding(parent)
    val accent = IslandColors.GREEN
    val percent = PERCENT.find("$name $detail")?.groupValues?.get(1)?.toIntOrNull()
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    row.addView(iconRing(IslandEventContract.EVENT_AUDIO, accent, 48), LinearLayout.LayoutParams(dp(48), dp(48)))
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    col.addView(iosText(name.replace(PERCENT, "").trim().ifBlank { "Audio device" }, 18f, Color.WHITE, IOSType.MEDIUM, bold = true))
    col.addView(
        iosText(detail.replace(PERCENT, "").trim(' ', '·', '-').ifBlank { "Connected" }, 13f, accent, IOSType.MEDIUM),
        LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(2) }
    )
    row.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14); rightMargin = dp(8) })
    if (percent != null) {
        val right = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        right.addView(BatteryGlyphView(this, percent, accent, 0xCCFFFFFF.toInt()), LinearLayout.LayoutParams(dp(34), dp(16)))
        right.addView(
            iosText("$percent%", 12f, accent, IOSType.MEDIUM, tabular = true),
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(3) }
        )
        row.addView(right)
    }
    parent.addView(row)
}

private fun Context.iconRing(type: String, accent: Int, sizeDp: Int): FrameLayout =
    FrameLayout(this).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor((accent and 0x00FFFFFF) or 0x22000000)
            setStroke(dp(2), accent)
        }
        addView(
            ImageView(context).apply {
                setImageDrawable(EventIconDrawable(type, accent))
                val pad = dp(sizeDp / 4)
                setPadding(pad, pad, pad, pad)
            },
            FrameLayout.LayoutParams(-1, -1)
        )
    }
