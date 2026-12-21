package com.diamantes_lab.dyna_notch.overlay.activities.timer

import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.DetectedActivity
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationActivityDetector
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationSignal

/**
 * Detects clock-app timers and stopwatches from notifications. Rules and
 * priorities are unchanged from IslandEventListener. Timer is checked before
 * stopwatch, as before.
 */
internal object TimerDetector : NotificationActivityDetector {

    override fun detect(signal: NotificationSignal): DetectedActivity? {
        val combined = signal.combined

        val timerPackage =
            signal.packageName.contains("deskclock") ||
                    signal.packageName.contains("clock")

        if (
            combined.contains("timer") ||
            combined.contains("countdown") ||
            (timerPackage && combined.contains("remaining"))
        ) {
            return signal.toActivity(
                IslandEventContract.EVENT_TIMER,
                90,
                forceIndeterminate = true
            )
        }

        if (
            combined.contains("stopwatch") ||
            (timerPackage && combined.contains("stop watch"))
        ) {
            return signal.toActivity(
                IslandEventContract.EVENT_STOPWATCH,
                85,
                forceIndeterminate = true
            )
        }

        return null
    }
}
