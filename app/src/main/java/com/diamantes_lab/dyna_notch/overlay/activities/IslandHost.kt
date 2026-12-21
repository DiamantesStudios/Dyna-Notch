package com.diamantes_lab.dyna_notch.overlay.activities

import android.graphics.drawable.Drawable
import android.view.View

/** Everything a notification card needs, so overlay and preview draw the same card. */
internal class NotificationCardState(
    val appIcon: Drawable?,
    val title: String,
    val queueStatus: String,
    val body: String,
    val scale: Float,
    val hasCurrent: Boolean,
    /** Overlay supplies its real ✕ (tap = next, hold = clear); previews get a static one. */
    val dismissButton: (() -> View)? = null,
    val onOpen: (() -> Unit)? = null,
    val onReplay: (() -> Unit)? = null,
    /** Reply button text ("" = this notification can't be replied to). */
    val replyLabel: String = "",
    /** Quick action button text, e.g. "Like" ("" = none). */
    val likeLabel: String = "",
    /** Sends the quick action; true when it went out. */
    val onLike: (() -> Boolean)? = null,
    /** True while the reply box (input + Send) replaces the buttons. */
    val replyOpen: Boolean = false,
    val replyDraft: String = "",
    val onReplyOpen: (() -> Unit)? = null,
    val onReplyCancel: (() -> Unit)? = null,
    val onReplyDraft: ((String) -> Unit)? = null,
    val onReplySend: ((String) -> Unit)? = null
) {
    /** True when the card shows a Reply / quick-action row under the message. */
    val hasActions: Boolean
        get() = hasCurrent && (replyLabel.isNotEmpty() || likeLabel.isNotEmpty())
}

/**
 * Behaviour the floating overlay provides (transport controls, notification queue).
 * Previews use [NoHost], so the same renderers work with sample data and no side effects.
 */
internal interface IslandHost {
    val notchMode: Boolean get() = false
    fun onMediaTransport(action: String, activity: IslandActivity) {}
    /** Drag the progress bar: fraction 0..1 of the track length. */
    fun onMediaSeek(fraction: Float, activity: IslandActivity) {}
    /** A finger is on / off a control inside the card: the island must not auto-shrink under it. */
    fun onInteraction(active: Boolean) {}
    fun notificationState(activity: IslandActivity, scale: Float): NotificationCardState? = null
}

internal object NoHost : IslandHost
