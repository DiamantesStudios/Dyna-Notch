package com.diamantes_lab.dyna_notch.overlay.activities.booking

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

internal object BookingModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_BOOKING

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        112f + if (hasSecondary) 32f else 0f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderBookingActivity(parent, activity, scale)

    override fun sample(type: String): IslandActivity = BookingSamples.activity()
}

internal object BookingSamples {
    fun activity() = IslandActivity(
        id = "sample:booking",
        type = IslandEventContract.EVENT_BOOKING,
        title = "Seaside Hotel, Cebu",
        subtitle = "Check-in tomorrow • 2 nights",
        description = "Your booking is confirmed",
        progress = 0f,
        indeterminate = true,
        artworkUri = null,
        startedAt = 0L,
        updatedAt = System.currentTimeMillis(),
        priority = 60,
        ongoing = true
    )
}

/** Booking card: place/trip on top, status chip below. */
internal fun Context.renderBookingActivity(parent: LinearLayout, activity: IslandActivity, scale: Float) {
    applyIosPadding(parent)
    val all = listOf(activity.title, activity.subtitle, activity.description).joinToString(" • ")
    parent.addView(
        iosHeaderRow(
            ActivityModuleRegistryAccess.symbol(IslandEventContract.EVENT_BOOKING),
            IslandColors.AMBER,
            activity.title,
            activity.subtitle.ifBlank { activity.description },
            scale
        )
    )
    val chip = when {
        IslandParse.has(all, "cancel") -> iosChip("Cancelled", IslandColors.RED)
        IslandParse.has(all, "confirm") -> iosChip("Confirmed", IslandColors.GREEN)
        IslandParse.has(all, "check-out") -> iosChip("Check-out", IslandColors.CYAN)
        IslandParse.has(all, "check-in", "check in") -> iosChip("Check-in", IslandColors.BLUE)
        else -> iosChip("Reservation", IslandColors.AMBER)
    }
    parent.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(12) })
}
