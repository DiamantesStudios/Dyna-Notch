package com.diamantes_lab.dyna_notch.overlay.components

import android.graphics.Color
import com.diamantes_lab.dyna_notch.IslandEventContract

/** Accent color per activity type (moved unchanged from IslandOverlayService). */
internal fun accentColorForType(type: String): Int = when (type) {
    IslandEventContract.EVENT_MEDIA -> IslandColors.AMBER
    IslandEventContract.EVENT_NOTIFICATIONS -> IslandColors.CYAN
    IslandEventContract.EVENT_CALLS -> IslandColors.GREEN
    IslandEventContract.EVENT_NAVIGATION -> IslandColors.GREEN
    IslandEventContract.EVENT_TIMER -> IslandColors.AMBER
    IslandEventContract.EVENT_STOPWATCH -> IslandColors.AMBER
    IslandEventContract.EVENT_CHARGING -> IslandColors.GREEN
    IslandEventContract.EVENT_BATTERY -> IslandColors.AMBER
    IslandEventContract.EVENT_DOWNLOAD,
    IslandEventContract.EVENT_FILE_TRANSFER -> IslandColors.CYAN
    IslandEventContract.EVENT_TRANSIT -> IslandColors.CYAN
    IslandEventContract.EVENT_FLIGHT -> IslandColors.BLUE
    IslandEventContract.EVENT_BOOKING -> IslandColors.AMBER
    IslandEventContract.EVENT_SHAZAM -> IslandColors.BLUE
    IslandEventContract.EVENT_PAYMENT -> IslandColors.GREEN
    IslandEventContract.EVENT_FLIPPER -> IslandColors.ORANGE
    IslandEventContract.EVENT_HOTSPOT -> IslandColors.TEAL
    IslandEventContract.EVENT_UPDATE -> IslandColors.BLUE
    else -> Color.WHITE
}
