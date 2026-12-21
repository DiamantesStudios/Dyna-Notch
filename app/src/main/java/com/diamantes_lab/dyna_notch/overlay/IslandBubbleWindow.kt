package com.diamantes_lab.dyna_notch.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.Log
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import com.diamantes_lab.dyna_notch.DynaNotchAccessibilityService
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.components.formatElapsed
import com.diamantes_lab.dyna_notch.overlay.components.EventIconDrawable
import com.diamantes_lab.dyna_notch.overlay.components.IslandSpring
import com.diamantes_lab.dyna_notch.overlay.components.accentColorForType
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.withPressScale

/** How other running activities are shown next to the island (Settings > Customize). */
internal object MultitaskStyle {
    const val KEY = "multitask_style"

    const val OFF = "off"
    const val APPLE = "apple"
    const val CIRCLE = "circle"
    const val FLUID = "fluid"
    const val FLUID_APP = "fluid_app"
    const val CARDS = "cards"

    val ALL = listOf(OFF, APPLE, CIRCLE, FLUID, FLUID_APP, CARDS)

    fun read(prefs: android.content.SharedPreferences): String {
        val value = prefs.getString(KEY, APPLE) ?: APPLE
        return if (value in ALL) value else APPLE
    }
}

/**
 * Second overlay window that follows the island's window and shows the next activity as a
 * detached bubble (Apple / Circle / Fluid / Fluid App) or a stacked card strip (Cards).
 * Tapping it makes that activity the main one.
 */
