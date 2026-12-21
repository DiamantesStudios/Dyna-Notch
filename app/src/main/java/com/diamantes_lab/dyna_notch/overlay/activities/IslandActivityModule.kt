package com.diamantes_lab.dyna_notch.overlay.activities

import android.content.Context
import android.widget.LinearLayout

/**
 * One displayable activity type. The SAME renderExpanded implementation is used
 * by the floating overlay and by in-app previews; previews feed it [sample] data.
 */
internal interface IslandActivityModule {
    fun handles(type: String): Boolean

    /** Expanded height in dp, or null to use the service's default for this type. */
    fun expandedHeightDp(type: String, hasSecondary: Boolean): Float?

    /** [scale] is the per-module size preference (ActivityModuleRegistry.getSize). */
    fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    )

    /** Preview data for [type]; null when the module cannot be previewed. */
    fun sample(type: String): IslandActivity?
}
