package com.diamantes_lab.dyna_notch.overlay

import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.ActivityRegistry

/**
 * Single source of truth for expanded Island size. Used by the overlay service AND
 * the in-app previews, so every module previews at the size it really gets.
 */
internal object IslandGeometry {
    // Per-activity size overrides (0 / missing = automatic).
    const val CW = "cw"
    const val CH = "ch"
    const val EW = "ew"
    const val EH = "eh"
    const val ER = "er"
    const val CR = "cr"

    fun key(type: String, field: String) = "activity_${type}_geo_$field"

    fun override(prefs: android.content.SharedPreferences, type: String?, field: String): Float? =
        if (type == null) null else prefs.getFloat(key(type, field), 0f).takeIf { it > 0f }

    fun expandedHeightDp(type: String?, hasSecondary: Boolean): Float {
        val h = when (type) {
            null -> 108f
            else -> ActivityRegistry.expandedHeightDp(type, hasSecondary) ?: 108f
        }
        return h.coerceIn(104f, 220f)
    }

    fun expandedWidthDp(screenWidthDp: Float, compactWidthDp: Float, notchMode: Boolean): Float =
        if (notchMode) screenWidthDp.coerceAtLeast(compactWidthDp)
        else minOf(360f, screenWidthDp - 20f).coerceAtLeast(compactWidthDp)

    fun expandedRadiusDp(islandRadiusDp: Float): Float =
        islandRadiusDp.coerceIn(26f, 38f)
}
