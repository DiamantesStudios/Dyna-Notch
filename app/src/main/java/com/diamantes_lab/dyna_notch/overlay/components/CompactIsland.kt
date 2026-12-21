package com.diamantes_lab.dyna_notch.overlay.components

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.diamantes_lab.dyna_notch.ActivityModuleRegistry
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandParse
import com.diamantes_lab.dyna_notch.overlay.activities.hotspot.HotspotInfo
import com.diamantes_lab.dyna_notch.overlay.activities.map.parseNavigationInfo

/**
 * Everything the compact pill needs, so it renders identically in the overlay
 * and in previews. Either [activity] or [legacyType] is set.
 */
internal data class CompactModel(
    val activity: IslandActivity?,
    val legacyType: String? = null,
    val legacySymbol: String? = null,
    val scale: Float = 1f,
    val totalCount: Int = 1,
    val notchMode: Boolean = false,
    /** Compact pill size in dp (0 = unknown). Very narrow pills show just the icon. */
    val widthDp: Float = 0f,
    val heightDp: Float = 0f,
    /** Notification activity: how many are waiting, and which app the current one is from. */
    val notificationCount: Int = 0,
    val notificationPackage: String = ""
)

private const val NARROW_PILL_DP = 72f

/** Compact pill / notch content, moved unchanged from IslandOverlayService.renderCompactActivity. */
internal fun Context.renderCompactIsland(container: LinearLayout, model: CompactModel) {
    if (model.notchMode) {
        container.setPadding(dp(18), dp(4), dp(18), dp(4))
    } else {
        container.setPadding(dp(9), dp(4), dp(9), dp(4))
    }

    val activity = model.activity

    if (activity == null && model.legacyType == null) {
        container.visibility = View.GONE
        return
    }

    container.visibility = View.VISIBLE
    container.orientation = LinearLayout.HORIZONTAL
    container.gravity = Gravity.CENTER_VERTICAL

    // Very small pill (e.g. 30-70dp wide): only the activity icon fits, centered.
    if (!model.notchMode && model.widthDp > 0f && model.widthDp < NARROW_PILL_DP) {
        container.setPadding(dp(2), dp(2), dp(2), dp(2))
        container.gravity = Gravity.CENTER
        if (model.heightDp > model.widthDp) {
            // Vertical bar (Lock island position, phone sideways): icon sits at the bottom end.
            container.gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
            container.setPadding(dp(2), dp(2), dp(2), dp(9))
        }
        val narrowType = activity?.type ?: model.legacyType!!
        val narrowSymbol = activity?.let { ActivityModuleRegistry.getSymbol(it.type) }
            ?: model.legacySymbol.orEmpty()
        val limit = if (model.heightDp > 0f) minOf(model.widthDp, model.heightDp) else model.widthDp
        val side = (limit - 8f).coerceIn(12f, 22f).toInt()
        container.addView(
            iosBadge(narrowSymbol, accentColorForType(narrowType), side, 10f),
            LinearLayout.LayoutParams(dp(side), dp(side))
        )
        return
    }

    if (activity?.type == IslandEventContract.EVENT_NAVIGATION) {
        val nav = parseNavigationInfo(activity)
        val arrowView = ImageView(this).apply {
            setImageDrawable(
                if (nav.isAlert) createNavPointerIcon(IslandColors.AMBER)
                else createNavTurnArrowIcon(nav.direction, IslandColors.GREEN)
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        container.addView(arrowView, LinearLayout.LayoutParams(dp(16), dp(16)))
        container.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        if (nav.stepDistance.isNotBlank()) {
            val distText = iosText(nav.stepDistance, 12f, Color.WHITE, IOSType.MEDIUM, tabular = true)
            container.addView(distText)
        }
        return
    }

    if (activity != null &&
        (activity.type == IslandEventContract.EVENT_DOWNLOAD ||
                activity.type == IslandEventContract.EVENT_FILE_TRANSFER)
    ) {
        renderCompactDownload(container, activity.type, activity.progress, activity.indeterminate)
        return
    }

    if (activity?.type == IslandEventContract.EVENT_UNLOCK) {
        renderCompactUnlock(container, activity.description)
        return
    }

    if (activity?.type == IslandEventContract.EVENT_AUDIO || (activity == null && model.legacyType == IslandEventContract.EVENT_AUDIO)) {
        val pct = Regex("(\\d{1,3})\\s*%")
            .find(activity?.let { it.title + " " + it.subtitle + " " + it.description }.orEmpty())
            ?.groupValues?.get(1)?.toIntOrNull() ?: -1
        renderCompactAudio(container, pct)
        return
    }

    if (activity != null &&
        (activity.type == IslandEventContract.EVENT_CHARGING ||
                activity.type == IslandEventContract.EVENT_BATTERY)
    ) {
        renderCompactBattery(
            container,
            activity.type,
            if (activity.progress > 0f) (activity.progress * 100f).toInt() else null
        )
        return
    }

    if (activity == null &&
        (model.legacyType == IslandEventContract.EVENT_CHARGING ||
                model.legacyType == IslandEventContract.EVENT_BATTERY)
    ) {
        renderCompactBattery(container, model.legacyType.orEmpty())
        return
    }

    val scale = model.scale
    val type = activity?.type ?: model.legacyType!!
    val accent = compactAccentFor(type)
    val iconSize = (20f * scale.coerceIn(0.85f, 1.18f)).toInt()
    // Right-hand readout (ETA, gate, status word, score) for activities without a timer of their own.
    val status = activity?.let { compactStatus(it, accent) }
    val notificationIcon = if (activity?.type == IslandEventContract.EVENT_NOTIFICATIONS) {
        appIconView(model.notificationPackage.ifBlank { activity.sourcePackage })
    } else {
        null
    }

    if (
        activity?.type == IslandEventContract.EVENT_MEDIA &&
        !activity.artworkUri.isNullOrBlank()
    ) {
        val artwork = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(IslandColors.SURFACE_ELEVATED, 8f)
            clipToOutline = true
            ArtworkLoader.load(context, this, activity.artworkUri)
        }

        container.addView(
            artwork,
            LinearLayout.LayoutParams(dp(iconSize), dp(iconSize))
        )
    } else if (notificationIcon != null) {
        // The app the notification came from, not a generic bell.
        container.addView(
            notificationIcon,
            LinearLayout.LayoutParams(dp(iconSize), dp(iconSize))
        )
    } else {
        val symbol = activity?.let { ActivityModuleRegistry.getSymbol(it.type) }
            ?: model.legacySymbol.orEmpty()
        val leading = iosBadge(symbol, accent, 22, (11.5f * scale.coerceIn(0.85f, 1.18f)))

        container.addView(
            leading,
            LinearLayout.LayoutParams(dp(22), dp(22))
        )
    }

    container.addView(
        View(this),
        LinearLayout.LayoutParams(0, 1, 1f)
    )

    val totalCount = model.totalCount
    when {
        activity?.type == IslandEventContract.EVENT_MEDIA -> {
            container.addView(
                createWaveformBars(
                    color = IslandColors.AMBER,
                    barCount = 4,
                    active = activity.state != IslandEventContract.STATE_PAUSED
                )
            )
        }

        activity?.type == IslandEventContract.EVENT_CALLS && activity.startedAt > 0L -> {
            container.addView(tickingElapsedText(activity.startedAt, IslandColors.GREEN))
        }

        activity?.type == IslandEventContract.EVENT_SCREEN_RECORDING -> {
            // Pulsing red dot + a timer that keeps counting while the pill is collapsed.
            val rec = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            rec.addView(createPulseDot(IslandColors.RED, 6))
            addSpace(rec, 5)
            rec.addView(
                if (activity.startedAt > 0L) {
                    tickingElapsedText(activity.startedAt, IslandColors.RED)
                } else {
                    iosText("REC", 12f, IslandColors.RED, IOSType.MEDIUM, bold = true)
                }
            )
            container.addView(rec)
        }

        (activity?.type == IslandEventContract.EVENT_TIMER ||
                activity?.type == IslandEventContract.EVENT_STOPWATCH) &&
                (activity.description.isNotBlank() || activity.startedAt > 0L) -> {
            if (activity.description.isBlank()) {
                container.addView(tickingElapsedText(activity.startedAt, IslandColors.AMBER))
            } else {
                container.addView(
                    iosText(activity.description, 12f, IslandColors.AMBER, IOSType.MEDIUM, tabular = true)
                )
            }
        }

        activity?.type == IslandEventContract.EVENT_TRANSIT &&
                IslandParse.minutes(activity.title, activity.subtitle, activity.description) != null -> {
            val minutes = IslandParse.minutes(activity.title, activity.subtitle, activity.description)
            container.addView(
                iosText("${minutes}m", 12f, IslandColors.CYAN, IOSType.MEDIUM, tabular = true)
            )
        }

        activity?.type == IslandEventContract.EVENT_PAYMENT &&
                IslandParse.amount(activity.title, activity.subtitle, activity.description) != null -> {
            container.addView(
                iosText(
                    IslandParse.amount(activity.title, activity.subtitle, activity.description)!!,
                    12f, IslandColors.GREEN, IOSType.MEDIUM, tabular = true
                )
            )
        }

        activity?.type == IslandEventContract.EVENT_SHAZAM -> {
            container.addView(
                createWaveformBars(color = IslandColors.BLUE, barCount = 4, active = true)
            )
        }

        activity?.type == IslandEventContract.EVENT_HOTSPOT &&
                HotspotInfo.count(activity) >= 0 &&
                getSharedPreferences(IslandEventContract.PREFS_NAME, Context.MODE_PRIVATE)
                    .getBoolean(IslandEventContract.KEY_HOTSPOT_COUNT_COMPACT, true) -> {
            container.addView(
                iosText(
                    HotspotInfo.count(activity).toString(),
                    12f, IslandColors.TEAL, IOSType.MEDIUM, tabular = true
                )
            )
        }

        activity?.type == IslandEventContract.EVENT_SPORTS && status != null -> {
            val live = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            live.addView(createPulseDot(IslandColors.RED, 6))
            addSpace(live, 5)
            live.addView(iosText(status.first, 12f, status.second, IOSType.MEDIUM, bold = true, tabular = true))
            container.addView(live)
        }

        status != null -> {
            container.addView(
                iosText(status.first, 12f, status.second, IOSType.MEDIUM, bold = true, tabular = true)
            )
        }

        activity?.type == IslandEventContract.EVENT_NOTIFICATIONS -> {
            if (model.notificationCount > 1) {
                container.addView(
                    iosText(
                        model.notificationCount.coerceAtMost(99).toString(),
                        11f, IslandColors.CYAN, IOSType.MEDIUM, bold = true, tabular = true
                    ).apply {
                        gravity = Gravity.CENTER
                        background = rounded(tint(IslandColors.CYAN), 9f)
                        setPadding(dp(6), dp(2), dp(6), dp(2))
                    }
                )
            } else {
                container.addView(createDot(accent, 6))
            }
        }

        activity != null && !activity.indeterminate && activity.progress > 0f -> {
            container.addView(
                createProgress(activity.progress, false, accent),
                LinearLayout.LayoutParams(dp(24), dp(3))
            )
        }

        totalCount > 1 -> {
            val badge = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(createDot(accent, 5))
                addSpace(this, 3)
                addView(createDot(IslandColors.TEXT_SECONDARY, 5))
            }
            container.addView(badge)
        }

        else -> {
            container.addView(createDot(accent, 6))
        }
    }
}


