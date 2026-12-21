package com.diamantes_lab.dyna_notch.overlay.activities.screenrecord

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.ScreenRecordService
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.components.IOSType
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.formatElapsed
import com.diamantes_lab.dyna_notch.overlay.components.iosText

/** Screen recording: ring + red record square, "Screen Recorder" and a live red timer. */
internal object ScreenRecordModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_SCREEN_RECORDING

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? = 104f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderScreenRecord(parent, activity)

    override fun sample(type: String): IslandActivity {
        val now = System.currentTimeMillis()
        return IslandActivity(
            id = "sample:screen_recording",
            type = IslandEventContract.EVENT_SCREEN_RECORDING,
            title = "Screen Recorder",
            subtitle = "",
            description = "",
            progress = 0f,
            indeterminate = true,
            artworkUri = null,
            startedAt = now - 42_000L,
            updatedAt = now,
            priority = 50,
            ongoing = true
        )
    }
}

internal fun Context.renderScreenRecord(parent: LinearLayout, activity: IslandActivity) {
    parent.setPadding(dp(20), dp(16), dp(22), dp(16))
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    // Ring with the red record square inside.
    val ring = FrameLayout(this).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0x22FFFFFF)
            setStroke(dp(2), 0x88FFFFFF.toInt())
        }
    }
    val square = View(this).apply {
        background = GradientDrawable().apply {
            setColor(IslandColors.RED)
            cornerRadius = dp(5).toFloat()
        }
    }
    ring.addView(square, FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
    // Tap the record button to stop Dyna-Notch's own recording.
    ring.isClickable = true
    ring.setOnClickListener {
        if (ScreenRecordService.recording.value) ScreenRecordService.stop(this)
    }
    row.addView(ring, LinearLayout.LayoutParams(dp(46), dp(46)))

    row.addView(
        iosText(
            activity.title.ifBlank { "Screen Recorder" },
            16f,
            Color.WHITE,
            IOSType.MEDIUM
        ),
        LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14); rightMargin = dp(10) }
    )

    val timerText = if (activity.startedAt > 0L) formatElapsed(activity.startedAt) else "REC"
    row.addView(
        iosText(timerText, 20f, IslandColors.RED, IOSType.MEDIUM, tabular = true).apply {
            ellipsize = null
            gravity = Gravity.END
            minWidth = dp(56)
        }
    )
    parent.addView(row)
}
