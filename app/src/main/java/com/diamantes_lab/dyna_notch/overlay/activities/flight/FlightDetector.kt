package com.diamantes_lab.dyna_notch.overlay.activities.flight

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


/** Any flight app: known trackers/airlines by package, or flight-style text from any app. */
internal object FlightDetector : NotificationActivityDetector {
    private val knownPackages = listOf(
        "flightradar24", "flightaware", "skyscanner", "flightstats", "tripit", "kayak",
        "airline", "airways", "airasia", "cebupac", "flight", "aero", "jetstar", "scoot"
    )
    private val keywords = listOf(
        "boarding", "gate", "terminal", "departs", "departure", "arrival", "arrives", "delayed",
        "check-in", "check in", "baggage", "on time", "landed", "cancelled", "now boarding"
    )

    override fun detect(signal: NotificationSignal): DetectedActivity? {
        val c = signal.combined
        val hits = keywords.count { c.contains(it) }
        val known = knownPackages.any { signal.packageName.contains(it) }
        val mentionsFlight = c.contains("flight")

        val match = (known && hits >= 1) || (mentionsFlight && hits >= 1) || hits >= 3
        if (!match || !signal.isFresh(12 * 60 * 60 * 1000L)) return null
        return signal.toActivity(IslandEventContract.EVENT_FLIGHT, 93, forceIndeterminate = true)
    }
}
