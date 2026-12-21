package com.diamantes_lab.dyna_notch.overlay.activities.generic

import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.components.*
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.ActivityModuleRegistry
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.components.accentColorForType
import com.diamantes_lab.dyna_notch.overlay.components.createProgress
import com.diamantes_lab.dyna_notch.overlay.components.createText
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.rounded
import com.diamantes_lab.dyna_notch.overlay.components.setTextAppearance

/**
 * Fallback layout for activity types that do not have a dedicated module yet
 * (downloads, transfers, delivery, ride, sports, screen recording / cast,
 * charging, battery, audio). Handles everything except Media and Notifications,
 * which are still rendered by the overlay service.
 */
internal object GenericModule : IslandActivityModule {
    override fun handles(type: String) =
        type != IslandEventContract.EVENT_MEDIA &&
                type != IslandEventContract.EVENT_NOTIFICATIONS

    /** Null means "use the service's default height", exactly as before. */
    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? = when (type) {
        IslandEventContract.EVENT_DOWNLOAD,
        IslandEventContract.EVENT_FILE_TRANSFER -> if (hasSecondary) 154f else 122f
        else -> null
    }

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderGenericActivity(parent, activity, scale)

    override fun sample(type: String): IslandActivity {
        val module = ActivityModuleRegistry.getModule(type)
        val transfer = type == IslandEventContract.EVENT_DOWNLOAD ||
                type == IslandEventContract.EVENT_FILE_TRANSFER
        return IslandActivity(
            id = "sample:$type",
            type = type,
            title = module?.title ?: type,
            subtitle = "",
            description = module?.description.orEmpty(),
            progress = if (transfer) 0.68f else 0f,
            indeterminate = !transfer,
            artworkUri = null,
            startedAt = 0L,
            updatedAt = System.currentTimeMillis(),
            priority = 50,
            ongoing = true
        )
    }
}

/** Expanded generic layout, iOS Live Activity style. */
internal fun Context.renderGenericActivity(
    parent: LinearLayout,
    activity: IslandActivity,
    scale: Float
) {
    applyIosPadding(parent)
    val accent = accentColorForType(activity.type)
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    row.addView(iosBadge(ActivityModuleRegistry.getSymbol(activity.type), accent, 44, 19f))
    val detail = activity.description.ifBlank { activity.subtitle.ifBlank { "Active" } }
    row.addView(
        iosTextColumn(activity.title, detail, scale),
        LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(12) }
    )
    parent.addView(row)

    if (activity.indeterminate || activity.progress > 0f) {
        parent.addView(
            createProgress(activity.progress, activity.indeterminate, accent),
            LinearLayout.LayoutParams(-1, dp(5)).apply { topMargin = dp(14) }
        )
    }
}
