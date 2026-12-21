package com.diamantes_lab.dyna_notch.overlay.activities.timer

import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.IslandStyle
import com.diamantes_lab.dyna_notch.overlay.activities.hyperos.renderHyperTimer
import com.diamantes_lab.dyna_notch.overlay.components.*
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.components.createText
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.formatElapsed
import com.diamantes_lab.dyna_notch.overlay.components.setTextAppearance

/** Timer / stopwatch module (detection: TimerDetector, samples: TimerSamples). */
internal object TimerModule : IslandActivityModule {
    override fun handles(type: String) =
        type == IslandEventContract.EVENT_TIMER ||
                type == IslandEventContract.EVENT_STOPWATCH

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        if (hasSecondary) 136f else 104f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) {
        if (IslandStyle.isHyper(context)) context.renderHyperTimer(parent, activity, scale)
        else context.renderTimerActivity(parent, activity, scale)
    }

    override fun sample(type: String): IslandActivity =
        if (type == IslandEventContract.EVENT_STOPWATCH) TimerSamples.stopwatch()
        else TimerSamples.timer()
}

/**
 * Expanded Timer / Stopwatch layout, moved unchanged from
 * IslandOverlayService.renderTimerActivity. [scale] is the module size pref.
 */
internal fun Context.renderTimerActivity(
    parent: LinearLayout,
    activity: IslandActivity,
    scale: Float
) {
    applyIosPadding(parent)
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val isStopwatch = activity.type == IslandEventContract.EVENT_STOPWATCH
    row.addView(iosBadge(if (isStopwatch) "\u23F1" else "\u25F7", IslandColors.AMBER, 44, 20f))
    row.addView(
        iosTextColumn(activity.title, activity.subtitle, scale),
        LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(12); rightMargin = dp(8) }
    )
    val readout = when {
        activity.description.isNotBlank() -> activity.description
        isStopwatch && activity.startedAt > 0L -> formatElapsed(activity.startedAt)
        else -> if (isStopwatch) "00:00" else "Running"
    }
    // Big light numerals, like the iOS timer Live Activity.
    row.addView(iosText(readout, 26f, IslandColors.AMBER, IOSType.LIGHT, tabular = true))
    parent.addView(row)
}
