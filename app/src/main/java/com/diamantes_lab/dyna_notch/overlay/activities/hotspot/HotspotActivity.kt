package com.diamantes_lab.dyna_notch.overlay.activities.hotspot

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.ActivityModuleRegistryAccess
import com.diamantes_lab.dyna_notch.overlay.activities.DetectedActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.activities.IslandParse
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationActivityDetector
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationSignal
import com.diamantes_lab.dyna_notch.overlay.components.IOSType
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.components.applyIosPadding
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.iosBadge
import com.diamantes_lab.dyna_notch.overlay.components.iosChip
import com.diamantes_lab.dyna_notch.overlay.components.iosText

/**
 * Hotspot detection reads the phone's own ongoing hotspot/tethering notification (public
 * NotificationListener API only). Android does not give normal apps the list of connected
 * devices, so the count is shown only when that notification contains a number. The wording and
 * package differ per phone brand, so this is best-effort.
 *
 * The count travels in [DetectedActivity.description] ("" = unknown).
 */
internal object HotspotDetector : NotificationActivityDetector {
    private val keywords = arrayOf("hotspot", "hot spot", "tethering")

    // The notification comes from the system or the phone maker, not from a random app.
    private val packageHints = arrayOf(
        "android", "settings", "systemui", "tether", "networkstack", "wifi", "hotspot",
        "nubia", "zte", "miui", "xiaomi", "oppo", "coloros", "oplus", "heytap", "vivo",
        "samsung", "motorola", "oneplus", "realme", "huawei", "honor", "transsion"
    )

    private val countBefore = Regex(
        """(\d{1,2})\s*(?:devices?|clients?|connected|connections?|users?|perangkat)"""
    )
    private val countAfter = Regex(
        """(?:connected|connections?|devices?|clients?|users?|terhubung|perangkat)\s*[:(]?\s*(\d{1,2})\b"""
    )

    override fun detect(signal: NotificationSignal): DetectedActivity? {
        if (!signal.ongoing) return null
        if (!IslandParse.has(signal.combined, *keywords)) return null
        if (packageHints.none { signal.packageName.contains(it) }) return null

        val count = parseCount(signal.combined)
        val subtitle = when {
            count < 0 -> "Sharing your connection"
            count == 0 -> "No devices connected"
            count == 1 -> "1 device connected"
            else -> "$count devices connected"
        }
        return DetectedActivity(
            type = IslandEventContract.EVENT_HOTSPOT,
            title = "Hotspot",
            subtitle = subtitle,
            description = if (count >= 0) count.toString() else "",
            progress = 0f,
            indeterminate = true,
            startedAt = 0L,
            priority = 45
        )
    }

    /** -1 when the notification doesn't say how many devices are connected. */
    fun parseCount(text: String): Int {
        val lower = text.lowercase()
        if (lower.contains("no devices") || lower.contains("no device connected")) return 0
        val value = countBefore.find(lower)?.groupValues?.get(1)
            ?: countAfter.find(lower)?.groupValues?.get(1)
        return value?.toIntOrNull() ?: -1
    }
}

internal object HotspotInfo {
    /** Connected devices, or -1 when unknown. */
    fun count(activity: IslandActivity): Int =
        activity.description.trim().toIntOrNull() ?: -1
}

internal object HotspotModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_HOTSPOT

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? = 92f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderHotspotActivity(parent, activity, scale)

    override fun sample(type: String): IslandActivity {
        val now = System.currentTimeMillis()
        return IslandActivity(
            id = "sample:$type",
            type = type,
            title = "Hotspot",
            subtitle = "2 devices connected",
            description = "2",
            progress = 0f,
            indeterminate = true,
            artworkUri = null,
            startedAt = 0L,
            updatedAt = now,
            priority = 45,
            ongoing = true
        )
    }
}

/**
 * Teal broadcast badge, title + status line, and the device count as a big numeral on the right
 * (or an "ON" chip when the phone doesn't report a count).
 */
internal fun Context.renderHotspotActivity(parent: LinearLayout, activity: IslandActivity, scale: Float) {
    applyIosPadding(parent)
    val accent = IslandColors.TEAL
    val count = HotspotInfo.count(activity)

    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    row.addView(
        iosBadge(
            ActivityModuleRegistryAccess.symbol(IslandEventContract.EVENT_HOTSPOT),
            accent,
            52,
            22f
        )
    )

    val column = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    column.addView(
        iosText(
            activity.title.ifBlank { "Hotspot" },
            (17f * scale).coerceIn(14f, 20f),
            Color.WHITE,
            IOSType.MEDIUM,
            bold = true
        )
    )
    val status = activity.subtitle.ifBlank { "Sharing your connection" }
    column.addView(
        iosText(status, 12.5f, IslandColors.TEXT_SECONDARY),
        LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(3) }
    )
    row.addView(
        column,
        LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(14); rightMargin = dp(8) }
    )

    if (count >= 0) {
        val counter = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        counter.addView(
            iosText(count.toString(), 26f, Color.WHITE, IOSType.MEDIUM, bold = true, tabular = true)
        )
        counter.addView(
            iosText(if (count == 1) "device" else "devices", 10.5f, accent, IOSType.MEDIUM),
            LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(1) }
        )
        row.addView(counter)
    } else {
        row.addView(iosChip("ON", accent))
    }

    parent.addView(row)
}
