package com.diamantes_lab.dyna_notch.overlay.activities.flipper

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
 * Flipper Zero companion app. Its notification is a persistent connection notification, so the
 * priority is low (any other activity wins) and progress is shown when the app reports it.
 */
internal object FlipperDetector : NotificationActivityDetector {
    override fun detect(signal: NotificationSignal): DetectedActivity? {
        if (!signal.packageName.contains("flipper")) return null
        val busy = !signal.indeterminate || IslandParse.has(
            signal.combined, "sync", "updat", "install", "transfer", "download", "upload"
        )
        return signal.toActivity(IslandEventContract.EVENT_FLIPPER, if (busy) 75 else 35)
    }
}
