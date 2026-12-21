package com.diamantes_lab.dyna_notch.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import com.diamantes_lab.dyna_notch.DynaNotchAccessibilityService
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.components.dp

/**
 * Lock island position, phone sideways: while the island opens into a card (which moves to the top
 * of the screen beside the bar), this small overlay keeps drawing the empty bar on the camera edge,
 * so the bar never disappears. Tapping it closes the card.
 */
internal class IslandSideBarWindow(
    private val context: Context,
    private val pill: IslandWindow,
    private val onTap: () -> Unit
) {
    private var view: FrameLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var builtKey: String? = null
    private var primary: IslandActivity? = null

    private var lastX = Int.MIN_VALUE
    private var lastY = Int.MIN_VALUE
    private var lastW = -1
    private var lastH = -1

    /** The activity whose icon the bar shows (null = nothing to show, the stand-in is removed). */
    fun setPrimary(activity: IslandActivity?) {
        primary = activity
        refresh()
    }

    /** Called every island frame. */
    fun reposition() = refresh()

    fun hide() {
        val v = view ?: return
        view = null
        params = null
        builtKey = null
        try {
            DynaNotchAccessibilityService.removeExtraOverlay(v)
        } catch (_: Exception) {
        }
    }

    private fun refresh() {
        val activity = primary
        val full = pill.lockedBarRect()
        val standIn = pill.barStandInProgress()
        if (activity == null || full == null || standIn < 0.02f) {
            hide()
            return
        }

        // The bar gets a little shorter while the card is open (like the reference).
        val open = pill.expansionProgress()
        val shrink = 1f - 0.2f * minOf(1f, open * 3f)
        val length = (full.height() * shrink).toInt()
        val rect = Rect(
            full.left,
            full.centerY() - length / 2,
            full.right,
            full.centerY() - length / 2 + length
        )

        if (view == null) build(rect.width(), rect.height())

        val v = view ?: return
        val lp = params ?: return
        v.alpha = standIn

        lp.width = rect.width()
        lp.height = rect.height()
        lp.x = rect.left
        lp.y = rect.top
        if (lp.x == lastX && lp.y == lastY && lp.width == lastW && lp.height == lastH) return
        lastX = lp.x
        lastY = lp.y
        lastW = lp.width
        lastH = lp.height
        (v.background as? GradientDrawable)?.cornerRadius = minOf(lp.width, lp.height) / 2f
        try {
            DynaNotchAccessibilityService.updateExtraOverlay(v, lp)
        } catch (_: Exception) {
        }
    }

    private fun build(widthPx: Int, heightPx: Int) {
        val root = FrameLayout(context)
        root.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = minOf(widthPx, heightPx) / 2f
            setColor(IslandColors.IOS_BLACK)
            setStroke(context.dp(1), IslandColors.BORDER_SUBTLE)
        }

        root.setOnClickListener { onTap() }

        val lp = WindowManager.LayoutParams(
            widthPx,
            heightPx,
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        root.alpha = 0f
        lastX = Int.MIN_VALUE
        lastW = -1
        val attached = try {
            DynaNotchAccessibilityService.addExtraOverlay(root, lp)
        } catch (_: Exception) {
            false
        }
        if (!attached) return
        view = root
        params = lp
        builtKey = "bar"
    }
}
