package com.diamantes_lab.dyna_notch.overlay.activities.transit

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

internal object TransitModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_TRANSIT

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        112f + if (hasSecondary) 32f else 0f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderTransitActivity(parent, activity, scale)

    override fun sample(type: String): IslandActivity = TransitSamples.activity()
}

internal object TransitSamples {
    fun activity() = IslandActivity(
        id = "sample:transit",
        type = IslandEventContract.EVENT_TRANSIT,
        title = "Bus 12 to Downtown",
        subtitle = "Stop: Rizal Ave • Platform 2",
        description = "Arrives in 4 min",
        progress = 0f,
        indeterminate = true,
        artworkUri = null,
        startedAt = 0L,
        updatedAt = System.currentTimeMillis(),
        priority = 92,
        ongoing = true
    )
}

/** Transit card: route + stop on the left, big "N min" countdown on the right. */
internal fun Context.renderTransitActivity(parent: LinearLayout, activity: IslandActivity, scale: Float) {
    applyIosPadding(parent)
    val minutes = IslandParse.minutes(activity.title, activity.subtitle, activity.description)
    val trailing = minutes?.let {
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
            addView(iosText(it, 26f, IslandColors.CYAN, IOSType.LIGHT, tabular = true))
            addView(iosText("min", 11f, IslandColors.TEXT_SECONDARY))
        }
    }
    parent.addView(
        iosHeaderRow(
            ActivityModuleRegistryAccess.symbol(IslandEventContract.EVENT_TRANSIT),
            IslandColors.CYAN,
            activity.title,
            activity.subtitle.ifBlank { activity.description },
            scale,
            trailing
        )
    )
}
