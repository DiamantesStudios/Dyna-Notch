package com.diamantes_lab.dyna_notch.overlay.activities

import com.diamantes_lab.dyna_notch.ActivityModuleRegistry

/** Thin wrapper so module renderers read symbols from the one module registry. */
internal object ActivityModuleRegistryAccess {
    fun symbol(type: String): String = ActivityModuleRegistry.getSymbol(type)
}
