package com.diamantes_lab.dyna_notch.overlay.components

import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared damped-spring integrator used for all Island window animations
 * (width, height, corner radius, press scale). Extracted unchanged from
 * IslandOverlayService; tune shared motion here.
 */
internal class IslandSpring(
    initialValue: Float,
    var stiffness: Float = 420f,
    var dampingRatio: Float = 0.88f
) {
    var value: Float = initialValue
    var target: Float = initialValue
    var velocity: Float = 0f

    fun snapTo(newValue: Float) {
        value = newValue
        target = newValue
        velocity = 0f
    }

    fun isSettled(valueEps: Float = 0.16f, velEps: Float = 1.1f): Boolean {
        return abs(target - value) < valueEps && abs(velocity) < velEps
    }

    fun step(dtSeconds: Float) {
        if (dtSeconds <= 0f) return
        val dt = dtSeconds.coerceAtMost(0.05f)
        val omega = sqrt(stiffness.coerceAtLeast(1f))
        val zeta = dampingRatio.coerceIn(0.15f, 2.5f)
        val displacement = value - target

        if (zeta < 1f) {
            val omegaD = omega * sqrt(1f - zeta * zeta)
            val expTerm = exp(-zeta * omega * dt)
            val c1 = displacement
            val c2 = (velocity + zeta * omega * displacement) / omegaD
            val c = cos(omegaD * dt)
            val s = sin(omegaD * dt)

            value = target + expTerm * (c1 * c + c2 * s)
            velocity = expTerm * (
                    -zeta * omega * (c1 * c + c2 * s) +
                            omegaD * (-c1 * s + c2 * c)
                    )
        } else {
            val expTerm = exp(-omega * dt)
            val c1 = displacement
            val c2 = velocity + omega * displacement
            value = target + expTerm * (c1 + c2 * dt)
            velocity = expTerm * (velocity - omega * c2 * dt)
        }
    }
}


/**
 * Content motion for the island, matching the window spring: content never hard-swaps.
 * Leaving content fades out quickly; arriving content fades and scales in slightly later, and
 * the children of the expanded layout rise in one after another (iOS Live Activity feel).
 */
internal object IslandMotion {

    fun cancel(view: View) {
        view.animate().cancel()
    }

    /** Fade + scale in. */
    fun enter(
        view: View,
        delayMs: Long = 70L,
        durationMs: Long = 240L,
        fromScale: Float = 0.92f
    ) {
        view.animate().cancel()
        view.alpha = 0f
        view.scaleX = fromScale
        view.scaleY = fromScale
        view.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setStartDelay(delayMs)
            .setDuration(durationMs)
            .setInterpolator(DecelerateInterpolator(1.6f))
            .start()
    }

    /** Fade + shrink out, then [onEnd] (not called if the animation is cancelled). */
    fun leave(view: View, durationMs: Long = 100L, onEnd: () -> Unit) {
        view.animate().cancel()
        view.animate()
            .alpha(0f)
            .scaleX(0.94f)
            .scaleY(0.94f)
            .setStartDelay(0L)
            .setDuration(durationMs)
            .setInterpolator(AccelerateInterpolator(1.3f))
            .withEndAction {
                view.alpha = 1f
                view.scaleX = 1f
                view.scaleY = 1f
                onEnd()
            }
            .start()
    }

    /** Expanded content: container fades in, each direct child rises in with a stagger. */
    fun enterExpanded(container: View, content: ViewGroup, density: Float) {
        container.animate().cancel()
        container.scaleX = 1f
        container.scaleY = 1f
        container.alpha = 0f
        container.animate()
            .alpha(1f)
            .setStartDelay(50L)
            .setDuration(180L)
            .setInterpolator(DecelerateInterpolator(1.4f))
            .start()

        for (i in 0 until content.childCount) {
            val child = content.getChildAt(i)
            child.animate().cancel()
            child.alpha = 0f
            child.translationY = 10f * density
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(70L + i * 40L)
                .setDuration(260L)
                .setInterpolator(DecelerateInterpolator(1.8f))
                .start()
        }
    }
}
