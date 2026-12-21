package com.diamantes_lab.dyna_notch.overlay.activities

import com.diamantes_lab.dyna_notch.IslandEventContract

/** Activity as produced by detectors, before it is broadcast (moved from IslandEventListener). */
internal data class DetectedActivity(
    val type: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val progress: Float = 0f,
    val indeterminate: Boolean = true,
    val startedAt: Long = 0L,
    val priority: Int = 50,
    val state: String = IslandEventContract.STATE_ACTIVE,
    val durationMs: Long = 0L
)

/**
 * Pre-parsed notification fields shared by all notification-based detectors,
 * so each detector only contains its own matching rules.
 */
internal data class NotificationSignal(
    val packageName: String, // lowercase
    val combined: String,    // lowercase title/text/bigText/subText/ticker
    val progressMax: Int,
    val progress: Float,     // normalized 0..1
    val indeterminate: Boolean,
    val startedAt: Long,
    val title: String,
    val subtitle: String,
    val description: String,
    val ongoing: Boolean = false,
    val postTime: Long = 0L
) {
    /** One-off notifications (payments, results) only count while fresh; ongoing ones always do. */
    fun isFresh(maxAgeMs: Long): Boolean =
        ongoing || postTime == 0L || System.currentTimeMillis() - postTime <= maxAgeMs

    fun toActivity(
        type: String,
        priority: Int,
        forceIndeterminate: Boolean = false
    ) = DetectedActivity(
        type = type,
        title = title,
        subtitle = subtitle,
        description = description,
        progress = progress,
        indeterminate = forceIndeterminate || indeterminate,
        startedAt = startedAt,
        priority = priority
    )
}

/** Detector for activities derived from a posted notification. Detection only: no UI. */
internal interface NotificationActivityDetector {
    fun detect(signal: NotificationSignal): DetectedActivity?
}
