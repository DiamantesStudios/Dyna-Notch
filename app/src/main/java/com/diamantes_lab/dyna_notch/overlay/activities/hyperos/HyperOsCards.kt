package com.diamantes_lab.dyna_notch.overlay.activities.hyperos

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.widget.ImageView
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.activities.music.createArtworkView
import com.diamantes_lab.dyna_notch.overlay.components.IOSType
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.components.createOutputRouteIcon
import com.diamantes_lab.dyna_notch.overlay.components.createPauseIcon
import com.diamantes_lab.dyna_notch.overlay.components.createPlayIcon
import com.diamantes_lab.dyna_notch.overlay.components.createProgress
import com.diamantes_lab.dyna_notch.overlay.components.createMediaTimeRow
import com.diamantes_lab.dyna_notch.overlay.components.createSeekBar
import com.diamantes_lab.dyna_notch.overlay.components.createSkipNextIcon
import com.diamantes_lab.dyna_notch.overlay.components.createSkipPreviousIcon
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.formatElapsed
import com.diamantes_lab.dyna_notch.overlay.components.iosBadge
import com.diamantes_lab.dyna_notch.overlay.components.iosText
import com.diamantes_lab.dyna_notch.overlay.components.withPressScale

/**
 * HyperOS-style expanded layouts (Island style > HyperOS). Same data and the same host
 * callbacks as the iOS layouts; only the arrangement and look change. Nothing here invents
 * controls: only transport actions the host already supports are wired.
 */

/** HyperOS now-playing card: art + title/artist + output button, transport row, thin progress. */
internal fun Context.renderHyperMedia(
    parent: LinearLayout,
    activity: IslandActivity,
    scale: Float,
    host: IslandHost
) {
    parent.setPadding(dp(18), dp(16), dp(18), dp(14))

    val isPaused = activity.state == IslandEventContract.STATE_PAUSED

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

    val topRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    topRow.addView(createArtworkView(activity.artworkUri, 52, 12f))

    val textCol = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    textCol.addView(
        iosText(
            activity.title.ifBlank { "Now Playing" },
            (16f * scale).coerceIn(13f, 18f),
            Color.WHITE,
            IOSType.MEDIUM,
            bold = true
        )
    )
    val artistLine = activity.subtitle.ifBlank { activity.description }
    if (artistLine.isNotBlank()) {
        textCol.addView(
            iosText(artistLine, (13f * scale).coerceIn(11f, 15f), IslandColors.TEXT_SECONDARY),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) }
        )
    }
    topRow.addView(
        textCol,
        LinearLayout.LayoutParams(0, -2, 1f).apply {
            leftMargin = dp(12)
            rightMargin = dp(10)
        }
    )
    topRow.addView(
        button(createOutputRouteIcon(0xCCFFFFFF.toInt()), 22, "output").apply {
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
    )
    parent.addView(topRow)

    // Transport spread across the full width, like the HyperOS card.
    val controls = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    fun slot(child: ImageView) {
        val cell = LinearLayout(this).apply { gravity = Gravity.CENTER }
        cell.addView(child)
        controls.addView(cell, LinearLayout.LayoutParams(0, dp(40), 1f))
    }
    slot(button(createSkipPreviousIcon(), 26, "prev"))
    slot(button(if (isPaused) createPlayIcon(Color.WHITE) else createPauseIcon(Color.WHITE), 36, "play_pause"))
    slot(button(createSkipNextIcon(), 26, "next"))
    parent.addView(controls, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

    // Draggable progress: drag to seek (no made-up timestamps; the real position is a fraction only).
    if (activity.indeterminate) {
        parent.addView(
            createProgress(activity.progress, true, Color.WHITE),
            LinearLayout.LayoutParams(-1, dp(4)).apply { topMargin = dp(12) }
        )
    } else {
        parent.addView(
            createSeekBar(activity.progress, Color.WHITE, onTouch = { host.onInteraction(it) }) { host.onMediaSeek(it, activity) },
            LinearLayout.LayoutParams(-1, dp(16)) // same total height as the old 4 dp bar + 12 dp gap
        )
        parent.addView(createMediaTimeRow(activity), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(1) })
    }
}


/** HyperOS timer / stopwatch card: round badge, small label over big white numerals. */
internal fun Context.renderHyperTimer(
    parent: LinearLayout,
    activity: IslandActivity,
    scale: Float
) {
    parent.setPadding(dp(18), dp(16), dp(18), dp(16))

    val isStopwatch = activity.type == IslandEventContract.EVENT_STOPWATCH
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    row.addView(iosBadge(if (isStopwatch) "⏱" else "◷", IslandColors.AMBER, 44, 20f))

    val readout = when {
        activity.description.isNotBlank() -> activity.description
        isStopwatch && activity.startedAt > 0L -> formatElapsed(activity.startedAt)
        else -> if (isStopwatch) "00:00" else "Running"
    }
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val label = activity.title.ifBlank { if (isStopwatch) "Stopwatch" else "Timer" }
    col.addView(iosText(label, (12.5f * scale).coerceIn(11f, 15f), IslandColors.TEXT_SECONDARY))
    col.addView(
        iosText(readout, (30f * scale).coerceIn(24f, 34f), Color.WHITE, IOSType.REGULAR, tabular = true),
        LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(2) }
    )
    row.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14) })
    parent.addView(row)
}
