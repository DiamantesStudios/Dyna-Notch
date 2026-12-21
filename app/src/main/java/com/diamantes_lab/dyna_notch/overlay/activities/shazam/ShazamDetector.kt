package com.diamantes_lab.dyna_notch.overlay.activities.shazam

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


/** Shazam / Auto Shazam notifications: "listening" state and found-song results. */
internal object ShazamDetector : NotificationActivityDetector {
    override fun detect(signal: NotificationSignal): DetectedActivity? {
        if (!signal.packageName.contains("shazam")) return null
        val listening = signal.combined.contains("listening")
        // A found-song result lingers in the shade, so only show it briefly.
        if (!listening && !signal.isFresh(3 * 60 * 1000L)) return null
        return signal.toActivity(
            IslandEventContract.EVENT_SHAZAM,
            if (listening) 88 else 80,
            forceIndeterminate = true
        )
    }
}
