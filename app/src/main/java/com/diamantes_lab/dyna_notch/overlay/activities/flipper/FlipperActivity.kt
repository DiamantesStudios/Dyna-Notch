package com.diamantes_lab.dyna_notch.overlay.activities.flipper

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

internal object FlipperModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_FLIPPER

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        112f + if (hasSecondary) 32f else 0f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderFlipperActivity(parent, activity, scale)

    override fun sample(type: String): IslandActivity = FlipperSamples.activity()
}

internal object FlipperSamples {
    fun activity() = IslandActivity(
        id = "sample:flipper",
        type = IslandEventContract.EVENT_FLIPPER,
        title = "Flipper Zero",
        subtitle = "Syncing firmware \u2022 68%",
        description = "Connected over Bluetooth",
        progress = 0.68f,
        indeterminate = false,
        artworkUri = null,
        startedAt = 0L,
        updatedAt = System.currentTimeMillis(),
        priority = 75,
        ongoing = true
    )
}

/** Flipper card: device + status, with a progress bar when the app reports progress. */
internal fun Context.renderFlipperActivity(parent: LinearLayout, activity: IslandActivity, scale: Float) {
    applyIosPadding(parent)
    parent.addView(
        iosHeaderRow(
            ActivityModuleRegistryAccess.symbol(IslandEventContract.EVENT_FLIPPER),
            IslandColors.ORANGE,
            activity.title.ifBlank { "Flipper Zero" },
            activity.subtitle.ifBlank { activity.description.ifBlank { "Connected" } },
            scale
        )
    )
    if (!activity.indeterminate && activity.progress > 0f) {
        parent.addView(
            createProgress(activity.progress, false, IslandColors.ORANGE),
            LinearLayout.LayoutParams(-1, dp(5)).apply { topMargin = dp(14) }
        )
    }
}
