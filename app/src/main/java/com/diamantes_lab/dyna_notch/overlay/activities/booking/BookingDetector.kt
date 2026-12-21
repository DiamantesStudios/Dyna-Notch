package com.diamantes_lab.dyna_notch.overlay.activities.booking

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.DetectedActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.activities.IslandParse
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationActivityDetector
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationSignal
import com.diamantes_lab.dyna_notch.overlay.components.*


/** Booking / reservation apps (Booking.com, Airbnb, Agoda, Expedia, Klook...) and booking-style text. */
internal object BookingDetector : NotificationActivityDetector {
    private val knownPackages = listOf(
        "com.booking", "airbnb", "agoda", "expedia", "hotels.com", "tripadvisor", "traveloka",
        "klook", "ctrip", "opentable", "vrbo", "hostelworld", "trip.com"
    )
    private val words = listOf(
        "booking", "reservation", "reserved", "check-in", "check in", "check-out", "your stay",
        "confirmation", "itinerary", "confirmed"
    )

    override fun detect(signal: NotificationSignal): DetectedActivity? {
        val hits = words.count { signal.combined.contains(it) }
        val known = knownPackages.any { signal.packageName.contains(it) }
        val match = (known && hits >= 1) || hits >= 2
        // One-off confirmations should not stick on the Island forever.
        if (!match || !signal.isFresh(30 * 60 * 1000L)) return null
        return signal.toActivity(IslandEventContract.EVENT_BOOKING, 60, forceIndeterminate = true)
    }
}
