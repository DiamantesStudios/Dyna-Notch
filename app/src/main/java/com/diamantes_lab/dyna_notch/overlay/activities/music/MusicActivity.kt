package com.diamantes_lab.dyna_notch.overlay.activities.music

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.IslandStyle
import com.diamantes_lab.dyna_notch.overlay.activities.hyperos.renderHyperMedia
import com.diamantes_lab.dyna_notch.overlay.components.*

internal object MusicModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_MEDIA

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        if (hasSecondary) 206f else 176f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) {
        if (IslandStyle.isHyper(context)) context.renderHyperMedia(parent, activity, scale, host)
        else context.renderMediaActivity(parent, activity, scale, host)
    }

    override fun sample(type: String): IslandActivity = MusicSamples.track()
}

internal object MusicSamples {
    fun track(paused: Boolean = false) = IslandActivity(
        id = "sample:media",
        type = IslandEventContract.EVENT_MEDIA,
        title = "Midnight City",
        subtitle = "M83",
        description = "Hurry Up, We're Dreaming",
        progress = 0.42f,
        indeterminate = false,
        artworkUri = ArtworkLoader.SAMPLE_URI,
        startedAt = 0L,
        updatedAt = System.currentTimeMillis(),
        priority = 75,
        ongoing = true,
        durationMs = 225_000L,
        state = if (paused) IslandEventContract.STATE_PAUSED else IslandEventContract.STATE_ACTIVE
    )
}

/** Album-art tile: real art when available, tinted music tile otherwise. */
internal fun Context.createArtworkView(artworkUri: String?, sizeDp: Int, radiusDp: Float): ImageView =
    ImageView(this).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        background = rounded(IslandColors.SURFACE_ELEVATED, radiusDp)
        clipToOutline = true
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))

        val pad = dp(sizeDp / 3)
        setImageDrawable(createPlayIcon(Color.WHITE))
        setPadding(pad, pad, pad, pad)

        ArtworkLoader.load(context, this, artworkUri) {
            setPadding(0, 0, 0, 0)
        }
    }

/** Expanded media player (iOS Dynamic Island Now Playing). Shared by overlay and previews. */
internal fun Context.renderMediaActivity(
    parent: LinearLayout,
    activity: IslandActivity,
    scale: Float,
    host: IslandHost
) {
    parent.setPadding(dp(18), dp(16), dp(18), dp(14))

    val isPaused = activity.state == IslandEventContract.STATE_PAUSED
    val waveformColor = if (isPaused) IslandColors.TEXT_SECONDARY else IslandColors.AMBER

    val topRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    topRow.addView(createArtworkView(activity.artworkUri, 62, 14f))

    val textCol = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    textCol.addView(
        iosText(
            activity.title.ifBlank { "Now Playing" },
            (16.5f * scale).coerceIn(13f, 19f),
            Color.WHITE,
            IOSType.MEDIUM
        )
    )
    val artistLine = activity.subtitle.ifBlank { activity.description }
    if (artistLine.isNotBlank()) {
        textCol.addView(
            iosText(artistLine, (13.5f * scale).coerceIn(11f, 15.5f), IslandColors.TEXT_SECONDARY),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) }
        )
    }
    topRow.addView(
        textCol,
        LinearLayout.LayoutParams(0, -2, 1f).apply {
            leftMargin = dp(14)
            rightMargin = dp(12)
        }
    )

    topRow.addView(createWaveformBars(color = waveformColor, barCount = 5, active = !isPaused))
    parent.addView(topRow)

    // Draggable scrubber: drag to seek. No made-up timestamps (the real position isn't sent).
    if (activity.indeterminate) {
        parent.addView(
            createProgress(activity.progress, true, Color.WHITE),
            LinearLayout.LayoutParams(-1, dp(4)).apply { topMargin = dp(16) }
        )
    } else {
        parent.addView(
            createSeekBar(activity.progress, Color.WHITE, onTouch = { host.onInteraction(it) }) { host.onMediaSeek(it, activity) },
            LinearLayout.LayoutParams(-1, dp(20)) // same total height as the old 4 dp bar + 16 dp gap, so the card does not grow
        )
        parent.addView(createMediaTimeRow(activity), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(1) })
    }

    fun button(icon: Drawable, sizeDp: Int, action: String): ImageView =
        ImageView(this).apply {
            setImageDrawable(icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            isClickable = true
            isFocusable = true
            setOnClickListener {
                try {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                } catch (_: Exception) {
                }
                host.onMediaTransport(action, activity)
            }
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }.withPressScale()

    val controlsRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    // Left spacer matches the output button on the right so the transport stays centred.
    controlsRow.addView(View(this), LinearLayout.LayoutParams(dp(30), 1))
    controlsRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))

    val center = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
    }
    center.addView(button(createSkipPreviousIcon(), 28, "prev"))
    addSpace(center, 34)
    center.addView(
        button(if (isPaused) createPlayIcon(Color.WHITE) else createPauseIcon(Color.WHITE), 36, "play_pause")
    )
    addSpace(center, 34)
    center.addView(button(createSkipNextIcon(), 28, "next"))
    controlsRow.addView(center, LinearLayout.LayoutParams(-2, -2))

    controlsRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
    controlsRow.addView(
        button(createOutputRouteIcon(), 20, "output").apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
    )
    parent.addView(controlsRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
}
