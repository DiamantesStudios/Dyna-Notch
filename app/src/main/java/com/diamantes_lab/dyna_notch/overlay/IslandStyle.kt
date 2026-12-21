package com.diamantes_lab.dyna_notch.overlay

import android.content.Context
import android.content.SharedPreferences
import com.diamantes_lab.dyna_notch.IslandEventContract

/** Selectable island look. iOS is the original look and stays the default. */
internal object IslandStyle {
    const val KEY = "island_style"
    const val IOS = "ios"
    const val HYPEROS = "hyperos"

    fun current(p: SharedPreferences): String = p.getString(KEY, IOS) ?: IOS
    fun isHyper(p: SharedPreferences): Boolean = current(p) == HYPEROS
    fun isHyper(context: Context): Boolean =
        isHyper(context.getSharedPreferences(IslandEventContract.PREFS_NAME, Context.MODE_PRIVATE))
}
