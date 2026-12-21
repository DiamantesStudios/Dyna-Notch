package com.diamantes_lab.dyna_notch.overlay.activities.update

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.diamantes_lab.dyna_notch.UpdateManager
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.MainActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.components.IOSType
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.components.applyIosPadding
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.iosBadge
import com.diamantes_lab.dyna_notch.overlay.components.iosPill
import com.diamantes_lab.dyna_notch.overlay.components.iosText
import com.diamantes_lab.dyna_notch.overlay.components.rounded

/**
 * "Update found" card: title, version, and an Open button. Holding the collapsed island also
 * opens Dyna-Notch (handled in IslandOverlayService.holdRunnable).
 */
internal object UpdateModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_UPDATE

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        when (UpdateManager.cardStyle) {
            UpdateManager.STYLE_COMPACT -> 100f
            UpdateManager.STYLE_POSTER -> 212f
            else -> 168f
        }

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderUpdateExpanded(parent, activity, host)

    override fun sample(type: String): IslandActivity {
        val now = System.currentTimeMillis()
        return IslandActivity(
            id = "sample:$type",
            type = type,
            title = "Update found",
            subtitle = "v1.4",
            description = "",
            progress = 0f,
            indeterminate = false,
            artworkUri = null,
            startedAt = now,
            updatedAt = now,
            priority = 50,
            ongoing = true
        )
    }
}

private fun Context.openDynaNotch() {
    try {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

private val UPDATE_ACCENT get() = IslandColors.BLUE

private fun Context.renderUpdateExpanded(parent: LinearLayout, activity: IslandActivity, host: IslandHost) {
    applyIosPadding(parent)
    val version = activity.subtitle.removePrefix("v").ifBlank { "?" }
    when (UpdateManager.cardStyle) {
        UpdateManager.STYLE_COMPACT -> renderUpdateCompact(parent, version, host)
        UpdateManager.STYLE_POSTER -> {
            parent.setPadding(dp(10), dp(10), dp(10), dp(10))
            renderUpdatePoster(parent, version, host)
        }
        else -> renderUpdateClassic(parent, version, host)
    }
}

/** Thin progress line; the fill is driven by [attachUpdateTicker]. */
private fun Context.updateTrack(heightDp: Int): Pair<FrameLayout, View> {
    val track = FrameLayout(this).apply {
        background = rounded(0xFF2B2B30.toInt(), 10f)
        clipToOutline = true
    }
    val fill = View(this).apply { background = rounded(UPDATE_ACCENT, 10f) }
    track.addView(fill, FrameLayout.LayoutParams(0, -1, Gravity.START))
    track.tag = heightDp
    return track to fill
}

private fun Context.updateDownloadButton(host: IslandHost, label: String = "Download"): LinearLayout {
    val download = iosPill(label, UPDATE_ACCENT)
    val appContext = this.applicationContext
    download.setOnClickListener {
        if (UpdateManager.installing) return@setOnClickListener
        host.onInteraction(true)
        CoroutineScope(Dispatchers.Main).launch {
            UpdateManager.downloadAndInstall(appContext)
        }
    }
    return download
}

/** Keeps the bar and the button text in step with UpdateManager while the card is on screen. */
private fun attachUpdateTicker(track: FrameLayout, fill: View, button: LinearLayout) {
    val label = button.getChildAt(0) as? TextView
    val tick = object : Runnable {
        override fun run() {
            val p = UpdateManager.progress.coerceIn(0f, 1f)
            val lp = fill.layoutParams
            lp.width = (track.width * p).toInt()
            fill.layoutParams = lp
            label?.text = when {
                UpdateManager.installing && p < 1f -> "${(p * 100).toInt()}%"
                UpdateManager.installing -> "Installing…"
                UpdateManager.installMessage == "Installed." -> "Installed"
                else -> "Download"
            }
            track.postDelayed(this, 250L)
        }
    }
    track.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
            v.removeCallbacks(tick)
            v.post(tick)
        }

        override fun onViewDetachedFromWindow(v: View) {
            v.removeCallbacks(tick)
        }
    })
}

private fun Context.headerRow(version: String, badgeDp: Int): LinearLayout {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    row.addView(iosBadge("⬆", UPDATE_ACCENT, badgeDp, 17f))
    val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    texts.addView(iosText("Update found", 17f, Color.WHITE, IOSType.MEDIUM, bold = true))
    texts.addView(
        iosText("Version $version", 13.5f, IslandColors.TEXT_SECONDARY),
        LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(2) }
    )
    row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(12) })
    return row
}

/** Classic: header, progress line, then Go to app + Download. */
private fun Context.renderUpdateClassic(parent: LinearLayout, version: String, host: IslandHost) {
    parent.addView(headerRow(version, 40))

    val (track, fill) = updateTrack(5)
    parent.addView(track, LinearLayout.LayoutParams(-1, dp(5)).apply { topMargin = dp(14) })

    val goApp = iosPill("Go to app", 0x33FFFFFF).apply { setOnClickListener { openDynaNotch() } }
    val download = updateDownloadButton(host)
    val buttons = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
    }
    buttons.addView(goApp, LinearLayout.LayoutParams(0, -2, 1f))
    buttons.addView(download, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(10) })
    parent.addView(buttons, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
    attachUpdateTicker(track, fill, download)
}

/** Compact: one row (tap the text to open the app) with Download, progress line under it. */
private fun Context.renderUpdateCompact(parent: LinearLayout, version: String, host: IslandHost) {
    val row = headerRow(version, 36)
    row.getChildAt(1).setOnClickListener { openDynaNotch() }
    val download = updateDownloadButton(host)
    row.addView(download, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(10) })
    parent.addView(row)

    val (track, fill) = updateTrack(4)
    parent.addView(track, LinearLayout.LayoutParams(-1, dp(4)).apply { topMargin = dp(12) })
    attachUpdateTicker(track, fill, download)
}

/** Poster: tinted panel with a big version number, progress line and two buttons. */
private fun Context.renderUpdatePoster(parent: LinearLayout, version: String, host: IslandHost) {
    val panel = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(12), dp(16), dp(12))
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0x553B82F6, 0x143B82F6)
        ).apply {
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), 0x333B82F6)
        }
    }

    val caption = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    caption.addView(iosBadge("⬆", UPDATE_ACCENT, 22, 11f))
    caption.addView(
        iosText("UPDATE FOUND", 11.5f, UPDATE_ACCENT, IOSType.MEDIUM, bold = true),
        LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) }
    )
    panel.addView(caption)

    panel.addView(
        iosText("v$version", 34f, Color.WHITE, IOSType.MEDIUM, bold = true),
        LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) }
    )
    panel.addView(
        iosText("A new version of Dyna-Notch is ready.", 12.5f, IslandColors.TEXT_SECONDARY),
        LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(1) }
    )

    val (track, fill) = updateTrack(4)
    panel.addView(track, LinearLayout.LayoutParams(-1, dp(4)).apply { topMargin = dp(10) })

    val goApp = iosPill("Go to app", 0x33FFFFFF).apply { setOnClickListener { openDynaNotch() } }
    val download = updateDownloadButton(host)
    val buttons = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
    }
    buttons.addView(goApp, LinearLayout.LayoutParams(0, -2, 1f))
    buttons.addView(download, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(10) })
    panel.addView(buttons, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
    attachUpdateTicker(track, fill, download)

    parent.addView(panel, LinearLayout.LayoutParams(-1, -1))
}
