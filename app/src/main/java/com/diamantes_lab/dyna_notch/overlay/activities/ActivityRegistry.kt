package com.diamantes_lab.dyna_notch.overlay.activities

import android.content.Context
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.overlay.activities.transit.TransitModule
import com.diamantes_lab.dyna_notch.overlay.activities.flight.FlightModule
import com.diamantes_lab.dyna_notch.overlay.activities.booking.BookingModule
import com.diamantes_lab.dyna_notch.overlay.activities.shazam.ShazamModule
import com.diamantes_lab.dyna_notch.overlay.activities.payment.PaymentModule
import com.diamantes_lab.dyna_notch.overlay.activities.flipper.FlipperModule
import com.diamantes_lab.dyna_notch.overlay.activities.battery.BatteryModule
import com.diamantes_lab.dyna_notch.overlay.activities.call.CallModule
import com.diamantes_lab.dyna_notch.overlay.activities.unlock.UnlockModule
import com.diamantes_lab.dyna_notch.overlay.activities.device.AudioDeviceModule
import com.diamantes_lab.dyna_notch.overlay.activities.device.CastModule
import com.diamantes_lab.dyna_notch.overlay.activities.device.SportsModule
import com.diamantes_lab.dyna_notch.overlay.activities.generic.GenericModule
import com.diamantes_lab.dyna_notch.overlay.activities.hotspot.HotspotModule
import com.diamantes_lab.dyna_notch.overlay.activities.map.MapModule
import com.diamantes_lab.dyna_notch.overlay.activities.music.MusicModule
import com.diamantes_lab.dyna_notch.overlay.activities.notification.NotificationModule
import com.diamantes_lab.dyna_notch.overlay.activities.screenrecord.ScreenRecordModule
import com.diamantes_lab.dyna_notch.overlay.activities.transport.DownloadModule
import com.diamantes_lab.dyna_notch.overlay.activities.transport.RideDeliveryModule
import com.diamantes_lab.dyna_notch.overlay.activities.timer.TimerModule
import com.diamantes_lab.dyna_notch.overlay.activities.update.UpdateModule

/**
 * Decides which module renders / sizes / previews an activity type.
 * Order matters: specific modules first, [GenericModule] as the fallback.
 *
 * Add a module here to take over a type.
 */
internal object ActivityRegistry {
    private val modules: List<IslandActivityModule> = listOf(
        TimerModule,
        ScreenRecordModule,
        RideDeliveryModule,
        DownloadModule,
        BatteryModule,
        SportsModule,
        CastModule,
        AudioDeviceModule,
        UnlockModule,
        CallModule,
        MapModule,
        MusicModule,
        NotificationModule,
        TransitModule,
        FlightModule,
        BookingModule,
        ShazamModule,
        PaymentModule,
        FlipperModule,
        HotspotModule,
        UpdateModule,
        GenericModule
    )

    fun moduleFor(type: String): IslandActivityModule? =
        modules.firstOrNull { it.handles(type) }

    fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        moduleFor(type)?.expandedHeightDp(type, hasSecondary)

    fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost = NoHost
    ): Boolean {
        val module = moduleFor(activity.type) ?: return false
        module.renderExpanded(context, parent, activity, scale, host)
        return true
    }

    fun sampleFor(type: String): IslandActivity? = moduleFor(type)?.sample(type)
}
