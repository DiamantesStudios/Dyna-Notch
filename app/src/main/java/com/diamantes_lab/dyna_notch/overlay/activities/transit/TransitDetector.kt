package com.diamantes_lab.dyna_notch.overlay.activities.transit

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


/**
 * Transit apps (Citymapper, Transit, Moovit...) and Google Maps in transit mode.
 * Maps is only taken when the text is about buses/trains, never for turn-by-turn.
 */
internal object TransitDetector : NotificationActivityDetector {
    private val transitPackages = listOf(
        "citymapper", "thetransitapp", "transitapp", "tranzmate", "moovit", "trafi", "rome2rio"
    )
    private val strongWords = listOf(
        "bus ", "train", "metro", "subway", "tram", "ferry", "platform", "next stop",
        "transit", "mrt", "lrt", "jeepney", "arrives in", "departs in"
    )
    private val turnWords = listOf("turn left", "turn right", "continue straight", "continue on", "head ")

    override fun detect(signal: NotificationSignal): DetectedActivity? {
        val combined = signal.combined
        val knownTransitApp = transitPackages.any { signal.packageName.contains(it) }
        val maps = signal.packageName.contains("google.android.apps.maps")

        val match = when {
            knownTransitApp -> signal.ongoing || strongWords.any { combined.contains(it) }
            maps -> strongWords.any { combined.contains(it) } && turnWords.none { combined.contains(it) }
            else -> false
        }
        if (!match) return null
        return signal.toActivity(IslandEventContract.EVENT_TRANSIT, 92, forceIndeterminate = true)
    }
}
