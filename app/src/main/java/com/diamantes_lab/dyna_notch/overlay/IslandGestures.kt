package com.diamantes_lab.dyna_notch.overlay

/** Preference keys and values for the island gestures (Customize > Gestures). */
internal object IslandGestures {
    const val KEY_EXPAND = "gesture_expand"        // TAP or LONG
    const val KEY_HOLD = "gesture_hold"            // STACK, OPEN_APP or NONE
    const val KEY_STACK_ON_TAP = "gesture_stack_on_tap" // HyperOS: tap stacks all when 2+ activities

    const val TAP = "tap"
    const val LONG = "long"
    const val STACK = "stack"
    const val OPEN_APP = "open_app"
    const val NONE = "none"
}
