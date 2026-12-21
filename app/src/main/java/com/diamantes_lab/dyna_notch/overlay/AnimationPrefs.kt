package com.diamantes_lab.dyna_notch.overlay

import android.content.SharedPreferences

/** User-tunable island motion + effects. Literal pref keys so the UI and the overlay service share them. */
internal object AnimationPrefs {
    const val KEY_STYLE = "anim_style"          // 0 Smooth, 1 Bouncy, 2 Snappy
    const val KEY_SPEED = "anim_speed"          // 0.6 .. 1.6, 1 = default
    const val KEY_ELASTIC = "anim_elastic"      // 0 None, 1 Light, 2 Strong
    const val KEY_EQUALIZER = "anim_equalizer"
    const val KEY_SHAKE = "anim_shake"
    const val KEY_BLUR = "anim_blur"
    const val KEY_REDUCE = "anim_reduce"

    fun style(p: SharedPreferences) = p.getInt(KEY_STYLE, 0).coerceIn(0, 2)
    fun speed(p: SharedPreferences) = p.getFloat(KEY_SPEED, 1f).coerceIn(0.6f, 1.6f)
    fun elastic(p: SharedPreferences) = p.getInt(KEY_ELASTIC, 1).coerceIn(0, 2)
    fun reduce(p: SharedPreferences) = p.getBoolean(KEY_REDUCE, false)
    fun equalizer(p: SharedPreferences) = !reduce(p) && p.getBoolean(KEY_EQUALIZER, true)
    fun shake(p: SharedPreferences) = !reduce(p) && p.getBoolean(KEY_SHAKE, true)
    fun blur(p: SharedPreferences) =
        !reduce(p) && android.os.Build.VERSION.SDK_INT >= 31 && p.getBoolean(KEY_BLUR, false)

    fun stiffness(p: SharedPreferences, base: Float): Float {
        val styleMul = when (style(p)) { 2 -> 1.3f; 1 -> 1.1f; else -> 1f }
        return base * speed(p) * styleMul
    }

    fun damping(p: SharedPreferences, base: Float): Float {
        var d = when (elastic(p)) { 0 -> 1.0f; 2 -> base - 0.20f; else -> base }
        if (style(p) == 1) d -= 0.06f
        return d.coerceIn(0.5f, 1.1f)
    }
}
