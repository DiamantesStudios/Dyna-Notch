package com.diamantes_lab.dyna_notch.overlay.activities.timer

import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity

/** Sample activities so the same renderer can drive in-app previews (phase 5). */
internal object TimerSamples {
    fun timer(now: Long = System.currentTimeMillis()) = IslandActivity(
        id = "sample:timer",
        type = IslandEventContract.EVENT_TIMER,
        title = "Timer",
        subtitle = "Kitchen",
        description = "04:32",
        progress = 0f,
        indeterminate = true,
        artworkUri = null,
        startedAt = 0L,
        updatedAt = now,
        priority = 90,
        ongoing = true
    )

    fun stopwatch(now: Long = System.currentTimeMillis()) = IslandActivity(
        id = "sample:stopwatch",
        type = IslandEventContract.EVENT_STOPWATCH,
        title = "Stopwatch",
        subtitle = "",
        description = "",
        progress = 0f,
        indeterminate = true,
        artworkUri = null,
        startedAt = now - 34_000L,
        updatedAt = now,
        priority = 85,
        ongoing = true
    )
}
