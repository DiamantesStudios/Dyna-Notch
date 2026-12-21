package com.diamantes_lab.dyna_notch.overlay.activities.flight

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.ActivityModuleRegistryAccess
import com.diamantes_lab.dyna_notch.overlay.activities.DetectedActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.activities.IslandParse
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationActivityDetector
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationSignal
import com.diamantes_lab.dyna_notch.overlay.components.*

internal object FlightModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_FLIGHT

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        136f + if (hasSecondary) 32f else 0f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderFlightActivity(parent, activity, scale)

    override fun sample(type: String): IslandActivity = FlightSamples.activity()
}

internal object FlightSamples {
    fun activity() = IslandActivity(
        id = "sample:flight",
        type = IslandEventContract.EVENT_FLIGHT,
        title = "MNL → SIN",
        subtitle = "PR 501 • Boarding",
        description = "Gate B12 • Terminal 3",
        progress = 0f,
        indeterminate = true,
        artworkUri = null,
        startedAt = 0L,
        updatedAt = System.currentTimeMillis(),
        priority = 93,
        ongoing = true
    )
}

/** Flight card: route/flight on top, status + gate + terminal chips below. */
internal fun Context.renderFlightActivity(parent: LinearLayout, activity: IslandActivity, scale: Float) {
    applyIosPadding(parent)
    val all = listOf(activity.title, activity.subtitle, activity.description).joinToString(" • ")
    val route = IslandParse.route(activity.title, activity.subtitle, activity.description)

    parent.addView(
        iosHeaderRow(
            ActivityModuleRegistryAccess.symbol(IslandEventContract.EVENT_FLIGHT),
            IslandColors.BLUE,
            route ?: activity.title,
            if (route != null) activity.subtitle.ifBlank { activity.title } else activity.subtitle.ifBlank { activity.description },
            scale
        )
    )

    val chips = ArrayList<android.widget.TextView>()
    when {
        IslandParse.has(all, "cancel") -> chips.add(iosChip("Cancelled", IslandColors.RED))
        IslandParse.has(all, "delay") -> chips.add(iosChip("Delayed", IslandColors.AMBER))
        IslandParse.has(all, "boarding") -> chips.add(iosChip("Boarding", IslandColors.GREEN))
        IslandParse.has(all, "landed") -> chips.add(iosChip("Landed", IslandColors.CYAN))
        IslandParse.has(all, "on time") -> chips.add(iosChip("On time", IslandColors.GREEN))
        IslandParse.has(all, "check-in", "check in") -> chips.add(iosChip("Check-in", IslandColors.BLUE))
        IslandParse.has(all, "depart") -> chips.add(iosChip("Departing", IslandColors.BLUE))
    }
    IslandParse.gate(all)?.let { chips.add(iosChip("Gate $it", IslandColors.TEXT_SECONDARY)) }
    IslandParse.terminal(all)?.let { chips.add(iosChip("Terminal $it", IslandColors.TEXT_SECONDARY)) }
    if (chips.isNotEmpty()) {
        parent.addView(
            iosChipRow(*chips.toTypedArray()),
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(14) }
        )
    }
}
