package com.diamantes_lab.dyna_notch.overlay

import android.widget.LinearLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.diamantes_lab.dyna_notch.overlay.activities.ActivityRegistry
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.components.CompactModel

/** True when a real shared renderer exists for [type] (so previews can skip the mock). */
internal fun hasLivePreview(type: String): Boolean = ActivityRegistry.sampleFor(type) != null

/**
 * Hosts the SAME View renderers the floating overlay uses, fed with sample data.
 * Used by the in-app live preview and the module gallery.
 */
@Composable
internal fun IslandRendererHost(
    type: String,
    expanded: Boolean,
    scale: Float,
    notchMode: Boolean,
    modifier: Modifier = Modifier,
    compactWidthDp: Float = 0f,
    compactHeightDp: Float = 0f
) {
    val sample: IslandActivity = ActivityRegistry.sampleFor(type) ?: return
    val context = LocalContext.current

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        },
        update = { container ->
            container.removeAllViews()
            // The compact renderer turns this container horizontal and sets padding/gravity; the
            // expanded cards expect the same clean vertical container the overlay gives them.
            container.orientation = LinearLayout.VERTICAL
            container.setPadding(0, 0, 0, 0)
            container.gravity = android.view.Gravity.NO_GRAVITY
            if (expanded) {
                IslandRenderer.renderExpanded(context, container, sample, scale)
            } else {
                IslandRenderer.renderCompact(
                    context,
                    container,
                    CompactModel(
                        activity = sample,
                        scale = scale,
                        totalCount = 1,
                        notchMode = notchMode,
                        widthDp = compactWidthDp,
                        heightDp = compactHeightDp
                    )
                )
            }
        }
    )
}
