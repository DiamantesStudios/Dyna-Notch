package com.diamantes_lab.dyna_notch.overlay.activities.map

import android.app.Notification
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView

/**
 * Navigation notification helpers (detection side only, no rendering).
 * Google Maps / Waze turn-by-turn notifications are usually ongoing and built with custom
 * RemoteViews, so EXTRA_TITLE / EXTRA_TEXT are often empty and the turn text never contains
 * the old keyword list ("turn left", "route"...). That is why only alerts like
 * "traffic on your route" used to reach the Island.
 */
internal object NavigationNotifications {
    private val distance = Regex("""\b\d+(?:[.,]\d+)?\s*(?:km|mi|ft|yd|m)\b""", RegexOption.IGNORE_CASE)

    private val keywords = listOf(
        "turn left", "turn right", "continue straight", "continue on", "take the exit",
        "arriving at", "arrive at", "destination", "route", "navigation",
        "head north", "head south", "head east", "head west", "keep left", "keep right",
        "slight left", "slight right", "roundabout", "u-turn", "merge", "eta"
    )

    fun isNavigationPackage(packageName: String): Boolean =
        packageName.contains("google.android.apps.maps") || packageName.contains("waze")

    /** [combined] is lowercase title/text/subText/ticker; [ongoing] is FLAG_ONGOING_EVENT. */
    fun looksLikeNavigation(combined: String, ongoing: Boolean): Boolean =
        ongoing || keywords.any { combined.contains(it) } || distance.containsMatchIn(combined)

    /**
     * Visible text of a custom-layout notification, in view order (e.g. ["250 m", "Rizal Ave",
     * "12 min · 4.2 km"]). Empty if the notification has no readable RemoteViews.
     */
    @Suppress("DEPRECATION")
    fun remoteTexts(context: Context, notification: Notification): List<String> {
        val candidates = listOfNotNull(notification.bigContentView, notification.contentView)
        for (views in candidates) {
            try {
                val root = views.apply(context, FrameLayout(context))
                val out = LinkedHashSet<String>()
                collect(root, out)
                if (out.isNotEmpty()) return out.toList()
            } catch (_: Throwable) {
                // Package resources not loadable: fall through to the next candidate.
            }
        }
        return emptyList()
    }

    private fun collect(view: View, out: MutableSet<String>) {
        if (view is TextView) {
            val value = view.text?.toString()?.trim().orEmpty()
            if (value.isNotBlank()) out.add(value)
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) collect(view.getChildAt(i), out)
        }
    }
}
