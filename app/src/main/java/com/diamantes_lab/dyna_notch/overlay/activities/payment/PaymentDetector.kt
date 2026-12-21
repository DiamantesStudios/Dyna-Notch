package com.diamantes_lab.dyna_notch.overlay.activities.payment

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import com.diamantes_lab.dyna_notch.IslandEventContract
import com.diamantes_lab.dyna_notch.overlay.activities.DetectedActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivityModule
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.activities.IslandParse
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationActivityDetector
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationSignal
import com.diamantes_lab.dyna_notch.overlay.components.*


/**
 * Wallet / payment app notifications (Google Wallet, Samsung Pay, GCash, Maya, PayPal...).
 * NOTE: Android gives other apps no direct view of NFC taps; this reflects the wallet's own
 * notification for the payment.
 */
internal object PaymentDetector : NotificationActivityDetector {
    private val knownPackages = listOf(
        "walletnfcrel", "samsung.android.spay", "samsungpay", "nbu.paisa", "paypal", "gcash",
        "paymaya", "revolut", "venmo", "squareup.cash", "alipay"
    )
    private val words = listOf(
        "paid", "payment", "tap to pay", "contactless", "transaction", "purchase",
        "you sent", "you paid", "approved", "declined", "nfc"
    )

    override fun detect(signal: NotificationSignal): DetectedActivity? {
        val c = signal.combined
        val known = knownPackages.any { signal.packageName.contains(it) }
        val match = (known && words.any { c.contains(it) }) ||
                c.contains("tap to pay") || c.contains("contactless")
        // A payment is a moment, not a state: show it briefly.
        if (!match || !signal.isFresh(2 * 60 * 1000L)) return null
        return signal.toActivity(IslandEventContract.EVENT_PAYMENT, 87, forceIndeterminate = true)
    }
}