internal class IslandBubbleWindow(
    private val context: Context,
    private val pill: IslandWindow,
    private val onSelect: (String) -> Unit
) {
    private var view: FrameLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var builtStyle: String? = null
    private var builtKey: String? = null

    private val prefs by lazy {
        context.getSharedPreferences(IslandEventContract.PREFS_NAME, Context.MODE_PRIVATE)
    }

    // iOS-style pop for the round bubble (Apple / Circle / Fluid / Fluid App): it buds out of the
    // island's right end on a spring and shrinks back into it. 0 = tucked under the island, 1 = at rest.
    private val popSpring = IslandSpring(1f, stiffness = 380f, dampingRatio = 0.62f)
    private var popTravel = 0f
    private var popExiting = false
    private var popRunning = false
    private var popBlur = false
    private var popLastNanos = 0L
    private val popFrame = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val v = view
            if (v == null) {
                popRunning = false
                popLastNanos = 0L
                return
            }
            val dt = if (popLastNanos == 0L) {
                1f / 60f
            } else {
                (frameTimeNanos - popLastNanos) / 1_000_000_000f
            }
            popLastNanos = frameTimeNanos
            popSpring.step(dt)
            applyPop(v)
            reposition()

            val done = if (popExiting) {
                popSpring.value < 0.03f
            } else {
                popSpring.isSettled(0.004f, 0.02f)
            }
            if (!done) {
                Choreographer.getInstance().postFrameCallback(this)
                return
            }
            popRunning = false
            popLastNanos = 0L
            if (popExiting) {
                // Fully tucked back into the island: now the window can go.
                hide(animate = false)
            } else {
                popSpring.snapTo(1f)
                applyPop(v)
                reposition()
            }
        }
    }

    private var cardCount = 1
    private val cardViews = ArrayList<View>()
    private var lastX = Int.MIN_VALUE
    private var lastY = Int.MIN_VALUE
    private var lastW = -1
    private var lastH = -1
    private val cardTitles = HashMap<String, android.widget.TextView>()
    private val cardValues = HashMap<String, android.widget.TextView>()

    // Cards style while collapsed: one small pill (icon + live value) per other activity.
    private var pillMode = false

    // HyperOS style + Cards: the collapsed indicator is a round bubble beside the island (not arcs).
    private var hyperBubble = false
    private var pillActivities: List<IslandActivity> = emptyList()
    private val pillValues = HashMap<String, android.widget.TextView>()
    private val tickHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            if (view == null || !pillMode) return
            pillActivities.forEach { a -> pillValues[a.id]?.text = pillValueFor(a) }
            tickHandler.postDelayed(this, 1000L)
        }
    }

    private fun pillValueFor(a: IslandActivity): String = when (a.type) {
        IslandEventContract.EVENT_TIMER,
        IslandEventContract.EVENT_STOPWATCH ->
            a.description.ifBlank { if (a.startedAt > 0L) formatElapsed(a.startedAt) else a.title.take(8) }
        IslandEventContract.EVENT_CALLS,
        IslandEventContract.EVENT_SCREEN_RECORDING,
        IslandEventContract.EVENT_SCREEN_CAST ->
            if (a.startedAt > 0L) formatElapsed(a.startedAt) else a.title.take(8)
        else -> a.subtitle.ifBlank { a.title }.take(9)
    }

    fun show(style: String, others: List<IslandActivity>, expanded: Boolean) {
        if (expanded && style != MultitaskStyle.CARDS) {
            // A round bubble never lives beside an open card: it already shrank back into the island.
            // This makes sure no late update can pop it back out (or keep it) while the card is open.
            Log.d(TAG, "show ignored: card open, style=$style, caller=${caller()}")
            hide(animate = true)
            return
        }
        Log.d(TAG, "show style=$style expanded=$expanded exiting=$popExiting caller=${caller()}")
        val secondary = others.firstOrNull() ?: return
        pillMode = style == MultitaskStyle.CARDS && !expanded
        hyperBubble = pillMode && IslandStyle.isHyper(context)
        val cards = if (pillMode) others.take(1) else others.take(4)
        pillActivities = cards
        if (style == MultitaskStyle.CARDS && !pillMode) {
            cards.forEach { a ->
                cardTitles[a.id]?.text = a.title
                cardValues[a.id]?.text = a.subtitle
            }
        }
        if (pillMode) cards.forEach { a -> pillValues[a.id]?.text = pillValueFor(a) }
        val key = if (style == MultitaskStyle.CARDS) {
            (if (hyperBubble) "hbubble|" else if (pillMode) "pills|" else "cards|") +
                cards.joinToString(",") { "${it.id}|${it.type}" }
        } else {
            "${secondary.id}|${secondary.type}"
        }
        val existing = view
        if (existing != null && builtStyle == style && builtKey == key) {
            if (popExiting) {
                // The island collapsed again before the bubble finished leaving: pop it back out.
                popExiting = false
                existing.isClickable = true
                popSpring.stiffness = AnimationPrefs.stiffness(prefs, 380f)
                popSpring.dampingRatio = AnimationPrefs.damping(prefs, 0.62f)
                popSpring.target = 1f
                startPopLoop()
            }
            reposition()
            return
        }

        // A bubble already on screen being swapped for another one pops in place; a new one buds out.
        val replacing = existing != null && builtStyle == style && !popExiting
        val popIn = style != MultitaskStyle.CARDS &&
                !pill.verticalBarActive() &&
                !AnimationPrefs.reduce(prefs)

        hide(animate = builtKey?.startsWith("cards|") == true)

        val root = FrameLayout(context)
        val lp = createParams()
        if (pillMode && !hyperBubble) {
            // The arc window overlaps the island, so it must never swallow taps meant for the island.
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        if (style == MultitaskStyle.CARDS) {
            cardCount = cards.size
            if (hyperBubble) {
                val next = cards.first()
                buildBubble(root, MultitaskStyle.APPLE, next)
                root.setOnClickListener { onSelect(next.id) }
                root.withPressScale(0.92f)
            } else if (pillMode) {
                buildPills(root, cards)
            } else {
                buildCards(root, cards)
            }
        } else {
            buildBubble(root, style, secondary)
            root.setOnClickListener {
                if (pill.verticalBarActive()) {
                    sinkIntoBar(root) { onSelect(secondary.id) }
                } else {
                    onSelect(secondary.id)
                }
            }
            root.withPressScale(0.92f)
        }

        if (popIn) {
            popTravel = if (replacing) 0f else popTravelFor(style)
            popSpring.snapTo(if (replacing) 0.55f else 0f)
            popSpring.stiffness = AnimationPrefs.stiffness(prefs, 380f)
            popSpring.dampingRatio = AnimationPrefs.damping(prefs, 0.62f)
            popSpring.target = 1f
            popBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && AnimationPrefs.blur(prefs)
            applyPop(root)
        }

        lastX = Int.MIN_VALUE
        lastW = -1
        params = lp
        view = root
        builtStyle = style
        builtKey = key

        reposition()
        val attached = try {
            DynaNotchAccessibilityService.addExtraOverlay(root, lp)
        } catch (_: Exception) {
            false
        }
        if (!attached) {
            stopPop()
            view = null
            params = null
            return
        }
        if (style == MultitaskStyle.CARDS && !pillMode && cardViews.isNotEmpty()) {
            // Cards drop out from under the island one after another, with a soft overshoot.
            val step = context.dp(CARD_H + CARD_GAP).toFloat()
            cardViews.forEachIndexed { i, c ->
                c.alpha = 0f
                c.scaleX = 0.88f
                c.scaleY = 0.88f
                c.translationY = -step * (i + 1) * 0.9f
                c.animate()
                    .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setStartDelay(110L + i * 60L)
                    .setDuration(320L)
                    .setInterpolator(android.view.animation.OvershootInterpolator(0.8f))
                    .start()
            }
        } else if (pill.verticalBarActive() && style != MultitaskStyle.CARDS) {
            // Locked sideways: the bubble pops out of the bar's end (scales up from the bar side).
            root.pivotX = lp.width / 2f
            root.pivotY = lp.height.toFloat()
            root.scaleX = 0.4f
            root.scaleY = 0.4f
            root.alpha = 0f
            root.animate()
                .alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(260L)
                .setInterpolator(android.view.animation.OvershootInterpolator(1.3f))
                .start()
        } else if (popIn) {
            startPopLoop()
        } else {
            root.alpha = 0f
            root.animate().alpha(1f).setDuration(180L).start()
        }
        tickHandler.removeCallbacks(ticker)
        if (pillMode) tickHandler.postDelayed(ticker, 1000L)
    }

    fun hide(animate: Boolean = false) {
        // Round bubble: shrink back into the island first, the window is removed when that ends.
        if (animate && beginPopExit()) return
        Log.d(TAG, "hide animate=$animate hasView=${view != null} caller=${caller()}")
        tickHandler.removeCallbacks(ticker)
        stopPop()
        val v = view ?: return
        if (cardViews.isEmpty()) {
            // Round bubble: make it invisible first so a window that lingers a moment can never show it.
            v.animate().cancel()
            v.alpha = 0f
            v.visibility = View.GONE
        }
        val cards = ArrayList(cardViews)
        view = null
        params = null
        builtStyle = null
        builtKey = null
        cardViews.clear()
        val remove = {
            try {
                DynaNotchAccessibilityService.removeExtraOverlay(v)
            } catch (_: Exception) {
            }
        }
        if (animate && cards.isNotEmpty()) {
            // Cards shrink toward the island and fade together, in step with the island collapsing.
            // (No long slide: a window clips children, so a big translation looks like cards being cut off.)
            val step = context.dp(CARD_H + CARD_GAP).toFloat()
            cards.forEachIndexed { i, c ->
                c.animate().cancel()
                c.pivotX = c.width / 2f
                c.pivotY = 0f
                c.animate()
                    .alpha(0f).scaleX(0.6f).scaleY(0.6f).translationY(-step * 0.3f * (i + 1))
                    .setStartDelay(i * 18L)
                    .setDuration(190L)
                    .setInterpolator(android.view.animation.PathInterpolator(0.4f, 0f, 0.8f, 0.4f))
                    .start()
            }
            v.postDelayed({ remove() }, 190L + cards.size * 18L + 30L)
        } else {
            remove()
        }
    }

    /** Locked sideways: the tapped bubble shrinks into the bar, then [done] swaps the activities. */
    private fun sinkIntoBar(v: View, done: () -> Unit) {
        v.isClickable = false
        v.animate().cancel()
        v.pivotX = v.width / 2f
        v.pivotY = v.height.toFloat()
        v.animate()
            .scaleX(0.4f).scaleY(0.4f).alpha(0.2f)
            .setDuration(110L)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
                done()
                // Nothing was rebuilt (swap refused): bring the same bubble back.
                v.postDelayed({
                    if (view === v) {
                        v.isClickable = true
                        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(160L).start()
                    }
                }, 60L)
            }
            .start()
    }

    /** How far (px) the bubble starts tucked back toward the island before it springs out. */
    private fun popTravelFor(style: String): Float {
        if (style == MultitaskStyle.FLUID_APP) return 0f
        val h = pill.layoutParams?.height ?: context.dp(36)
        val d = h.coerceIn(context.dp(30), context.dp(44))
        val gap = when (style) {
            MultitaskStyle.APPLE -> context.dp(8)
            MultitaskStyle.CIRCLE -> context.dp(10)
            else -> -context.dp(5)
        }
        return gap + d * 0.75f
    }

    /** Scale, fade and (optional) blur of the bubble for the current spring value. */
    private fun applyPop(v: View) {
        val p = popSpring.value
        val s = (0.35f + 0.65f * p).coerceIn(0.02f, 1f)
        v.scaleX = s
        v.scaleY = s
        v.alpha = (p * 2.4f).coerceIn(0f, 1f)
        if (popBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val r = ((1f - p) * 9f).coerceIn(0f, 9f)
            v.setRenderEffect(
                if (r < 0.5f) null
                else android.graphics.RenderEffect.createBlurEffect(r, r, android.graphics.Shader.TileMode.CLAMP)
            )
        }
    }

    private fun startPopLoop() {
        if (popRunning) return
        popRunning = true
        popLastNanos = 0L
        Choreographer.getInstance().postFrameCallback(popFrame)
    }

    private fun stopPop() {
        if (popRunning) Choreographer.getInstance().removeFrameCallback(popFrame)
        popRunning = false
        popLastNanos = 0L
        popExiting = false
        popTravel = 0f
        popSpring.snapTo(1f)
    }

    /** Starts the shrink-into-the-island exit. False when this bubble has no pop (cards, sideways bar, reduced motion). */
    private fun beginPopExit(): Boolean {
        val v = view ?: return false
        val style = builtStyle ?: return false
        if (style == MultitaskStyle.CARDS || pill.verticalBarActive() || AnimationPrefs.reduce(prefs)) {
            return false
        }
        if (popExiting) return true
        Log.d(TAG, "exit begins caller=${caller()}")
        popExiting = true
        v.isClickable = false
        popSpring.stiffness = AnimationPrefs.stiffness(prefs, 560f)
        popSpring.dampingRatio = 1f
        popSpring.target = 0f
        startPopLoop()
        return true
    }

    /** Called every island frame (the pill springs), so the bubble stays attached to it. */
    fun reposition() {
        val v = view ?: return
        val lp = params ?: return
        val p = pill.layoutParams ?: return
        val style = builtStyle ?: return

        // Lock island position + sideways: the island is a vertical bar, the bubble sits above it.
        val vertical = pill.verticalBarActive()
        val d = if (vertical) {
            p.width.coerceIn(context.dp(30), context.dp(44))
        } else {
            p.height.coerceIn(context.dp(30), context.dp(44))
        }

        when (style) {
            MultitaskStyle.CARDS -> if (pillMode && hyperBubble) {
                // HyperOS: a round bubble right beside the island, like HyperIsland.
                lp.width = d
                lp.height = d
                lp.x = p.x + p.width + context.dp(6)
                lp.y = p.y + (p.height - d) / 2
                val bounds = pill.getAvailableDisplayBounds()
                lp.x = lp.x.coerceAtMost(bounds.right - d - context.dp(4))
            } else if (pillMode) {
                // Collapsed: thin arcs hugging both ends of the island ( island ).
                lp.width = p.width + 2 * context.dp(ARC_W)
                lp.height = p.height + 2 * context.dp(ARC_V)
                lp.x = p.x - context.dp(ARC_W)
                lp.y = p.y - context.dp(ARC_V)
                val bounds = pill.getAvailableDisplayBounds()
                lp.width = lp.width.coerceAtMost(bounds.right - lp.x).coerceAtLeast(context.dp(40))
            } else {
                // Expanded: every other running event gets its own full card below the island.
                lp.width = p.width
                lp.height = cardCount * context.dp(CARD_H) + (cardCount - 1) * context.dp(CARD_GAP)
                lp.x = p.x
                lp.y = p.y + p.height + context.dp(CARD_GAP)
            }
            else -> if (vertical) {
                lp.width = d
                lp.height = d
                val bar = pill.lockedBarRect()
                val bounds = pill.getAvailableDisplayBounds()
                val centerX = bar?.centerX() ?: (p.x + p.width / 2)
                val top = bar?.top ?: p.y
                val bottom = bar?.bottom ?: (p.y + p.height)
                lp.x = centerX - d / 2
                var y = top - d - context.dp(6)
                // No room above the bar (bar near the top edge): put the bubble below it.
                if (y < bounds.top + context.dp(4)) y = bottom + context.dp(6)
                lp.y = y
            } else {
                lp.width = d
                lp.height = d
                val gap = when (style) {
                    MultitaskStyle.APPLE -> context.dp(8)
                    MultitaskStyle.CIRCLE -> context.dp(10)
                    MultitaskStyle.FLUID -> -context.dp(5)
                    else -> -(d + context.dp(2)) // FLUID_APP: sits inside the pill's right end
                }
                lp.x = p.x + p.width + gap
                lp.y = p.y + (p.height - d) / 2

                val bounds = pill.getAvailableDisplayBounds()
                lp.x = lp.x.coerceAtMost(bounds.right - d - context.dp(4))
                // While popping, the bubble sits tucked toward the island and springs out to its spot.
                lp.x -= ((1f - popSpring.value) * popTravel).toInt()
            }
        }

        if (lp.x == lastX && lp.y == lastY && lp.width == lastW && lp.height == lastH) return
        lastX = lp.x
        lastY = lp.y
        lastW = lp.width
        lastH = lp.height
        try {
            DynaNotchAccessibilityService.updateExtraOverlay(v, lp)
        } catch (_: Exception) {
        }
    }

    private fun createParams(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            context.dp(36),
            context.dp(36),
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

    private fun buildBubble(root: FrameLayout, style: String, secondary: IslandActivity) {
        val accent = accentColorForType(secondary.type)
        root.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.BLACK)
            if (style == MultitaskStyle.CIRCLE) {
                setStroke(context.dp(2), (accent and 0x00FFFFFF) or 0x99000000.toInt())
            } else {
                setStroke(context.dp(1), 0x33FFFFFF)
            }
        }
        val icon = ImageView(context).apply {
            setImageDrawable(EventIconDrawable(secondary.type, accent))
            val pad = context.dp(8)
            setPadding(pad, pad, pad, pad)
        }
        root.addView(icon, FrameLayout.LayoutParams(-1, -1))
    }

    private fun buildCards(root: FrameLayout, cards: List<IslandActivity>) {
        cardTitles.clear()
        cardValues.clear()
        cardViews.clear()
        val hyperLook = IslandStyle.isHyper(context)
        val col = android.widget.LinearLayout(context).apply {
            orientation = android.widget.LinearLayout.VERTICAL
        }
        cards.forEachIndexed { i, a ->
            val accent = accentColorForType(a.type)
            val card = android.widget.LinearLayout(context).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val pad = context.dp(10)
                setPadding(pad, 0, context.dp(16), 0)
                background = if (hyperLook) {
                    // HyperOS: dark card with a soft accent glow along the bottom edge.
                    GradientDrawable(
                        GradientDrawable.Orientation.TOP_BOTTOM,
                        intArrayOf(0xFF0A0A0F.toInt(), 0xFF0A0A0F.toInt(), darken(accent, 0.34f))
                    ).apply {
                        cornerRadius = context.dp(28).toFloat()
                        setStroke(context.dp(1), 0x14FFFFFF)
                    }
                } else {
                    GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        intArrayOf((accent and 0x00FFFFFF) or 0x40000000, Color.BLACK, Color.BLACK)
                    ).apply {
                        cornerRadius = context.dp(22).toFloat()
                        setStroke(context.dp(1), 0x1FFFFFFF)
                    }
                }
                setOnClickListener { onSelect(a.id) }
                withPressScale(0.97f)
            }
            val iconWrap = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    cornerRadius = context.dp(12).toFloat()
                    setColor((accent and 0x00FFFFFF) or 0x40000000)
                }
            }
            iconWrap.addView(
                ImageView(context).apply {
                    setImageDrawable(EventIconDrawable(a.type, accent))
                    val pad = context.dp(7)
                    setPadding(pad, pad, pad, pad)
                },
                FrameLayout.LayoutParams(-1, -1)
            )
            card.addView(iconWrap, android.widget.LinearLayout.LayoutParams(context.dp(34), context.dp(34)))

            val textCol = android.widget.LinearLayout(context).apply {
                orientation = android.widget.LinearLayout.VERTICAL
            }
            val title = android.widget.TextView(context).apply {
                text = a.title
                setTextColor(Color.WHITE)
                textSize = 13f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val value = android.widget.TextView(context).apply {
                text = a.subtitle
                setTextColor(accent)
                textSize = 11f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            textCol.addView(title)
            textCol.addView(value)
            card.addView(
                textCol,
                android.widget.LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = context.dp(12) }
            )
            cardTitles[a.id] = title
            cardValues[a.id] = value
            cardViews.add(card)

            col.addView(
                card,
                android.widget.LinearLayout.LayoutParams(-1, context.dp(CARD_H)).apply {
                    if (i > 0) topMargin = context.dp(CARD_GAP)
                }
            )
        }
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
    }

    /**
     * Collapsed Cards: two thin arcs hugging the island's ends. The left one is a dim gray ("previous"),
     * the right one takes the colour of the next activity in the rotation.
     */
    private fun buildPills(root: FrameLayout, cards: List<IslandActivity>) {
        pillValues.clear()
        val next = cards.firstOrNull() ?: return
        val accent = accentColorForType(next.type)
        val stroke = context.dp(2).toFloat() + context.dp(1) / 2f
        val gap = context.dp(3).toFloat()
        val arcW = context.dp(ARC_W).toFloat()
        val leftPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = android.graphics.Paint.Cap.ROUND
            color = 0x66FFFFFF
        }
        val rightPaint = android.graphics.Paint(leftPaint).apply { color = (accent and 0x00FFFFFF) or (0xD0 shl 24) }
        val arcs = object : View(context) {
            private val box = android.graphics.RectF()
            override fun onDraw(canvas: android.graphics.Canvas) {
                val h = height.toFloat()
                val w = width.toFloat()
                val r = (h - 2f * context.dp(ARC_V)) / 2f + gap // radius of the arc around each island end
                val cy = h / 2f
                val sweep = 72f
                // left arc, centred on the left cap
                val lcx = arcW + (h - 2f * context.dp(ARC_V)) / 2f
                box.set(lcx - r, cy - r, lcx + r, cy + r)
                canvas.drawArc(box, 180f - sweep / 2f, sweep, false, leftPaint)
                // right arc, centred on the right cap
                val rcx = w - lcx
                box.set(rcx - r, cy - r, rcx + r, cy + r)
                canvas.drawArc(box, -sweep / 2f, sweep, false, rightPaint)
            }
        }
        root.addView(arcs, FrameLayout.LayoutParams(-1, -1))
    }

    private fun darken(color: Int, factor: Float): Int =
        Color.rgb(
            (Color.red(color) * factor).toInt(),
            (Color.green(color) * factor).toInt(),
            (Color.blue(color) * factor).toInt()
        )

    private fun caller(): String {
        val trace = Throwable().stackTrace
        return trace.drop(2).take(3).joinToString(" < ") { "${it.methodName}:${it.lineNumber}" }
    }

    private companion object {
        const val TAG = "DynaBubble"
        const val CARD_H = 60
        const val CARD_GAP = 8
        const val ARC_W = 10
        const val ARC_V = 5
    }
}
