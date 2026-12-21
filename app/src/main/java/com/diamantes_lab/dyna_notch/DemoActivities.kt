package com.diamantes_lab.dyna_notch

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import com.diamantes_lab.dyna_notch.overlay.activities.ActivityRegistry

/**
 * "Try it": sends a sample activity to the REAL island through the same broadcast the listener
 * uses, then removes it again. Tests look, animation and layout; it does not test detection.
 */
internal object DemoActivities {
    private val handler = Handler(Looper.getMainLooper())
    private val pendingRemovals = mutableMapOf<String, Runnable>()

    fun hasDemo(type: String): Boolean = ActivityRegistry.sampleFor(type) != null

    /** @return false when there is no sample for [type]. */
    fun trigger(context: Context, type: String, durationMs: Long = 9_000L): Boolean {
        val sample = ActivityRegistry.sampleFor(type) ?: return false
        val app = context.applicationContext
        val id = "demo:$type"
        val now = System.currentTimeMillis()

        val startedAt = when (type) {
            IslandEventContract.EVENT_CALLS,
            IslandEventContract.EVENT_STOPWATCH -> now - 84_000L
            else -> sample.startedAt
        }

        app.sendBroadcast(
            Intent(IslandEventContract.ACTION_ACTIVITY_UPDATE).apply {
                setPackage(app.packageName)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, id)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_TYPE, type)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_TITLE, sample.title)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_SUBTITLE, sample.subtitle)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_DESCRIPTION, sample.description)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_PROGRESS, sample.progress.coerceIn(0f, 1f))
                putExtra(IslandEventContract.EXTRA_ACTIVITY_INDETERMINATE, sample.indeterminate)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_STARTED_AT, startedAt)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_UPDATED_AT, now)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_PRIORITY, 95)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ONGOING, true)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_STATE, sample.state)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_DURATION_MS, sample.durationMs)
                if (!sample.artworkUri.isNullOrBlank()) {
                    putExtra(IslandEventContract.EXTRA_ACTIVITY_ARTWORK_URI, sample.artworkUri)
                }
            }
        )

        pendingRemovals.remove(id)?.let(handler::removeCallbacks)
        val removal = Runnable {
            pendingRemovals.remove(id)
            app.sendBroadcast(
                Intent(IslandEventContract.ACTION_ACTIVITY_REMOVE).apply {
                    setPackage(app.packageName)
                    putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, id)
                }
            )
        }
        pendingRemovals[id] = removal
        handler.postDelayed(removal, durationMs)
        return true
    }
}
