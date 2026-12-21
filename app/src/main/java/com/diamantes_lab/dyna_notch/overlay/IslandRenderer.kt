package com.diamantes_lab.dyna_notch.overlay

import android.content.Context
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.overlay.activities.ActivityRegistry
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.activities.NoHost
import com.diamantes_lab.dyna_notch.overlay.components.CompactModel
import com.diamantes_lab.dyna_notch.overlay.components.renderCompactIsland

/**
 * Single entry point that turns activity state into Island views. Used by the
 * overlay service AND by in-app previews so both always show the same UI.
 */
internal object IslandRenderer {
    fun renderCompact(context: Context, container: LinearLayout, model: CompactModel) =
        context.renderCompactIsland(container, model)

    /** Returns false if no module handles the type (Media / Notifications today). */
    fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost = NoHost
    ): Boolean = ActivityRegistry.renderExpanded(context, parent, activity, scale, host)
}
