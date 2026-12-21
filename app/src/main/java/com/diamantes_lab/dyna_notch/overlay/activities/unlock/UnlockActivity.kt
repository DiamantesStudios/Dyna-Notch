package com.diamantes_lab.dyna_notch.overlay.activities.unlock

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.components.FaceGlyphView
import com.diamantes_lab.dyna_notch.overlay.components.IOSType
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.components.LockGlyphView
import com.diamantes_lab.dyna_notch.overlay.components.UnlockState
import com.diamantes_lab.dyna_notch.overlay.components.applyIosPadding
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.iosText

/** Padlock + fake Face ID scan. The scan is visual only: Android doesn't expose biometric events. */
internal object UnlockModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_UNLOCK

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? = 104f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderUnlockExpanded(parent, activity.description)

    override fun sample(type: String): IslandActivity {
        val now = System.currentTimeMillis()
        return IslandActivity(
            id = "sample:$type",
            type = type,
            title = "Unlock",
            subtitle = "",
            description = UnlockState.SCAN,
            progress = 0f,
            indeterminate = true,
            artworkUri = null,
            startedAt = now,
            updatedAt = now,
            priority = 50,
            ongoing = true
        )
    }
}

private fun Context.renderUnlockExpanded(parent: LinearLayout, state: String) {
    applyIosPadding(parent)
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    row.addView(
        LockGlyphView(this, UnlockState.isUnlocked(state), Color.WHITE),
        LinearLayout.LayoutParams(dp(34), dp(40))
    )
    row.addView(
        iosText(
            if (UnlockState.isUnlocked(state)) "Unlocked" else "Face ID",
            20f,
            Color.WHITE,
            IOSType.MEDIUM,
            bold = true
        ),
        LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14) }
    )
    if (UnlockState.showsFace(state)) {
        row.addView(
            FaceGlyphView(this, UnlockState.isUnlocked(state), IslandColors.GREEN),
            LinearLayout.LayoutParams(dp(40), dp(40))
        )
    } else {
        row.addView(View(this), LinearLayout.LayoutParams(1, 1))
    }
    parent.addView(row)
}
