package com.diamantes_lab.dyna_notch

object IslandEventContract {

    // Legacy event broadcast. Kept for compatibility.
    const val ACTION_EVENT_STATE =
        "com.diamantes_lab.dyna_notch.EVENT_STATE"

    // Structured activity broadcasts.
    const val ACTION_ACTIVITY_UPDATE =
        "com.diamantes_lab.dyna_notch.ACTIVITY_UPDATE"

    const val ACTION_ACTIVITY_REMOVE =
        "com.diamantes_lab.dyna_notch.ACTIVITY_REMOVE"

    const val ACTION_REFRESH_ACTIVITIES =
        "com.diamantes_lab.dyna_notch.REFRESH_ACTIVITIES"

    // Legacy extras.
    const val EXTRA_EVENT_KEY = "event_key"
    const val EXTRA_EVENT_ACTIVE = "event_active"
    const val EXTRA_EVENT_DETAIL = "event_detail"

    // Structured activity extras.
    const val EXTRA_ACTIVITY_ID = "activity_id"
    const val EXTRA_ACTIVITY_TYPE = "activity_type"
    const val EXTRA_ACTIVITY_TITLE = "activity_title"
    const val EXTRA_ACTIVITY_SUBTITLE = "activity_subtitle"
    const val EXTRA_ACTIVITY_DESCRIPTION = "activity_description"
    const val EXTRA_ACTIVITY_PROGRESS = "activity_progress"
    const val EXTRA_ACTIVITY_INDETERMINATE = "activity_indeterminate"
    const val EXTRA_ACTIVITY_ARTWORK_URI = "activity_artwork_uri"
    const val EXTRA_ACTIVITY_STARTED_AT = "activity_started_at"
    const val EXTRA_ACTIVITY_UPDATED_AT = "activity_updated_at"
    const val EXTRA_ACTIVITY_PRIORITY = "activity_priority"
    const val EXTRA_ACTIVITY_ONGOING = "activity_ongoing"
    const val EXTRA_ACTIVITY_STATE = "activity_state"
    const val EXTRA_ACTIVITY_PACKAGE = "activity_package"
    const val EXTRA_ACTIVITY_DURATION_MS = "activity_duration_ms"

    // Existing preference keys. Do not rename.
    const val KEY_HIDE_IDLE = "hide_when_idle"
    const val KEY_IDLE_DURATION =
        "idle_display_duration_seconds"

    const val KEY_POSITION_X = "island_position_x"
    const val KEY_POSITION_Y = "island_position_y"

    /**
     * Pref: lock the island to its spot on the phone body (default off). When the phone is turned
     * sideways the island stays on that spot and becomes a vertical bar, like a camera island.
     */
    const val KEY_LOCK_POSITION = "lock_island_position"

    // Finger dragging is not used for island positioning.
    const val KEY_MOVE_ENABLED = "move_enabled"

    // iPhone X–13 Pro style Notch Mode preferences.
    const val KEY_NOTCH_MODE_ENABLED = "notch_mode_enabled"
    const val KEY_NOTCH_WIDTH_DP = "notch_width_dp"
    const val KEY_NOTCH_HEIGHT_DP = "notch_height_dp"

    // Existing event types.
    const val EVENT_MEDIA = "media"
    const val EVENT_CALLS = "calls"
    const val EVENT_NOTIFICATIONS = "notifications"
    const val EVENT_CHARGING = "charging"
    const val EVENT_BATTERY = "battery"
    const val EVENT_AUDIO = "audio"

    // Additional activity types.
    const val EVENT_TIMER = "timer"
    const val EVENT_STOPWATCH = "stopwatch"
    const val EVENT_NAVIGATION = "navigation"
    const val EVENT_DOWNLOAD = "download"
    const val EVENT_DELIVERY = "delivery"
    const val EVENT_RIDE = "ride"
    const val EVENT_SCREEN_RECORDING = "screen_recording"
    const val EVENT_SCREEN_CAST = "screen_cast"
    const val EVENT_SPORTS = "sports"
    const val EVENT_FILE_TRANSFER = "file_transfer"

    // Travel, payments and device companions.
    const val EVENT_TRANSIT = "transit"
    const val EVENT_FLIGHT = "flight"
    const val EVENT_BOOKING = "booking"
    const val EVENT_SHAZAM = "shazam"
    const val EVENT_PAYMENT = "payment"
    const val EVENT_FLIPPER = "flipper"
    const val EVENT_UNLOCK = "unlock"
    const val EVENT_HOTSPOT = "hotspot"
    const val EVENT_UPDATE = "app_update"

    /** Pref: show the connected-device count next to the hotspot icon in the compact island. */
    const val KEY_HOTSPOT_COUNT_COMPACT = "hotspot_count_compact"

    /** Pref: show the (visual-only) Face ID scan animation in the Unlock activity. */
    const val KEY_UNLOCK_SCAN = "unlock_scan_enabled"
    const val KEY_NOTIF_BLOCKED = "notif_blocked_apps"
    const val KEY_NOTIF_ANTISPAM = "notif_antispam"
    const val KEY_NOTIF_SUPPRESS = "notif_suppress_system"

    // Activity states.
    const val STATE_ACTIVE = "active"
    const val STATE_PAUSED = "paused"
    const val STATE_COMPLETED = "completed"
    const val STATE_ERROR = "error"

    // Shared preference naming.
    const val PREFS_NAME = "dyna_notch_preferences"

    const val PREF_ACTIVITY_PREFIX = "activity_"
    const val PREF_ACTIVITY_ENABLED_SUFFIX = "_enabled"
    const val PREF_ACTIVITY_SIZE_SUFFIX = "_size"
}