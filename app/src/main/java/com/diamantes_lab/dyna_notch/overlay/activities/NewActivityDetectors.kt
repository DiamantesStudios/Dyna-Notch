package com.diamantes_lab.dyna_notch.overlay.activities

import com.diamantes_lab.dyna_notch.overlay.activities.booking.BookingDetector
import com.diamantes_lab.dyna_notch.overlay.activities.flight.FlightDetector
import com.diamantes_lab.dyna_notch.overlay.activities.flipper.FlipperDetector
import com.diamantes_lab.dyna_notch.overlay.activities.hotspot.HotspotDetector
import com.diamantes_lab.dyna_notch.overlay.activities.payment.PaymentDetector
import com.diamantes_lab.dyna_notch.overlay.activities.shazam.ShazamDetector
import com.diamantes_lab.dyna_notch.overlay.activities.transit.TransitDetector

/**
 * Detectors for the newer modules, checked before navigation so that e.g. Google Maps in transit
 * mode is not mistaken for turn-by-turn. Order: most specific package first.
 */
internal object NewActivityDetectors : NotificationActivityDetector {
    private val detectors: List<NotificationActivityDetector> = listOf(
        ShazamDetector,
        FlipperDetector,
        PaymentDetector,
        FlightDetector,
        TransitDetector,
        BookingDetector,
        HotspotDetector
    )

    override fun detect(signal: NotificationSignal): DetectedActivity? {
        for (detector in detectors) {
            detector.detect(signal)?.let { return it }
        }
        return null
    }
}
