package com.diamantes_lab.dyna_notch.overlay.activities.notification

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationCardState
import com.diamantes_lab.dyna_notch.overlay.components.*

/** Reply / Like row (44dp) plus its 10dp gap; the overlay adds it to the card height. */
internal const val NOTIFICATION_ACTIONS_EXTRA_DP = 54f

internal object NotificationModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_NOTIFICATIONS

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        if (hasSecondary) 140f else 124f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) {
        val state = host.notificationState(activity, scale)
            ?: NotificationSamples.state(activity, scale)
        context.renderNotificationCard(parent, state, host.notchMode)
    }

    override fun sample(type: String): IslandActivity = NotificationSamples.activity()
}

internal object NotificationSamples {
    fun activity() = IslandActivity(
        id = "sample:notifications",
        type = IslandEventContract.EVENT_NOTIFICATIONS,
        title = "Sam",
        subtitle = "Messages",
        description = "Are we still on for dinner tonight? I booked a table for 7.",
        progress = 0f,
        indeterminate = true,
        artworkUri = null,
        startedAt = 0L,
        updatedAt = System.currentTimeMillis(),
        priority = 80,
        ongoing = false
    )

    /** Static card (no queue) used by previews. */
    fun state(activity: IslandActivity, scale: Float) = NotificationCardState(
        appIcon = null,
        title = activity.title,
        queueStatus = "${activity.subtitle.ifBlank { "Notification" }} • 2 left",
        body = activity.description.ifBlank { activity.subtitle },
        scale = scale,
        hasCurrent = true
    )
}

/** Notification card, iOS banner style. Shared by overlay and previews. */
internal fun Context.renderNotificationCard(
    parent: LinearLayout,
    state: NotificationCardState,
    notchMode: Boolean
) {
    parent.setPadding(dp(14), if (notchMode) dp(8) else dp(12), dp(14), dp(12))

    if (notchMode) {
        val anchor = View(this).apply {
            background = GradientDrawable().apply {
                setColor(0xFF14141A.toInt())
                cornerRadii = floatArrayOf(
                    0f, 0f, 0f, 0f,
                    dp(10f).toFloat(), dp(10f).toFloat(),
                    dp(10f).toFloat(), dp(10f).toFloat()
                )
            }
        }
        parent.addView(
            anchor,
            LinearLayout.LayoutParams(dp(92), dp(12)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(8)
            }
        )
    }

    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        // Flat layout: text sits directly on the island's black, like the iOS banner on Dynamic Island.
        setPadding(dp(6), dp(2), dp(6), dp(2))
        isClickable = true
        isLongClickable = true
        setOnClickListener { /* keep expanded while interacting inside card */ }
        setOnLongClickListener {
            state.onOpen?.invoke()
            true
        }
    }

    val header = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    val appBadge: View = if (state.appIcon != null) {
        ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(state.appIcon)
            setPadding(dp(3), dp(3), dp(3), dp(3))
            background = rounded(0xFF2C2C2E.toInt(), 14f)
        }
    } else {
        val letter = state.queueStatus.substringBefore("•").trim()
            .firstOrNull()?.uppercaseChar()?.toString() ?: "N"
        android.widget.FrameLayout(this).apply {
            background = rounded(0xFF2C2C2E.toInt(), 14f)
            addView(
                iosText(letter, 26f, Color.WHITE, IOSType.MEDIUM).apply { gravity = Gravity.CENTER },
                android.widget.FrameLayout.LayoutParams(-1, -1, Gravity.CENTER)
            )
        }
    }
    header.addView(appBadge, LinearLayout.LayoutParams(dp(54), dp(54)))

    val meta = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
    }
    meta.addView(iosText(state.queueStatus.replace("•", "·"), 13f, IslandColors.TEXT_SECONDARY))
    meta.addView(
        iosText(state.title, (20f * state.scale).coerceIn(15f, 22f), Color.WHITE, IOSType.MEDIUM, bold = true),
        LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) }
    )
    if (state.hasCurrent) {
        meta.addView(
            iosText(state.body, 15f, 0xFFD1D1D6.toInt()).apply { maxLines = 2 },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) }
        )
    }
    header.addView(
        meta,
        LinearLayout.LayoutParams(0, -2, 1f).apply {
            leftMargin = dp(14)
            rightMargin = dp(8)
        }
    )

    header.addView(state.dismissButton?.invoke() ?: staticDismissButton())
    card.addView(header)

    if (state.hasCurrent) {
        // body is rendered inside the text column above
        if (state.hasActions) {
            card.addView(
                notificationActionsRow(state),
                LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(10) }
            )
        }
    } else {
        val empty = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        empty.addView(
            iosText("No unread notifications", 13f, IslandColors.TEXT_SECONDARY),
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        empty.addView(
            iosText("Review again", 12.5f, IslandColors.CYAN, IOSType.MEDIUM).apply {
                isClickable = true
                isFocusable = true
                setOnClickListener { state.onReplay?.invoke() }
            }
        )
        card.addView(empty, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })
    }

    parent.addView(card, LinearLayout.LayoutParams(-1, -2))
}