/** Compact accent. Recording / sports are red, delivery orange, rides green; the rest follow the shared accent. */
private fun compactAccentFor(type: String): Int = when (type) {
    IslandEventContract.EVENT_SCREEN_RECORDING,
    IslandEventContract.EVENT_SPORTS -> IslandColors.RED
    IslandEventContract.EVENT_DELIVERY -> IslandColors.ORANGE
    IslandEventContract.EVENT_RIDE -> IslandColors.GREEN
    else -> accentColorForType(type)
}

/**
 * Short right-hand readout and its color for activities that have no timer of their own:
 * delivery / ride ETA, flight gate or status, booking status, live score. Null = nothing useful
 * to show, so the pill keeps its progress bar or dot.
 */
private fun compactStatus(activity: IslandActivity, accent: Int): Pair<String, Int>? {
    val title = activity.title
    val subtitle = activity.subtitle
    val description = activity.description
    val all = listOf(title, subtitle, description).joinToString(" • ")

    return when (activity.type) {
        IslandEventContract.EVENT_DELIVERY,
        IslandEventContract.EVENT_RIDE -> when {
            IslandParse.has(all, "delivered") -> "Delivered" to IslandColors.GREEN
            IslandParse.has(all, "arrived") -> "Arrived" to IslandColors.GREEN
            else -> IslandParse.minutes(title, subtitle, description)?.let { "${it}m" to accent }
                ?: IslandParse.clock(title, subtitle, description)?.let { it to accent }
        }

        IslandEventContract.EVENT_FLIGHT -> when {
            IslandParse.has(all, "cancel") -> "Cancelled" to IslandColors.RED
            IslandParse.has(all, "delay") -> "Delayed" to IslandColors.AMBER
            else -> IslandParse.gate(title, subtitle, description)?.let { "Gate $it" to Color.WHITE }
                ?: if (IslandParse.has(all, "boarding")) {
                    "Boarding" to IslandColors.GREEN
                } else {
                    IslandParse.route(title, subtitle, description)?.let { it to Color.WHITE }
                }
        }

        IslandEventContract.EVENT_BOOKING -> when {
            IslandParse.has(all, "cancel") -> "Cancelled" to IslandColors.RED
            IslandParse.has(all, "tomorrow") -> "Tomorrow" to IslandColors.AMBER
            IslandParse.has(all, "today") -> "Today" to IslandColors.AMBER
            IslandParse.has(all, "confirm") -> "Confirmed" to IslandColors.GREEN
            else -> null
        }

        IslandEventContract.EVENT_UPDATE ->
            activity.subtitle.takeIf { it.isNotBlank() }?.let { it to accent }

        IslandEventContract.EVENT_SPORTS ->
            IslandParse.score(title, subtitle, description)?.let { it to Color.WHITE }
                ?: ("LIVE" to IslandColors.RED)

        else -> null
    }
}

