package com.diamantes_lab.dyna_notch

import android.content.SharedPreferences

data class ActivityModuleDefinition(
    val id: String,
    val symbol: String,
    val title: String,
    val category: String,
    val description: String,
    val requirement: String,
    val detectionSource: String,
    val defaultEnabled: Boolean = true,
    val defaultSize: Float = 1f
)

data class ActivityModuleSettings(
    val module: ActivityModuleDefinition,
    val enabled: Boolean,
    val size: Float
)

object ActivityModuleRegistry {

    private val modules = listOf(
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_MEDIA,
            symbol = "♫",
            title = "Media",
            category = "MEDIA SESSION",
            description = "Music and media playback sessions with artwork and progress.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Reads active media sessions when available.",
            detectionSource = "MediaSessionManager"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_CALLS,
            symbol = "☎",
            title = "Calls",
            category = "COMMUNICATION",
            description = "Call status and call duration when exposed by supported call notifications.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Detects supported call-category and CallStyle notifications. Not every call state is publicly accessible.",
            detectionSource = "Call notifications and supported Telecom APIs"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_NOTIFICATIONS,
            symbol = "◇",
            title = "Notifications",
            category = "SYSTEM ALERTS",
            description = "General notification activity and app alerts.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Reads notifications allowed by the Android notification listener.",
            detectionSource = "NotificationListenerService"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_TIMER,
            symbol = "◷",
            title = "Timer",
            category = "TIME AND CLOCK",
            description = "Timer status and remaining time when exposed by clock notifications.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Timer information depends on the clock app's notification content. Android has no universal API for reading every app's timer.",
            detectionSource = "Clock notifications and app integrations"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_STOPWATCH,
            symbol = "⏱",
            title = "Stopwatch",
            category = "TIME AND CLOCK",
            description = "Stopwatch status and elapsed time when exposed by a supported app.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Stopwatch information depends on what the clock app exposes. There is no universal third-party stopwatch API.",
            detectionSource = "Clock notifications and app integrations"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_NAVIGATION,
            symbol = "➤",
            title = "Navigation",
            category = "DIRECTIONS",
            description = "Turn instructions and distance when exposed by supported navigation apps.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Turn instructions and distance depend on the navigation app's notifications and their format.",
            detectionSource = "Navigation notifications"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_DOWNLOAD,
            symbol = "↓",
            title = "Downloads",
            category = "TRANSFERS",
            description = "Download progress and status reported through notifications.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Detects download progress when the app reports it through notifications.",
            detectionSource = "Download notifications"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_FILE_TRANSFER,
            symbol = "⇄",
            title = "File transfers",
            category = "TRANSFERS",
            description = "File transfer progress and status reported by supported apps.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Transfer progress depends on notifications from the file-sharing app.",
            detectionSource = "Transfer notifications and integrations"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_DELIVERY,
            symbol = "▣",
            title = "Delivery",
            category = "DELIVERY",
            description = "Live order status from delivery apps: Grab Food, foodpanda, Lalamove, Uber Eats, DoorDash, Deliveroo, Glovo, Wolt, Zomato, Swiggy, Talabat, Jollibee, McDonald's, KFC, Rappi, iFood and more.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Delivery status depends on the delivery app's notification content or a supported integration.",
            detectionSource = "Supported delivery-app notifications"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_RIDE,
            symbol = "⌖",
            title = "Ride tracking",
            category = "TRANSPORT",
            description = "Live trip status from ride apps: Grab, GreenGSM, inDrive, Angkas, Joyride, Move It, Maxim, Uber, Bolt, Lyft, Gojek, Careem, Cabify, Ola, DiDi, Yandex Go and more.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Trip information depends on the ride app's notifications or a supported integration.",
            detectionSource = "Supported ride-app notifications"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_SPORTS,
            symbol = "⚑",
            title = "Sports",
            category = "LIVE SPORTS",
            description = "Live scores and match updates exposed by supported sports apps.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Live scores depend on supported sports apps exposing score updates through notifications.",
            detectionSource = "Supported sports notifications and integrations"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_SCREEN_RECORDING,
            symbol = "●",
            title = "Screen recording",
            category = "SCREEN ACTIVITY",
            description = "Built-in recorder plus screen recording status from other apps when Android exposes it.",
            requirement = "DEVICE AND APP DEPENDENT • Android restricts access to other apps' MediaProjection sessions. A supported app integration or accessible status notification may be needed.",
            detectionSource = "Supported system signals"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_SCREEN_CAST,
            symbol = "▤",
            title = "Screen casting",
            category = "SCREEN ACTIVITY",
            description = "Screen casting status when exposed through an accessible system or app signal.",
            requirement = "DEVICE AND APP DEPENDENT • Android does not provide unrestricted access to every casting session. Detection depends on accessible system signals or app integration.",
            detectionSource = "Supported system signals"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_CHARGING,
            symbol = "⚡",
            title = "Charging",
            category = "POWER",
            description = "Device charging and power connection status.",
            requirement = "NO SPECIAL PERMISSION • Uses Android power connection and battery status broadcasts.",
            detectionSource = "Android power broadcasts"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_BATTERY,
            symbol = "▰",
            title = "Battery",
            category = "DEVICE STATUS",
            description = "Battery level and low-battery status.",
            requirement = "NO SPECIAL PERMISSION • Reads the device battery status.",
            detectionSource = "Android battery broadcasts"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_AUDIO,
            symbol = "🎧",
            title = "Audio device",
            category = "AUDIO ROUTE",
            description = "Connected wired, Bluetooth, and USB audio devices.",
            requirement = "DEVICE DEPENDENT • Detects connected audio devices. This does not identify every app playing audio.",
            detectionSource = "Android audio device callbacks"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_TRANSIT,
            symbol = "🚆",
            title = "Transit",
            category = "TRANSPORT",
            description = "Bus, train and metro arrivals from transit apps and Google Maps transit mode.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Arrival times depend on what the transit app puts in its notification.",
            detectionSource = "Transit-app and Maps notifications"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_FLIGHT,
            symbol = "✈",
            title = "Flights",
            category = "TRAVEL",
            description = "Boarding, gate, delay and arrival updates from flight and airline apps.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Works with any app whose notification mentions flight status. Gate and terminal are read from the text when present.",
            detectionSource = "Flight and airline notifications"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_BOOKING,
            symbol = "🏨",
            title = "Bookings",
            category = "TRAVEL",
            description = "Hotel, stay and reservation confirmations and reminders from booking apps.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Shown briefly after the notification arrives, then it returns to normal notifications.",
            detectionSource = "Booking-app notifications"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_SHAZAM,
            symbol = "🎵",
            title = "Shazam",
            category = "MUSIC RECOGNITION",
            description = "Shows when Shazam is listening and the song it found.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Reads Shazam and Auto Shazam notifications.",
            detectionSource = "Shazam notifications"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_PAYMENT,
            symbol = "💳",
            title = "Payments",
            category = "WALLET",
            description = "Payment confirmations from wallet apps such as Google Wallet, Samsung Pay, GCash and PayPal.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Android does not expose NFC taps to other apps, so this shows the wallet app notification for the payment.",
            detectionSource = "Wallet-app notifications"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_FLIPPER,
            symbol = "🐬",
            title = "Flipper Zero",
            category = "DEVICE COMPANION",
            description = "Connection, sync and firmware-update progress from the Flipper Zero app.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Reads the Flipper app notification. Low priority while it is only connected.",
            detectionSource = "Flipper app notifications"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_UNLOCK,
            symbol = "🔒",
            title = "Unlock",
            category = "SECURITY",
            description = "Padlock and a Face ID style animation when the screen wakes and when you unlock. The scan is visual only.",
            requirement = "NO SPECIAL ACCESS • Android doesn't tell apps when the face or fingerprint scan runs. Whether the island shows over the lock screen depends on the phone.",
            detectionSource = "Screen on and unlock broadcasts"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_HOTSPOT,
            symbol = "📡",
            title = "Hotspot",
            category = "NETWORK",
            description = "Shows when your phone is sharing its connection, and how many devices are connected when the phone reports it.",
            requirement = "REQUIRES NOTIFICATION ACCESS • Reads the phone's own hotspot notification. Android doesn't give apps the connected-device list, so the count only shows when that notification includes it. Works best-effort and differs per phone brand.",
            detectionSource = "System hotspot notification"
        ),
        ActivityModuleDefinition(
            id = IslandEventContract.EVENT_UPDATE,
            symbol = "⬆",
            title = "App updates",
            category = "DYNA-NOTCH",
            description = "Shows \"Update found\" and the new version when Dyna-Notch finds a newer release. Hold the island to open the app.",
            requirement = "NO SPECIAL ACCESS • Needs internet and \"Check for updates\" turned on in Settings. Only shows while the island is running.",
            detectionSource = "GitHub releases check"
        )
    )

    fun getAll(): List<ActivityModuleDefinition> = modules

    fun getModule(id: String): ActivityModuleDefinition? {
        return modules.firstOrNull { it.id == id }
    }

    fun getSymbol(id: String): String =
        getModule(id)?.symbol ?: "◇"

    fun getCategory(id: String): String =
        getModule(id)?.category ?: "ACTIVITY MODULE"

    fun getRequirement(id: String): String =
        getModule(id)?.requirement
            ?: "Detection availability depends on Android APIs, permissions, app notifications and device support."

    fun migrateLegacyPreferences(preferences: SharedPreferences) {
        val editor = preferences.edit()
        var changed = false

        modules.forEach { module ->
            val eKey = enabledKey(module.id)
            val sKey = sizeKey(module.id)
            val legacyEnabledKey = "event_${module.id}_enabled"
            val legacySizeKey = "event_${module.id}_size"

            if (!preferences.contains(eKey) && preferences.contains(legacyEnabledKey)) {
                editor.putBoolean(
                    eKey,
                    preferences.getBoolean(legacyEnabledKey, module.defaultEnabled)
                )
                changed = true
            }

            if (!preferences.contains(sKey) && preferences.contains(legacySizeKey)) {
                editor.putFloat(
                    sKey,
                    preferences.getFloat(legacySizeKey, module.defaultSize)
                        .coerceIn(0.75f, 1.5f)
                )
                changed = true
            }

            if (preferences.contains(legacyEnabledKey)) {
                editor.remove(legacyEnabledKey)
                changed = true
            }

            if (preferences.contains(legacySizeKey)) {
                editor.remove(legacySizeKey)
                changed = true
            }
        }

        if (changed) {
            editor.apply()
        }
    }

    fun isEnabled(
        preferences: SharedPreferences,
        moduleId: String
    ): Boolean {
        val module = getModule(moduleId) ?: return false
        val key = enabledKey(module.id)
        val legacyKey = "event_${module.id}_enabled"

        return when {
            preferences.contains(key) ->
                preferences.getBoolean(key, module.defaultEnabled)

            preferences.contains(legacyKey) ->
                preferences.getBoolean(legacyKey, module.defaultEnabled)

            else -> module.defaultEnabled
        }
    }

    fun getSize(
        preferences: SharedPreferences,
        moduleId: String
    ): Float {
        val module = getModule(moduleId) ?: return 1f
        val key = sizeKey(module.id)
        val legacyKey = "event_${module.id}_size"

        val raw = when {
            preferences.contains(key) ->
                preferences.getFloat(key, module.defaultSize)

            preferences.contains(legacyKey) ->
                preferences.getFloat(legacyKey, module.defaultSize)

            else -> module.defaultSize
        }

        return raw.coerceIn(0.75f, 1.5f)
    }

    fun loadSettings(
        preferences: SharedPreferences
    ): List<ActivityModuleSettings> {
        migrateLegacyPreferences(preferences)
        return modules.map { module ->
            ActivityModuleSettings(
                module = module,
                enabled = isEnabled(preferences, module.id),
                size = getSize(preferences, module.id)
            )
        }
    }

    fun setEnabled(
        preferences: SharedPreferences,
        moduleId: String,
        enabled: Boolean
    ) {
        if (getModule(moduleId) == null) return

        preferences.edit()
            .putBoolean(enabledKey(moduleId), enabled)
            .apply()
    }

    fun setSize(
        preferences: SharedPreferences,
        moduleId: String,
        size: Float
    ) {
        if (getModule(moduleId) == null) return

        preferences.edit()
            .putFloat(
                sizeKey(moduleId),
                size.coerceIn(0.75f, 1.5f)
            )
            .apply()
    }

    fun saveSettings(
        preferences: SharedPreferences,
        settings: List<ActivityModuleSettings>
    ) {
        val editor = preferences.edit()

        settings.forEach { setting ->
            val id = setting.module.id

            if (getModule(id) != null) {
                editor.putBoolean(enabledKey(id), setting.enabled)
                editor.putFloat(
                    sizeKey(id),
                    setting.size.coerceIn(0.75f, 1.5f)
                )
                editor.remove("event_${id}_enabled")
                editor.remove("event_${id}_size")
            }
        }

        editor.apply()
    }

    private fun enabledKey(moduleId: String): String {
        return IslandEventContract.PREF_ACTIVITY_PREFIX +
                moduleId +
                IslandEventContract.PREF_ACTIVITY_ENABLED_SUFFIX
    }

    private fun sizeKey(moduleId: String): String {
        return IslandEventContract.PREF_ACTIVITY_PREFIX +
                moduleId +
                IslandEventContract.PREF_ACTIVITY_SIZE_SUFFIX
    }
}