private fun Context.staticDismissButton(): TextView =
    iosText("✕", 12f, Color.WHITE, IOSType.MEDIUM).apply {
        gravity = Gravity.CENTER
        background = rounded(0xFF2C2C2E.toInt(), 50f)
        layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
    }

private fun Context.notificationActionPill(label: String): TextView =
    iosText(label, 15f, Color.WHITE, IOSType.MEDIUM, bold = true).apply {
        gravity = Gravity.CENTER
        ellipsize = TextUtils.TruncateAt.END
        background = rounded(0xFF2C2C2E.toInt(), 22f)
        isClickable = true
        isFocusable = true
    }

/** "Reply" / "Like" pills, or the reply box (input + Send) once Reply was tapped. */
private fun Context.notificationActionsRow(state: NotificationCardState): View {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    val canReply = state.replyLabel.isNotEmpty()
    val canLike = state.likeLabel.isNotEmpty()

    if (canReply && state.replyOpen) {
        val send = iosText("Send", 16f, 0xFF0A84FF.toInt(), IOSType.MEDIUM, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), 0, dp(6), 0)
            isClickable = true
            alpha = if (state.replyDraft.isBlank()) 0.4f else 1f
        }

        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            hint = "Reply..."
            setHintTextColor(0xFF8E8E93.toInt())
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(0xFF2C2C2E.toInt(), 22f)
            setPadding(dp(16), 0, dp(16), 0)
            isFocusableInTouchMode = true
            setText(state.replyDraft)
            setSelection(text.length)
        }

        fun submit() {
            val message = input.text.toString().trim()
            if (message.isNotEmpty()) state.onReplySend?.invoke(message)
        }

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val value = s?.toString().orEmpty()
                send.alpha = if (value.isBlank()) 0.4f else 1f
                state.onReplyDraft?.invoke(value)
            }
        })
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                submit()
                true
            } else {
                false
            }
        }
        // Back closes the reply box (the keyboard itself consumes the first Back while it is up).
        input.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                state.onReplyCancel?.invoke()
                true
            } else {
                false
            }
        }
        send.setOnClickListener { submit() }

        row.addView(input, LinearLayout.LayoutParams(0, -1, 1f))
        row.addView(send, LinearLayout.LayoutParams(-2, -1))

        // The overlay window becomes focusable a moment after this view is built, so ask twice.
        val showKeyboard = Runnable {
            if (input.isAttachedToWindow) {
                input.requestFocus()
                (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                    ?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
            }
        }
        input.post(showKeyboard)
        input.postDelayed(showKeyboard, 260L)
    } else {
        if (canReply) {
            val reply = notificationActionPill(state.replyLabel).apply {
                setOnClickListener { state.onReplyOpen?.invoke() }
            }
            row.addView(reply, LinearLayout.LayoutParams(0, -1, 1f))
        }
        if (canLike) {
            val like = notificationActionPill(state.likeLabel)
            like.setOnClickListener {
                if (state.onLike?.invoke() == true) {
                    like.text = "Done ✓"
                    like.isClickable = false
                    like.alpha = 0.6f
                }
            }
            row.addView(
                like,
                LinearLayout.LayoutParams(0, -1, 1f).apply {
                    if (canReply) leftMargin = dp(8)
                }
            )
        }
    }
    return row
}
