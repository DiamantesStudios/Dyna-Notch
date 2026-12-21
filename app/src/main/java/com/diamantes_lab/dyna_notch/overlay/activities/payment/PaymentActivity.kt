package com.diamantes_lab.dyna_notch.overlay.activities.payment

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
import com.diamantes_lab.dyna_notch.overlay.components.*

internal object PaymentModule : IslandActivityModule {
    override fun handles(type: String) = type == IslandEventContract.EVENT_PAYMENT

    override fun expandedHeightDp(type: String, hasSecondary: Boolean): Float? =
        112f + if (hasSecondary) 32f else 0f

    override fun renderExpanded(
        context: Context,
        parent: LinearLayout,
        activity: IslandActivity,
        scale: Float,
        host: IslandHost
    ) = context.renderPaymentActivity(parent, activity, scale)

    override fun sample(type: String): IslandActivity = PaymentSamples.activity()
}

internal object PaymentSamples {
    fun activity() = IslandActivity(
        id = "sample:payment",
        type = IslandEventContract.EVENT_PAYMENT,
        title = "Starbucks",
        subtitle = "Google Wallet • Visa \u2022\u2022\u2022\u2022 4417",
        description = "Paid \$4.50",
        progress = 0f,
        indeterminate = true,
        artworkUri = null,
        startedAt = 0L,
        updatedAt = System.currentTimeMillis(),
        priority = 87,
        ongoing = true
    )
}

/** Payment card: merchant on the left, amount on the right, status chip below. */
internal fun Context.renderPaymentActivity(parent: LinearLayout, activity: IslandActivity, scale: Float) {
    applyIosPadding(parent)
    val all = listOf(activity.title, activity.subtitle, activity.description).joinToString(" • ")
    val amount = IslandParse.amount(activity.title, activity.subtitle, activity.description)
    val trailing = amount?.let { iosText(it, 20f, Color.WHITE, IOSType.MEDIUM, tabular = true) }

    parent.addView(
        iosHeaderRow(
            ActivityModuleRegistryAccess.symbol(IslandEventContract.EVENT_PAYMENT),
            IslandColors.GREEN,
            activity.title,
            activity.subtitle.ifBlank { activity.description },
            scale,
            trailing
        )
    )
    val chip = when {
        IslandParse.has(all, "declin", "failed") -> iosChip("Declined", IslandColors.RED)
        IslandParse.has(all, "paid", "approved", "sent", "success") -> iosChip("\u2713 Paid", IslandColors.GREEN)
        else -> iosChip("Payment", IslandColors.GREEN)
    }
    parent.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(12) })
}
