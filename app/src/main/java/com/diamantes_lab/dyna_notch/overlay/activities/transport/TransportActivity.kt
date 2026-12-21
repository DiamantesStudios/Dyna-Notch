package com.diamantes_lab.dyna_notch.overlay.activities.transport

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.ActivityModuleRegistry
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.components.EventIconDrawable
import com.diamantes_lab.dyna_notch.overlay.components.IOSType
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.components.IslandRingView
import com.diamantes_lab.dyna_notch.overlay.components.accentColorForType
import com.diamantes_lab.dyna_notch.overlay.components.applyIosPadding
import com.diamantes_lab.dyna_notch.overlay.components.createDot
import com.diamantes_lab.dyna_notch.overlay.components.createProgress
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.iosBadge
import com.diamantes_lab.dyna_notch.overlay.components.iosText

/** Rides and deliveries: provider line + ETA chip, big status, vehicle/food ring, progress. */
internal object RideDeliveryModule : IslandActivityModule {
    override fun handles(type: String) =
        type == IslandEventContract.EVENT_RIDE || type == IslandEventContract.EVENT_DELIVERY

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? = 136f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderRideDelivery(parent, activity)

    override fun sample(type: String): IslandActivity {
        val ride = type == IslandEventContract.EVENT_RIDE
        val now = System.currentTimeMillis()
        return IslandActivity(
            id = "sample:$type",
            type = type,
            title = if (ride) "Driver in 3 min" else "Courier on the way",
            subtitle = if (ride) "White Toyota Corolla · AA 4821 KA" else "Arriving around 14:25 · 12 min",
            description = "",
            progress = if (ride) 0.62f else 0.8f,
            indeterminate = false,
            artworkUri = null,
            startedAt = now,
            updatedAt = now,
            priority = 60,
            ongoing = true
        )
    }
}

private val ETA_REGEX = Regex("(\\d{1,3})\\s*(min|mins|minutes)", RegexOption.IGNORE_CASE)

private fun deliveryStep(activity: IslandActivity): Int {
    if (activity.progress > 0f) return Math.ceil((activity.progress * 5f).toDouble()).toInt().coerceIn(1, 5)
    val text = (activity.title + " " + activity.subtitle + " " + activity.description).lowercase()
    return when {
        "delivered" in text || "has arrived" in text -> 5
        "arriving" in text || "nearby" in text || "almost there" in text -> 4
        "on the way" in text || "picked up" in text || "on its way" in text -> 3
        "preparing" in text || "being prepared" in text || "confirmed" in text -> 2
        else -> 1
    }
}

internal fun Context.renderRideDelivery(parent: LinearLayout, activity: IslandActivity) {
    applyIosPadding(parent)
    val isRide = activity.type == IslandEventContract.EVENT_RIDE
    val accent = IslandColors.GREEN

    // Row 1: provider + ETA chip
    val top = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    top.addView(createDot(accent, 8))
    top.addView(
        iosText(if (isRide) "Ride" else "Delivery", 14f, accent, IOSType.MEDIUM),
        LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(7) }
    )
    val eta = ETA_REGEX.find(activity.title + " " + activity.subtitle)?.let {
        "${it.groupValues[1]} min"
    }
    if (eta != null) {
        top.addView(
            iosText(eta, 12f, Color.WHITE, IOSType.MEDIUM).apply {
                setPadding(dp(10), dp(3), dp(10), dp(3))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(0x22FFFFFF)
                    setStroke(dp(1), 0x44FFFFFF)
                }
            }
        )
    }
    parent.addView(top)

    // Row 2: status text + ring with icon
    val mid = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    col.addView(iosText(activity.title.ifBlank { if (isRide) "Ride" else "Order" }, 20f, Color.WHITE, IOSType.MEDIUM, bold = true))
    val sub = activity.subtitle.ifBlank { activity.description }
    if (sub.isNotBlank()) {
        col.addView(
            iosText(sub, 13f, IslandColors.TEXT_SECONDARY),
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(3) }
        )
    }
    mid.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
    val ring = FrameLayout(this).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor((accent and 0x00FFFFFF) or 0x22000000)
            setStroke(dp(2), accent)
        }
    }
    ring.addView(
        ImageView(this).apply {
            setImageDrawable(EventIconDrawable(activity.type, accent))
            val pad = dp(14)
            setPadding(pad, pad, pad, pad)
        },
        FrameLayout.LayoutParams(-1, -1)
    )
    mid.addView(ring, LinearLayout.LayoutParams(dp(52), dp(52)).apply { leftMargin = dp(10) })
    parent.addView(mid, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

    // Row 3: progress
    if (isRide) {
        parent.addView(
            createProgress(activity.progress, activity.indeterminate, accent),
            LinearLayout.LayoutParams(-1, dp(5)).apply { topMargin = dp(10) }
        )
    } else {
        val step = deliveryStep(activity)
        val bars = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (i in 1..5) {
            bars.addView(
                View(this).apply {
                    background = GradientDrawable().apply {
                        cornerRadius = dp(3).toFloat()
                        setColor(if (i <= step) accent else 0xFF3A3A3C.toInt())
                    }
                },
                LinearLayout.LayoutParams(0, dp(4), 1f).apply { if (i > 1) leftMargin = dp(5) }
            )
        }
        parent.addView(bars, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
    }
}

/** Downloads and file transfers: app badge, name + size line, circular progress with stop mark. */
internal object DownloadModule : IslandActivityModule {
    override fun handles(type: String) =
        type == IslandEventContract.EVENT_DOWNLOAD || type == IslandEventContract.EVENT_FILE_TRANSFER

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? = 108f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderDownload(parent, activity)

    override fun sample(type: String): IslandActivity {
        val now = System.currentTimeMillis()
        val file = type == IslandEventContract.EVENT_FILE_TRANSFER
        return IslandActivity(
            id = "sample:$type",
            type = type,
            title = if (file) "Sending \"Holiday.mp4\"…" else "Downloading \"1GB.zip\"…",
            subtitle = "852.9 MB of 1.07 GB",
            description = "",
            progress = 0.78f,
            indeterminate = false,
            artworkUri = null,
            startedAt = now,
            updatedAt = now,
            priority = 55,
            ongoing = true
        )
    }
}

internal fun Context.renderDownload(parent: LinearLayout, activity: IslandActivity) {
    applyIosPadding(parent)
    val accent = accentColorForType(activity.type)
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    row.addView(
        iosBadge(ActivityModuleRegistry.getSymbol(activity.type), accent, 52, 22f),
        LinearLayout.LayoutParams(dp(52), dp(52))
    )
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    col.addView(
        iosText(activity.title.ifBlank { "Downloading…" }, 15f, Color.WHITE, IOSType.MEDIUM, bold = true)
    )
    val sub = activity.subtitle.ifBlank { activity.description }
    if (sub.isNotBlank()) {
        col.addView(
            iosText(sub, 13f, IslandColors.TEXT_SECONDARY),
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(3) }
        )
    }
    row.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14); rightMargin = dp(10) })
    row.addView(
        IslandRingView(this, accent, activity.progress, activity.indeterminate),
        LinearLayout.LayoutParams(dp(46), dp(46))
    )
    parent.addView(row)
}
