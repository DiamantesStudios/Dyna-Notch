package com.diamantes_lab.dyna_notch.overlay.activities.call

import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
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
import com.diamantes_lab.dyna_notch.overlay.components.rounded
import com.diamantes_lab.dyna_notch.overlay.components.setTextAppearance

internal object CallModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_CALLS

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        if (hasSecondary) 140f else 108f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderCallActivity(parent, activity, scale)

    override fun sample(type: String): IslandActivity {
        val now = System.currentTimeMillis()
        return IslandActivity(
            id = "sample:calls",
            type = IslandEventContract.EVENT_CALLS,
            title = "Alex Rivera",
            subtitle = "Mobile",
            description = "",
            progress = 0f,
            indeterminate = true,
            artworkUri = null,
            startedAt = now - 84_000L,
            updatedAt = now,
            priority = 100,
            ongoing = true
        )
    }
}

/** Expanded call layout: contact avatar, name, live timer and a green call waveform. */
internal fun Context.renderCallActivity(
    parent: LinearLayout,
    activity: IslandActivity,
    scale: Float
) {
    parent.setPadding(dp(20), dp(16), dp(20), dp(16))
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val name = activity.title.ifBlank { "Phone call" }
    row.addView(iosAvatar(name, 48))
    row.addView(
        iosTextColumn(
            name,
            activity.subtitle.ifBlank { activity.description.ifBlank { "Phone" } },
            scale * 1.08f
        ),
        LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14); rightMargin = dp(10) }
    )

    val right = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }
    val timerText = if (activity.startedAt > 0L) formatElapsed(activity.startedAt) else "Active"
    right.addView(
        iosText(timerText, 18f, IslandColors.GREEN, IOSType.MEDIUM, tabular = true).apply {
            // Never shrink the timer to "..." when the row is tight.
            ellipsize = null
            gravity = Gravity.END
            minWidth = dp(52)
        }
    )
    right.addView(
        createWaveformBars(color = IslandColors.GREEN, barCount = 5, active = true),
        LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(6); gravity = Gravity.END }
    )
    row.addView(right)
    parent.addView(row)
}
