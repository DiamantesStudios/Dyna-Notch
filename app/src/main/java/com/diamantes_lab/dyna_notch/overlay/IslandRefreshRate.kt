package com.diamantes_lab.dyna_notch.overlay

import android.content.Context
import android.content.SharedPreferences
import android.hardware.display.DisplayManager
import android.view.Display

/**
 * Island refresh-rate setting. 0 = Auto (follow the display). Any other value caps the
 * island's spring/animation loop to that many frames per second and hints the system to
 * run the overlay window at that rate.
 */
internal object IslandRefreshRate {
    const val KEY = "island_refresh_rate"
    const val KEY_IGNORE_LIMIT = "island_ignore_fps_limit"
    const val AUTO = 0
    private const val FALLBACK_MAX_HZ = 165f

    val options: List<Int> = listOf(AUTO, 60, 90, 120, 165)

    fun read(prefs: SharedPreferences): Int =
        prefs.getInt(KEY, AUTO).takeIf { it in options } ?: AUTO

    /** Minimum time between animation frames for [fps], or 0 for Auto. */
    fun minFrameIntervalNanos(fps: Int): Long =
        if (fps <= 0) 0L else 1_000_000_000L / fps

    /** "Ignore FPS limit": no cap, and the window asks for the display's maximum rate. */
    fun readIgnoreLimit(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY_IGNORE_LIMIT, false)

    /** Highest refresh rate the display reports (falls back to 165 if it can't be read). */
    fun maxDisplayHz(context: Context): Float = try {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        dm.getDisplay(Display.DEFAULT_DISPLAY).supportedModes.maxOf { it.refreshRate }
    } catch (_: Exception) {
        FALLBACK_MAX_HZ
    }
}
