package com.diamantes_lab.dyna_notch.overlay

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import com.diamantes_lab.dyna_notch.DynaNotchAccessibilityService
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.components.IslandSpring
import com.diamantes_lab.dyna_notch.overlay.components.NotchBackgroundDrawable
import com.diamantes_lab.dyna_notch.overlay.components.dp

/**
 * Owns the Island's window geometry: layout params, display bounds / cutout
 * math, saved position, and the spring loop that animates width / height /
 * corner radius / press-scale and pushes the result to the accessibility
 * overlay window.
 *
 * Moved unchanged out of IslandOverlayService. It knows nothing about
 * activities; the service supplies the current view, notch mode and expanded
 * state through providers.
 */
internal class IslandWindow(
    private val context: Context,
    private val prefs: SharedPreferences,
    private val viewProvider: () -> View?,
    private val notchModeProvider: () -> Boolean,
    private val expandedProvider: () -> Boolean,
    /** Compact island height in dp, so the anchored top stays fixed while the island expands. */
    private val compactHeightProvider: () -> Float = { 36f },
    /** Compact island width in dp (the vertical bar's length when Lock island position is on). */
    private val compactWidthProvider: () -> Float = { 132f }
) {

    val widthSpring = IslandSpring(132f, stiffness = 420f, dampingRatio = 0.88f)
    val heightSpring = IslandSpring(36f, stiffness = 420f, dampingRatio = 0.88f)
    val radiusSpring = IslandSpring(32f, stiffness = 450f, dampingRatio = 0.90f)
    val scaleXSpring = IslandSpring(1f, stiffness = 640f, dampingRatio = 0.74f)
    val scaleYSpring = IslandSpring(1f, stiffness = 640f, dampingRatio = 0.74f)

    var layoutParams: WindowManager.LayoutParams? = null

    /** Called after every window update so attached windows (multitask bubble) can follow. */
    var onWindowChanged: (() -> Unit)? = null

    private var frameCallback: Choreographer.FrameCallback? = null
    private var springLoopRunning = false
    private var lastFrameNanos = 0L
    private val maxDisplayHz: Float by lazy { IslandRefreshRate.maxDisplayHz(context) }

    private val windowManager: WindowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val resources get() = context.resources
    private val islandView: View? get() = viewProvider()
    private val isNotchModeEnabled: Boolean get() = notchModeProvider()
    private val expanded: Boolean get() = expandedProvider()

    private fun dp(value: Int): Int = context.dp(value)
    private fun dp(value: Float): Int = context.dp(value)

    /** Snaps all size springs to a resting size (used when the overlay is first shown). */
    fun snapSizeTo(widthDp: Float, heightDp: Float, radiusDp: Float) {
        widthSpring.snapTo(widthDp)
        heightSpring.snapTo(heightDp)
        radiusSpring.snapTo(radiusDp)
        scaleXSpring.snapTo(1f)
        scaleYSpring.snapTo(1f)
    }

    /** Builds the overlay window params at the saved / automatic position and stores them. */
    fun createLayoutParams(wPx: Int, hPx: Int): WindowManager.LayoutParams {
        val params = WindowManager.LayoutParams(
            wPx,
            hPx,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams
                        .LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams
                        .LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }

            x = initialPositionX(wPx)
            y = initialPositionY(hPx)
        }

        applyLockedPosition(params)
        clampPosition(params)
        rememberPortraitSpot(params)
        layoutParams = params
        return params
    }

    internal fun animateLayoutSpringTo(
        targetWidthDp: Float,
        targetHeightDp: Float,
        targetRadiusDp: Float
    ) {
        val params = layoutParams ?: return
        if (islandView == null) return

        if (!springLoopRunning && params.width > 0 && params.height > 0) {
            widthSpring.value = params.width / resources.displayMetrics.density
            heightSpring.value = params.height / resources.displayMetrics.density
        }

        widthSpring.target = targetWidthDp
        heightSpring.target = targetHeightDp
        radiusSpring.target = targetRadiusDp
        if (expanded) expandedRefWidthPx = dp(targetWidthDp)

        // Lock island position, phone sideways: the card pops out of the bar as a small copy of
        // itself (like the reference) and grows while it travels up beside the bar.
        if (expanded && verticalBarActive()) {
            val startW = targetWidthDp * START_SCALE
            val startH = targetHeightDp * START_SCALE
            if (widthSpring.value < startW) {
                widthSpring.value = startW
                widthSpring.velocity = 0f
                heightSpring.value = startH
                heightSpring.velocity = 0f
                params.width = dp(startW)
                params.height = dp(startH)
                onWindowChanged?.invoke()
            }
        }

        if (expanded) {
            widthSpring.stiffness = AnimationPrefs.stiffness(prefs, 410f)
            widthSpring.dampingRatio = AnimationPrefs.damping(prefs, 0.86f)
            heightSpring.stiffness = AnimationPrefs.stiffness(prefs, 410f)
            heightSpring.dampingRatio = AnimationPrefs.damping(prefs, 0.86f)
            radiusSpring.stiffness = AnimationPrefs.stiffness(prefs, 440f)
            radiusSpring.dampingRatio = AnimationPrefs.damping(prefs, 0.90f)
        } else {
            widthSpring.stiffness = AnimationPrefs.stiffness(prefs, 470f)
            widthSpring.dampingRatio = AnimationPrefs.damping(prefs, 0.96f)
            heightSpring.stiffness = AnimationPrefs.stiffness(prefs, 470f)
            heightSpring.dampingRatio = AnimationPrefs.damping(prefs, 0.96f)
            radiusSpring.stiffness = AnimationPrefs.stiffness(prefs, 490f)
            radiusSpring.dampingRatio = AnimationPrefs.damping(prefs, 0.96f)
        }

        startSpringLoop()
    }

    internal fun applyPinnedNotchPosition(params: WindowManager.LayoutParams) {
        if (!isNotchModeEnabled) return
        val bounds = getAvailableDisplayBounds()
        params.y = bounds.top
        params.x = bounds.left + ((bounds.width() - params.width).coerceAtLeast(0)) / 2
    }

    internal fun startSpringLoop() {
        if (springLoopRunning) return
        springLoopRunning = true
        lastFrameNanos = 0L
        var frameCount = 0
        var ignoreLimit = IslandRefreshRate.readIgnoreLimit(prefs)
        var targetFps = if (ignoreLimit) IslandRefreshRate.AUTO else IslandRefreshRate.read(prefs)
        var minInterval = IslandRefreshRate.minFrameIntervalNanos(targetFps)
        var lastW = -1
        var lastH = -1
        var lastX = Int.MIN_VALUE
        var lastY = Int.MIN_VALUE

        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                val view = islandView
                val params = layoutParams
                if (view == null || params == null) {
                    springLoopRunning = false
                    frameCallback = null
                    return
                }

                // Island Refresh Rate: Auto follows the display, otherwise cap to the chosen fps.
                // "Ignore FPS limit" removes the cap and asks for the display's maximum rate.
                // Prefs are re-read every ~30 frames instead of every frame (less work per frame).
                if (frameCount++ % 30 == 29) {
                    ignoreLimit = IslandRefreshRate.readIgnoreLimit(prefs)
                    targetFps = if (ignoreLimit) IslandRefreshRate.AUTO else IslandRefreshRate.read(prefs)
                    minInterval = IslandRefreshRate.minFrameIntervalNanos(targetFps)
                }
                if (minInterval > 0L && lastFrameNanos != 0L &&
                    frameTimeNanos - lastFrameNanos < (minInterval * 0.85f).toLong()
                ) {
                    Choreographer.getInstance().postFrameCallback(this)
                    return
                }
                if (frameCount == 1 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    params.preferredRefreshRate = when {
                        ignoreLimit -> maxDisplayHz
                        targetFps > 0 -> targetFps.toFloat()
                        else -> 0f
                    }
                }

                val dt = if (lastFrameNanos == 0L) {
                    1f / 60f
                } else {
                    ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f)
                        .coerceIn(0.001f, 0.05f)
                }
                lastFrameNanos = frameTimeNanos

                val prevWidth = params.width
                val centerX = params.x + prevWidth / 2

                widthSpring.step(dt)
                heightSpring.step(dt)
                radiusSpring.step(dt)
                scaleXSpring.step(dt)
                scaleYSpring.step(dt)

                // Safety net: a runaway spring (bad target / odd settings) must never blow the window up.
                val maxWdp = (getAvailableDisplayBounds().width() / resources.displayMetrics.density)
                    .coerceAtLeast(120f)
                if (!widthSpring.value.isFinite() || widthSpring.value > maxWdp || widthSpring.value < 16f) {
                    widthSpring.value = widthSpring.value.takeIf { it.isFinite() }?.coerceIn(24f, maxWdp)
                        ?: widthSpring.target.coerceIn(24f, maxWdp)
                    widthSpring.velocity = 0f
                }
                if (!heightSpring.value.isFinite() || heightSpring.value > 380f || heightSpring.value < 16f) {
                    heightSpring.value = heightSpring.value.takeIf { it.isFinite() }?.coerceIn(24f, 380f)
                        ?: heightSpring.target.coerceIn(24f, 380f)
                    heightSpring.velocity = 0f
                }
                params.width = dp(widthSpring.value).coerceAtLeast(dp(24))
                params.height = dp(heightSpring.value).coerceAtLeast(dp(24))
                params.x = centerX - params.width / 2
                applyLockedPosition(params)
                applyPinnedNotchPosition(params)
                clampPosition(params)

                (view.background as? NotchBackgroundDrawable)?.updateCornerRadius(radiusSpring.value)

                view.scaleX = scaleXSpring.value
                view.scaleY = scaleYSpring.value

                // Only touch the window when its geometry really changed (radius/scale are view-only).
                if (frameCount == 1 || params.width != lastW || params.height != lastH ||
                    params.x != lastX || params.y != lastY
                ) {
                    lastW = params.width
                    lastH = params.height
                    lastX = params.x
                    lastY = params.y
                    try {
                        pushToWindow(view, params)
                    } catch (_: Exception) {
                    }
                    onWindowChanged?.invoke()
                }

                val settled = widthSpring.isSettled(0.3f, 4f) &&
                        heightSpring.isSettled(0.3f, 4f) &&
                        radiusSpring.isSettled(0.3f, 4f) &&
                        scaleXSpring.isSettled(0.002f, 0.02f) &&
                        scaleYSpring.isSettled(0.002f, 0.02f)

                if (settled) {
                    params.width = dp(widthSpring.target).coerceAtLeast(dp(24))
                    params.height = dp(heightSpring.target).coerceAtLeast(dp(24))
                    params.x = centerX - params.width / 2
                    applyLockedPosition(params)
                    applyPinnedNotchPosition(params)
                    clampPosition(params)

                    widthSpring.snapTo(widthSpring.target)
                    heightSpring.snapTo(heightSpring.target)
                    radiusSpring.snapTo(radiusSpring.target)
                    scaleXSpring.snapTo(scaleXSpring.target)
                    scaleYSpring.snapTo(scaleYSpring.target)

                    (view.background as? NotchBackgroundDrawable)?.updateCornerRadius(radiusSpring.value)
                    view.scaleX = scaleXSpring.value
                    view.scaleY = scaleYSpring.value

                    try {
                        pushToWindow(view, params)
                    } catch (_: Exception) {
                    }
                    onWindowChanged?.invoke()

                    springLoopRunning = false
                    frameCallback = null
                } else {
                    Choreographer.getInstance().postFrameCallback(this)
                }
            }
        }

        frameCallback = callback
        Choreographer.getInstance().postFrameCallback(callback)
    }

    internal fun stopSpringLoop() {
        springLoopRunning = false
        frameCallback?.let {
            try {
                Choreographer.getInstance().removeFrameCallback(it)
            } catch (_: Exception) {
            }
        }
        frameCallback = null
    }

    internal fun getAvailableDisplayBounds(): Rect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val metrics = windowManager.currentWindowMetrics
                val bounds = metrics.bounds
                val insets = metrics.windowInsets.getInsets(
                    WindowInsets.Type.navigationBars()
                )

                val result = Rect(
                    bounds.left + insets.left,
                    bounds.top,
                    bounds.right - insets.right,
                    bounds.bottom - insets.bottom
                )

                if (result.width() > 0 && result.height() > 0) {
                    return result
                }
            } catch (_: Exception) {
            }
        }

        val metrics = resources.displayMetrics
        val landscape =
            resources.configuration.orientation ==
                    Configuration.ORIENTATION_LANDSCAPE

        val navHeight = getSystemDimension("navigation_bar_height")
        val navWidth = if (landscape) {
            getSystemDimension("navigation_bar_width")
        } else 0

        return Rect(
            navWidth.coerceAtLeast(0),
            0,
            metrics.widthPixels,
            (metrics.heightPixels - navHeight).coerceAtLeast(1)
        )
    }

    private fun getDisplayCutoutBounds(): List<Rect> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return emptyList()
        }

        return try {
            val metrics = windowManager.currentWindowMetrics
            val cutout = metrics.windowInsets.displayCutout
            val bounds = metrics.bounds

            cutout?.boundingRects
                ?.filter { !it.isEmpty }
                ?.map {
                    Rect(it).apply {
                        offset(bounds.left, bounds.top)
                    }
                }
                .orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun getAutomaticDefaultX(widthPx: Int): Int {
        val bounds = getAvailableDisplayBounds()
        if (isNotchModeEnabled) {
            return bounds.left + ((bounds.width() - widthPx).coerceAtLeast(0)) / 2
        }

        val cutout = getDisplayCutoutBounds()
            .maxByOrNull { it.width() }

        val center = cutout?.centerX() ?: bounds.centerX()
        val maxX = (bounds.right - widthPx).coerceAtLeast(bounds.left)

        return (center - widthPx / 2).coerceIn(bounds.left, maxX)
    }

    private fun getAutomaticDefaultY(heightPx: Int): Int {
        if (isNotchModeEnabled) {
            return getAvailableDisplayBounds().top
        }

        val bounds = getAvailableDisplayBounds()
        val cutout = getDisplayCutoutBounds()
            .minByOrNull { it.top }

        val desiredY = if (cutout != null) {
            cutout.centerY() - heightPx / 2
        } else {
            bounds.top
        }

        val maxY = (bounds.bottom - heightPx).coerceAtLeast(bounds.top)
        return desiredY.coerceIn(bounds.top, maxY)
    }

    private fun getSystemDimension(name: String): Int {
        return try {
            val id = resources.getIdentifier(name, "dimen", "android")
            if (id != 0) resources.getDimensionPixelSize(id) else 0
        } catch (_: Exception) {
            0
        }
    }

    private fun initialPositionX(widthPx: Int): Int {
        if (isNotchModeEnabled) {
            val bounds = getAvailableDisplayBounds()
            return bounds.left + ((bounds.width() - widthPx).coerceAtLeast(0)) / 2
        }

        if (!prefs.contains(IslandEventContract.KEY_POSITION_X)) {
            return getAutomaticDefaultX(widthPx)
        }

        val bounds = getAvailableDisplayBounds()
        val maxX = (bounds.width() - widthPx).coerceAtLeast(0)
        val percent = prefs.getFloat(
            IslandEventContract.KEY_POSITION_X,
            50f
        ).coerceIn(0f, 100f)

        return bounds.left + (maxX * percent / 100f).toInt()
    }

    private fun initialPositionY(heightPx: Int): Int {
        if (isNotchModeEnabled) {
            return getAvailableDisplayBounds().top
        }

        if (!prefs.contains(IslandEventContract.KEY_POSITION_Y)) {
            return getAutomaticDefaultY(heightPx)
        }

        val bounds = getAvailableDisplayBounds()
        val maxY = (bounds.height() - heightPx).coerceAtLeast(0)
        val percent = prefs.getFloat(
            IslandEventContract.KEY_POSITION_Y,
            0f
        ).coerceIn(0f, 100f)

        return bounds.top + (maxY * percent / 100f).toInt()
    }

    internal fun applySavedPosition() {
        val params = layoutParams ?: return
        val view = islandView ?: return
        val bounds = getAvailableDisplayBounds()

        val maxX = (bounds.width() - params.width).coerceAtLeast(0)
        val maxY = (bounds.height() - params.height).coerceAtLeast(0)

        params.x = if (isNotchModeEnabled) {
            bounds.left + maxX / 2
        } else if (prefs.contains(IslandEventContract.KEY_POSITION_X)) {
            val percent = prefs.getFloat(
                IslandEventContract.KEY_POSITION_X,
                50f
            ).coerceIn(0f, 100f)
            bounds.left + (maxX * percent / 100f).toInt()
        } else {
            getAutomaticDefaultX(params.width)
        }

        params.y = if (isNotchModeEnabled) {
            bounds.top
        } else if (prefs.contains(IslandEventContract.KEY_POSITION_Y)) {
            val percent = prefs.getFloat(
                IslandEventContract.KEY_POSITION_Y,
                0f
            ).coerceIn(0f, 100f)
            bounds.top + (maxY * percent / 100f).toInt()
        } else {
            getAutomaticDefaultY(params.height)
        }

        applyLockedPosition(params)
        clampPosition(params)
        rememberPortraitSpot(params)

        try {
            pushToWindow(view, params)
        } catch (_: Exception) {
        }
    }

    // ---- Lock island position (Customize > Behavior > Lock island position) ----
    //
    // Locked: the island keeps its spot on the phone body. Sideways, that spot is on a side edge,
    // so the compact island becomes a vertical bar there and the expanded card grows inward.

    private val spotPrefs by lazy {
        context.getSharedPreferences("island_lock_cache", Context.MODE_PRIVATE)
    }

    // Island centre in the phone's normal (portrait) rotation: fraction of the width, pixels from the top.
    private var spotFx = -1f
    private var spotCy = -1f

    private fun displayRotation(): Int = try {
        val manager = context.getSystemService(Context.DISPLAY_SERVICE)
                as android.hardware.display.DisplayManager
        manager.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.rotation
            ?: android.view.Surface.ROTATION_0
    } catch (_: Exception) {
        android.view.Surface.ROTATION_0
    }

    /** True when the phone is turned sideways (landscape on a normal phone). */
    internal fun isSideways(): Boolean {
        val rotation = displayRotation()
        return rotation == android.view.Surface.ROTATION_90 ||
                rotation == android.view.Surface.ROTATION_270
    }

    /** Lock switch is on and the phone is sideways: compact island is a vertical bar on the side. */
    internal fun verticalBarActive(): Boolean =
        !isNotchModeEnabled &&
                prefs.getBoolean(IslandEventContract.KEY_LOCK_POSITION, false) &&
                isSideways()

    private fun fullScreenSize(): Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val b = windowManager.maximumWindowMetrics.bounds
                if (b.width() > 0 && b.height() > 0) return Pair(b.width(), b.height())
            } catch (_: Exception) {
            }
        }
        val dm = resources.displayMetrics
        return Pair(dm.widthPixels, dm.heightPixels)
    }

    /** Remembers where the island sits in the normal rotation. Only called from there. */
    private fun rememberPortraitSpot(params: WindowManager.LayoutParams) {
        if (displayRotation() != android.view.Surface.ROTATION_0) return
        val bounds = getAvailableDisplayBounds()
        if (bounds.width() <= 0) return
        val fx = (params.x + params.width / 2f - bounds.left) / bounds.width()
        val cy = params.y + dp(compactHeightProvider()) / 2f
        if (kotlin.math.abs(fx - spotFx) > 0.001f || kotlin.math.abs(cy - spotCy) > 0.5f) {
            spotFx = fx
            spotCy = cy
            spotPrefs.edit().putFloat("fx", fx).putFloat("cy", cy).apply()
        }
    }

    /** Island centre in the normal rotation: last remembered, else rebuilt from the saved position. */
    private fun portraitSpot(naturalWidth: Int, naturalHeight: Int): Pair<Float, Float> {
        if (spotFx < 0f) {
            spotFx = spotPrefs.getFloat("fx", -1f)
            spotCy = spotPrefs.getFloat("cy", -1f)
        }
        if (spotFx in 0f..1f && spotCy >= 0f) return Pair(spotFx, spotCy)

        val compactW = dp(prefs.getFloat("island_width", 132f))
        val compactH = dp(compactHeightProvider())
        val fx = if (prefs.contains(IslandEventContract.KEY_POSITION_X) && naturalWidth > 0) {
            val percent = prefs.getFloat(IslandEventContract.KEY_POSITION_X, 50f).coerceIn(0f, 100f)
            ((naturalWidth - compactW).coerceAtLeast(0) * percent / 100f + compactW / 2f) / naturalWidth
        } else {
            0.5f
        }
        val cy = if (prefs.contains(IslandEventContract.KEY_POSITION_Y)) {
            val percent = prefs.getFloat(IslandEventContract.KEY_POSITION_Y, 0f).coerceIn(0f, 100f)
            (naturalHeight - compactH).coerceAtLeast(0) * percent / 100f + compactH / 2f
        } else {
            compactH / 2f + dp(8)
        }
        return Pair(fx.coerceIn(0f, 1f), cy)
    }

    // Width of the expanded card, remembered so the bar -> card progress can be read from the window size.
    private var expandedRefWidthPx = 0

    /** Where the vertical bar sits (its centre) while the phone is sideways and the lock is on. */
    private fun lockedBarCenter(): android.graphics.PointF? {
        if (!verticalBarActive()) return null
        val rotation = displayRotation()
        val size = fullScreenSize()
        val currentWidth = size.first
        val currentHeight = size.second
        // Sideways, the phone's normal width is the current height and vice versa.
        val spot = portraitSpot(currentHeight, currentWidth)
        val fx = spot.first
        val cy = spot.second
        return if (rotation == android.view.Surface.ROTATION_90) {
            // Top of the phone is on the left.
            android.graphics.PointF(cy, (1f - fx) * currentHeight)
        } else {
            // Top of the phone is on the right.
            android.graphics.PointF(currentWidth - cy, fx * currentHeight)
        }
    }

    /** The compact vertical bar's rectangle on screen, or null when the lock does not apply. */
    internal fun lockedBarRect(): Rect? {
        val c = lockedBarCenter() ?: return null
        val thickness = dp(compactHeightProvider())
        val length = dp(compactWidthProvider())
        return Rect(
            (c.x - thickness / 2f).toInt(),
            (c.y - length / 2f).toInt(),
            (c.x + thickness / 2f).toInt(),
            (c.y + length / 2f).toInt()
        )
    }

    /** 0 = the compact bar, 1 = the small pill the card starts as. Drives the stand-in bar. */
    internal fun barStandInProgress(window: WindowManager.LayoutParams? = layoutParams): Float {
        val params = window ?: return 0f
        if (!verticalBarActive()) return 0f
        val thickness = dp(compactHeightProvider())
        val start = (expandedRefWidthPx * START_SCALE).toInt()
        if (start <= thickness) return 0f
        return ((params.width - thickness).toFloat() / (start - thickness)).coerceIn(0f, 1f)
    }

    /** 0 = the small pill, 1 = fully open card. Only meaningful in the locked sideways mode. */
    internal fun expansionProgress(window: WindowManager.LayoutParams? = layoutParams): Float {
        val params = window ?: return 0f
        if (!verticalBarActive()) return 0f
        val start = (expandedRefWidthPx * START_SCALE).toInt()
        val ref = expandedRefWidthPx
        if (ref <= start) return 0f
        return ((params.width - start).toFloat() / (ref - start)).coerceIn(0f, 1f)
    }

    /**
     * Lets the island window take keyboard focus (notification reply box) and hands it back after.
     * While focusable, the app underneath can't type, so this is only on while the reply box is open.
     */
    fun setKeyboardFocusable(enabled: Boolean) {
        val params = layoutParams ?: return
        val view = islandView ?: return

        val flags = if (enabled) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        val mode = if (enabled) {
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        } else {
            WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED
        }
        if (params.flags == flags && params.softInputMode == mode) return

        params.flags = flags
        params.softInputMode = mode
        try {
            pushToWindow(view, params)
        } catch (_: Exception) {
        }
    }

    // Extra transparent room around the card while it tilts, so the window never clips its corners.
    private var padL = 0
    private var padT = 0
    private var padR = 0
    private var padB = 0
    private val scratchParams = WindowManager.LayoutParams()

    /** Sends the island window to the system. While the card tilts the window is a bit larger. */
    internal fun pushToWindow(view: View, params: WindowManager.LayoutParams) {
        val out = if ((padL or padT or padR or padB) == 0) {
            params
        } else {
            scratchParams.copyFrom(params)
            scratchParams.x = params.x - padL
            scratchParams.y = params.y - padT
            scratchParams.width = params.width + padL + padR
            scratchParams.height = params.height + padT + padB
            scratchParams
        }
        DynaNotchAccessibilityService.updateIslandOverlay(view, out)
    }

    private fun setLockPadding(view: View?, l: Int, t: Int, r: Int, b: Int) {
        padL = l
        padT = t
        padR = r
        padB = b
        if (view == null) return
        if (view.paddingLeft != l || view.paddingTop != t || view.paddingRight != r || view.paddingBottom != b) {
            view.setPadding(l, t, r, b)
        }
        (view.background as? NotchBackgroundDrawable)?.setInsets(l, t, r, b)
    }

    /**
     * Sideways + locked: the compact island is a vertical bar on the side edge where its portrait spot
     * ended up. When it opens, the card pops out of the bar as a small tilted pill, grows while it
     * sweeps up to the top of the screen right beside the bar, and levels out. The bar itself stays
     * (drawn by [IslandSideBarWindow]). Returns false when it does not apply.
     */
    internal fun applyLockedPosition(params: WindowManager.LayoutParams): Boolean {
        val view = islandView
        val center = lockedBarCenter()
        if (center == null) {
            if (padL or padT or padR or padB != 0) setLockPadding(view, 0, 0, 0, 0)
            if (view != null && view.rotation != 0f) view.rotation = 0f
            return false
        }
        val rotation = displayRotation()
        val bounds = getAvailableDisplayBounds()
        val thickness = dp(compactHeightProvider())
        val barLeft = center.x - thickness / 2f
        val barRight = center.x + thickness / 2f
        val gap = dp(9)
        val p1 = barStandInProgress(params)
        val t = expansionProgress(params)
        val barRotation = rotation == android.view.Surface.ROTATION_90
        val w = params.width
        val h = params.height

        // Three stops: the bar, the small pill (just touching the bar), the open card.
        val barX = if (barRotation) barLeft else barRight - w
        val barY = center.y - h / 2f
        val pillX = if (barRotation) barRight - thickness * 0.1f else barLeft + thickness * 0.1f - w
        val pillY = center.y - h / 2f - thickness * 0.3f
        val cardX = if (barRotation) barRight + gap else barLeft - gap - w
        val cardY = (bounds.top + dp(12)).toFloat()

        // The card rises early and settles slowly; sideways it barely moves.
        val ty = 1f - Math.pow((1f - t).toDouble(), 1.5).toFloat()
        params.x = (barX + (pillX - barX) * p1 + (cardX - pillX) * t).toInt()
        params.y = (barY + (pillY - barY) * p1 + (cardY - pillY) * ty).toInt()
        clampPosition(params)

        // Tilt: leans into the travel direction (right end up when the bar is on the left),
        // big while the card is small, level once it has arrived.
        val tilt = TILT_DEGREES * Math.pow((1f - t).toDouble(), 0.6).toFloat() * p1
        val rot = if (barRotation) -tilt else tilt
        val pvx = if (barRotation) 0f else w.toFloat()
        val pvy = h / 2f

        var l = 0
        var tp = 0
        var r = 0
        var bt = 0
        if (tilt > 0.2f) {
            val a = Math.toRadians(rot.toDouble())
            val cs = kotlin.math.cos(a).toFloat()
            val sn = kotlin.math.sin(a).toFloat()
            var minX = 0f
            var maxX = w.toFloat()
            var minY = 0f
            var maxY = h.toFloat()
            for (corner in 0..3) {
                val px = if (corner and 1 == 0) 0f else w.toFloat()
                val py = if (corner and 2 == 0) 0f else h.toFloat()
                val dx = px - pvx
                val dy = py - pvy
                val rx = pvx + dx * cs - dy * sn
                val ry = pvy + dx * sn + dy * cs
                if (rx < minX) minX = rx
                if (rx > maxX) maxX = rx
                if (ry < minY) minY = ry
                if (ry > maxY) maxY = ry
            }
            l = minOf(kotlin.math.ceil(-minX).toInt() + 2, params.x - bounds.left).coerceAtLeast(0)
            tp = minOf(kotlin.math.ceil(-minY).toInt() + 2, params.y - bounds.top).coerceAtLeast(0)
            r = minOf(kotlin.math.ceil(maxX - w).toInt() + 2, bounds.right - (params.x + w)).coerceAtLeast(0)
            bt = minOf(kotlin.math.ceil(maxY - h).toInt() + 2, bounds.bottom - (params.y + h)).coerceAtLeast(0)
        }
        setLockPadding(view, l, tp, r, bt)
        if (view != null) {
            if (tilt > 0.2f) {
                view.pivotX = l + pvx
                view.pivotY = tp + pvy
                view.rotation = rot
            } else if (view.rotation != 0f) {
                view.rotation = 0f
            }
        }

        return true
    }

    internal fun clampPosition(params: WindowManager.LayoutParams) {
        val bounds = getAvailableDisplayBounds()

        val maxX = (bounds.right - params.width)
            .coerceAtLeast(bounds.left)

        val maxY = (bounds.bottom - params.height)
            .coerceAtLeast(bounds.top)

        params.x = params.x.coerceIn(bounds.left, maxX)
        params.y = params.y.coerceIn(bounds.top, maxY)
    }
}

/** The card starts as a copy of itself at this scale, popping out of the bar. */
private const val START_SCALE = 0.4f

/** Tilt (degrees) of the small pill as it leaves the bar; it levels out as the card opens. */
private const val TILT_DEGREES = 12f