/** A timer readout that keeps counting by itself while the pill is collapsed (no re-render needed). */
private fun Context.tickingElapsedText(startedAt: Long, color: Int): TextView {
    val view = iosText(formatElapsed(startedAt), 12f, color, IOSType.MEDIUM, tabular = true)
    val tick = object : Runnable {
        override fun run() {
            view.text = formatElapsed(startedAt)
            view.postDelayed(this, 1000L)
        }
    }
    view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
            v.removeCallbacks(tick)
            v.postDelayed(tick, 1000L)
        }

        override fun onViewDetachedFromWindow(v: View) {
            v.removeCallbacks(tick)
        }
    })
    return view
}

/** A dot that gently pulses while it is on screen (recording / live). */
private fun Context.createPulseDot(color: Int, sizeDp: Int): View {
    val dot = createDot(color, sizeDp)
    dot.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        private var animator: ValueAnimator? = null

        override fun onViewAttachedToWindow(v: View) {
            animator?.cancel()
            animator = ValueAnimator.ofFloat(1f, 0.3f).apply {
                duration = 800L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                addUpdateListener { v.alpha = it.animatedValue as Float }
                start()
            }
        }

        override fun onViewDetachedFromWindow(v: View) {
            animator?.cancel()
            animator = null
            v.alpha = 1f
        }
    })
    return dot
}

/** The app's own launcher icon as a small rounded square, or null when it can't be loaded. */
private fun Context.appIconView(packageName: String): ImageView? {
    if (packageName.isBlank()) return null
    return try {
        val icon = packageManager.getApplicationIcon(packageName)
        ImageView(this).apply {
            setImageDrawable(icon)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(IslandColors.SURFACE_ELEVATED, 6f)
            clipToOutline = true
        }
    } catch (_: Exception) {
        null
    }
}
