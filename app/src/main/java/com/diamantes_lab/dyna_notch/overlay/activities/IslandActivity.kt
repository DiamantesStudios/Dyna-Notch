package com.diamantes_lab.dyna_notch.overlay.activities

import com.diamantes_lab.dyna_notch.IslandEventContract

/** Activity as received by the overlay (moved unchanged from IslandOverlayService). */
internal data class IslandActivity(
    val id: String,
    val type: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val progress: Float,
    val indeterminate: Boolean,
    val artworkUri: String?,
    val startedAt: Long,
    val updatedAt: Long,
    val priority: Int,
    val ongoing: Boolean,
    val state: String = IslandEventContract.STATE_ACTIVE,
    /** App that owns this activity; hold the island to open it. Empty = none. */
    val sourcePackage: String = "",
    /** Track length in ms (media); 0 = unknown. */
    val durationMs: Long = 0L
)
