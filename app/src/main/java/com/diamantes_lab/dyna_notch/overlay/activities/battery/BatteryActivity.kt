package com.diamantes_lab.dyna_notch.overlay.activities.battery

import android.content.Context
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.components.renderBatteryExpanded

/**
 * Charging / Low battery as structured activities. The real events are legacy (battery receiver),
 * but "Try it" and previews send these, so they must use the same battery card.
 */
internal object BatteryModule : IslandActivityModule {
    override fun handles(type: String) =
        type == IslandEventContract.EVENT_CHARGING || type == IslandEventContract.EVENT_BATTERY

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? = 108f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderBatteryExpanded(
        parent,
        activity.type,
        if (activity.progress > 0f) (activity.progress * 100f).toInt() else null
    )

    override fun sample(type: String): IslandActivity {
        val low = type == IslandEventContract.EVENT_BATTERY
        val now = System.currentTimeMillis()
        return IslandActivity(
            id = "sample:$type",
            type = type,
            title = if (low) "Low Battery" else "Charging",
            subtitle = "",
            description = "",
            progress = if (low) 0.15f else 0.76f,
            indeterminate = false,
            artworkUri = null,
            startedAt = now,
            updatedAt = now,
            priority = 50,
            ongoing = true
        )
    }
}
