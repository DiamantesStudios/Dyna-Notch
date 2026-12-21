package com.diamantes_lab.dyna_notch.overlay.activities.shazam

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.ActivityModuleRegistryAccess
import com.diamantes_lab.dyna_notch.overlay.activities.DetectedActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.activities.IslandParse
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationActivityDetector
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationSignal
import com.diamantes_lab.dyna_notch.overlay.components.*
import android.content.Intent
import android.view.HapticFeedbackConstants

internal object ShazamModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_SHAZAM

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        112f + if (hasSecondary) 32f else 0f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderShazamActivity(parent, activity, scale)

    override fun sample(type: String): IslandActivity = ShazamSamples.activity()
}

internal object ShazamSamples {
    fun activity() = IslandActivity(
        id = "sample:shazam",
        type = IslandEventContract.EVENT_SHAZAM,
        title = "Midnight City",
        subtitle = "M83",
        description = "Song found",
        progress = 0f,
        indeterminate = true,
        artworkUri = null,
        startedAt = 0L,
        updatedAt = System.currentTimeMillis(),
        priority = 80,
        ongoing = true
    )
}

/** Shazam card: animated EQ while listening, song + artist + Open when found. */
internal fun Context.renderShazamActivity(parent: LinearLayout, activity: IslandActivity, scale: Float) {
    applyIosPadding(parent)
    val all = listOf(activity.title, activity.subtitle, activity.description).joinToString(" ")
    val listening = IslandParse.has(all, "listening")

    val trailing: android.view.View = if (listening) {
        createWaveformBars(color = IslandColors.BLUE, barCount = 5, active = true)
    } else {
        iosPill("Open", IslandColors.BLUE).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener {
                try {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    packageManager.getLaunchIntentForPackage("com.shazam.android")?.let {
                        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(it)
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    parent.addView(
        iosHeaderRow(
            ActivityModuleRegistryAccess.symbol(IslandEventContract.EVENT_SHAZAM),
            IslandColors.BLUE,
            if (listening) "Listening…" else activity.title,
            if (listening) "Shazam is identifying music" else activity.subtitle.ifBlank { activity.description },
            scale,
            trailing
        )
    )
}
