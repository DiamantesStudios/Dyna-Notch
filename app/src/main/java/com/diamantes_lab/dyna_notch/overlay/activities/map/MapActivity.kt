package com.diamantes_lab.dyna_notch.overlay.activities.map

import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.components.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.widget.ImageView
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.components.addSpace
import com.diamantes_lab.dyna_notch.overlay.components.createNavPointerIcon
import com.diamantes_lab.dyna_notch.overlay.components.createNavTurnArrowIcon
import com.diamantes_lab.dyna_notch.overlay.components.createText
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.rounded
import com.diamantes_lab.dyna_notch.overlay.components.setTextAppearance

internal object MapModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_NAVIGATION

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        if (hasSecondary) 182f else 154f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderNavigationActivity(parent, activity, scale)

    override fun sample(type: String): IslandActivity = MapSamples.navigation()
}

/** Expanded navigation layout, iOS Live Activity style (Open action + safety note kept). */
internal fun Context.renderNavigationActivity(
    parent: LinearLayout,
    activity: IslandActivity,
    scale: Float
) {
    applyIosPadding(parent)
    val nav = parseNavigationInfo(activity)

    val topRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val badge = ImageView(this).apply {
        setImageDrawable(
            if (nav.isAlert) createNavPointerIcon(IslandColors.AMBER)
            else createNavTurnArrowIcon(nav.direction, IslandColors.GREEN)
        )
        setPadding(dp(13), dp(13), dp(13), dp(13))
        background = rounded(tint(if (nav.isAlert) IslandColors.AMBER else IslandColors.GREEN), 16f)
    }
    topRow.addView(badge, LinearLayout.LayoutParams(dp(56), dp(56)))

    val textCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    if (nav.stepDistance.isNotBlank()) {
        textCol.addView(iosText(nav.stepDistance, (24f * scale).coerceIn(18f, 28f), Color.WHITE, IOSType.MEDIUM, tabular = true))
    }
    if (nav.stepDistance.isNotBlank()) {
        textCol.addView(
            iosText(nav.instruction, 13.5f, 0xFFD1D1D6.toInt()),
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) }
        )
    } else {
        // Alerts / no distance: the message itself is the headline (up to 2 lines).
        textCol.addView(
            iosText(nav.instruction, (17f * scale).coerceIn(14f, 20f), Color.WHITE, IOSType.MEDIUM).apply {
                maxLines = 2
            }
        )
    }
    topRow.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14) })
    parent.addView(topRow)

    val bottom = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    bottom.addView(
        iosText(nav.tripSummary, 13f, if (nav.isAlert) IslandColors.AMBER else IslandColors.GREEN, IOSType.MEDIUM, tabular = true),
        LinearLayout.LayoutParams(0, -2, 1f)
    )
    val openPill = iosPill(
        "Open",
        0xFF1DB954.toInt(),
        Color.WHITE,
        ImageView(this).apply { setImageDrawable(createNavPointerIcon(Color.WHITE)) }
    ).apply {
        isClickable = true
        isFocusable = true
        setOnClickListener {
            try {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                val launchIntent = packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")
                    ?: Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0"))
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launchIntent)
            } catch (_: Exception) {
            }
        }
    }
    bottom.addView(openPill)
    parent.addView(bottom, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

    val safetyNote = createText(
        "Note : please beware of incoming cars while using this to avoid accidents",
        8.5f,
        IslandColors.TEXT_SECONDARY
    )
    setTextAppearance(safetyNote)
    parent.addView(safetyNote, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
}
