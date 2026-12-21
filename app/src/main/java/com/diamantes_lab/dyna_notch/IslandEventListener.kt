package com.diamantes_lab.dyna_notch

import com.diamantes_lab.dyna_notch.overlay.activities.RideDeliveryApps
import com.diamantes_lab.dyna_notch.overlay.activities.NewActivityDetectors
import com.diamantes_lab.dyna_notch.overlay.activities.map.NavigationNotifications
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.diamantes_lab.dyna_notch.overlay.activities.DetectedActivity
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationSignal
import com.diamantes_lab.dyna_notch.overlay.activities.timer.TimerDetector
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

class IslandEventListener : NotificationListenerService() {

    companion object {
        private const val TAG = "DynaNotchEventListener"
        private const val MEDIA_REFRESH_INTERVAL = 1000L
        private const val PAUSED_MEDIA_GRACE = 120_000L
        private const val ARTWORK_DIR_NAME = "media_artwork_cache"

        private const val PREFS_NAME = IslandEventContract.PREFS_NAME
    }

    private val handler = Handler(Looper.getMainLooper())

    private var mediaSessionManager: MediaSessionManager? = null
    private var mediaSessionListener: MediaSessionManager.OnActiveSessionsChangedListener? = null

    private var refreshReceiverRegistered = false

    private val trackedControllers = mutableMapOf<String, MediaController>()
    private val mediaCallbacks = mutableMapOf<String, MediaController.Callback>()
    private val activeMediaActivityIds = mutableSetOf<String>()
    private val activeCallActivityIds = mutableSetOf<String>()
    private val activeNotificationActivityIds = mutableMapOf<String, String>()
    private val activeGenericNotificationIds = mutableMapOf<String, String>()
    private val genericNotificationFingerprints = mutableMapOf<String, String>()
    private var lastNotificationEventDetail: String? = null
    private val cachedArtworkUris = mutableMapOf<String, String>()

    private val mediaLastActiveElapsed = mutableMapOf<String, Long>()

    private var mediaTickerScheduled = false

    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == IslandEventContract.ACTION_REFRESH_ACTIVITIES) {
                refreshEvents()
            }
        }
    }

    private val mediaTicker = object : Runnable {
        override fun run() {
            mediaTickerScheduled = false
            refreshMediaState()

            if (hasPlayingMedia()) {
                scheduleMediaTicker()
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()

        Log.i(TAG, "Notification listener connected")

        mediaSessionManager =
            getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager

        registerRefreshReceiver()
        registerMediaSessionListener()
        refreshEvents()
    }

    override fun onListenerDisconnected() {
        Log.w(TAG, "Notification listener disconnected")

        unregisterMediaSessionListener()
        unregisterRefreshReceiver()
        clearTrackedMedia()
        clearStructuredActivities()
        lastNotificationEventDetail = null

        sendEvent(
            IslandEventContract.EVENT_MEDIA,
            false,
            "Media listener disconnected"
        )

        sendEvent(
            IslandEventContract.EVENT_CALLS,
            false,
            "No active calls"
        )

        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshEvents()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshEvents()
    }

    override fun onNotificationRankingUpdate(ranking: RankingMap?) {
        refreshEvents()
    }

    override fun onDestroy() {
        unregisterMediaSessionListener()
        unregisterRefreshReceiver()
        clearTrackedMedia()
        clearArtworkCache()
        activeGenericNotificationIds.clear()
        genericNotificationFingerprints.clear()
        handler.removeCallbacks(mediaTicker)
        super.onDestroy()
    }

    // ---------------------------------------------------------
    // RECEIVER
    // ---------------------------------------------------------

    private fun registerRefreshReceiver() {
        if (refreshReceiverRegistered) return

        val filter = IntentFilter(
            IslandEventContract.ACTION_REFRESH_ACTIVITIES
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(
                    refreshReceiver,
                    filter,
                    Context.RECEIVER_NOT_EXPORTED
                )
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(refreshReceiver, filter)
            }

            refreshReceiverRegistered = true
        } catch (exception: Exception) {
            Log.e(TAG, "Unable to register refresh receiver", exception)
        }
    }

    private fun unregisterRefreshReceiver() {
        if (!refreshReceiverRegistered) return

        try {
            unregisterReceiver(refreshReceiver)
        } catch (exception: IllegalArgumentException) {
            Log.w(TAG, "Refresh receiver was already unregistered")
        }

        refreshReceiverRegistered = false
    }

    // ---------------------------------------------------------
    // MODULE SETTINGS
    // ---------------------------------------------------------

    private fun isModuleEnabled(moduleId: String): Boolean {
        val preferences = getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )
        return ActivityModuleRegistry.isEnabled(preferences, moduleId)
    }

    // ---------------------------------------------------------
    // NOTIFICATION REFRESH
    // ---------------------------------------------------------

    private fun refreshEvents() {
        val notifications = try {
            activeNotifications ?: emptyArray()
        } catch (exception: Exception) {
            Log.e(TAG, "Unable to read active notifications", exception)
            emptyArray()
        }

        val seenCalls = mutableSetOf<String>()
        val seenNotificationActivities = mutableSetOf<String>()
        val seenGenericNotifications = mutableSetOf<String>()

        var genericNotificationCount = 0

        for (sbn in notifications) {
            val notification = sbn.notification ?: continue

            if (
                notification.flags and
                Notification.FLAG_GROUP_SUMMARY != 0
            ) {
                continue
            }

            if (isMediaNotification(notification)) {
                continue
            }

            if (isCallNotification(notification)) {
                val activityId = "call:${sbn.key}"
                seenCalls.add(activityId)

                if (isModuleEnabled(IslandEventContract.EVENT_CALLS)) {
                    publishCallActivity(sbn, activityId)
                } else {
                    removeStructuredActivity(activityId)
                }

                continue
            }

            val detected = detectNotificationActivity(sbn)

            if (detected != null) {
                val activityId = "notification:${sbn.key}"

                seenNotificationActivities.add(sbn.key)
                activeNotificationActivityIds[sbn.key] = activityId

                if (isModuleEnabled(detected.type)) {
                    publishActivity(activityId, detected, sourcePackage = sbn.packageName)
                } else {
                    removeStructuredActivity(activityId)
                }

                continue
            }

            if (!sbn.isOngoing) {
                genericNotificationCount++

                if (isModuleEnabled(IslandEventContract.EVENT_NOTIFICATIONS)) {
                    seenGenericNotifications.add(sbn.key)
                    publishGenericNotification(sbn)
                }
            }
        }

        val missingCalls = activeCallActivityIds - seenCalls
        missingCalls.forEach { activityId ->
            removeStructuredActivity(activityId)
        }

        activeCallActivityIds.clear()
        activeCallActivityIds.addAll(seenCalls.filter {
            isModuleEnabled(IslandEventContract.EVENT_CALLS)
        })

        val missingNotifications =
            activeNotificationActivityIds.keys - seenNotificationActivities

        missingNotifications.forEach { key ->
            activeNotificationActivityIds.remove(key)?.let {
                removeStructuredActivity(it)
            }
        }

        val missingGenericNotifications =
            activeGenericNotificationIds.keys - seenGenericNotifications

        missingGenericNotifications.forEach { key ->
            activeGenericNotificationIds.remove(key)?.let {
                removeStructuredActivity(it)
            }
            genericNotificationFingerprints.remove(key)
        }

        sendEvent(
            IslandEventContract.EVENT_CALLS,
            activeCallActivityIds.isNotEmpty(),
            if (activeCallActivityIds.isNotEmpty()) {
                "${activeCallActivityIds.size} active call notification(s)"
            } else {
                "No active calls"
            }
        )

        val notificationDetail = "$genericNotificationCount notification(s)"
        if (!isModuleEnabled(IslandEventContract.EVENT_NOTIFICATIONS)) {
            lastNotificationEventDetail = null
        } else if (notificationDetail != lastNotificationEventDetail) {
            lastNotificationEventDetail = notificationDetail
            sendEvent(
                IslandEventContract.EVENT_NOTIFICATIONS,
                genericNotificationCount > 0,
                notificationDetail
            )
        }

        refreshMediaState()
    }

    /**
     * Publishes a regular app notification to the island queue.
     *
     * Only information exposed by Android's notification extras is used.
     * Apps or users that hide notification previews may provide no message body.
     */
    private val spamLog = mutableMapOf<String, MutableList<Pair<Long, String>>>()

    private fun publishGenericNotification(sbn: StatusBarNotification) {
        val notification = sbn.notification
        val extras = notification.extras ?: Bundle.EMPTY
        val notificationKey = sbn.key
        val activityId = "generic-notification:$notificationKey"

        val appLabel = try {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (exception: Exception) {
            sbn.packageName.substringAfterLast('.').ifBlank { "Notification" }
        }

        val standardTitle = extras.getCharSequence(
            Notification.EXTRA_TITLE
        )?.toString().orEmpty()

        val standardText = extras.getCharSequence(
            Notification.EXTRA_TEXT
        )?.toString().orEmpty()

        val bigText = extras.getCharSequence(
            Notification.EXTRA_BIG_TEXT
        )?.toString().orEmpty()

        val subText = extras.getCharSequence(
            Notification.EXTRA_SUB_TEXT
        )?.toString().orEmpty()

        var messageSender = ""
        var messageBody = ""

        // MessagingStyle exposes recent messages as Bundles in EXTRA_MESSAGES.
        // Parse defensively because notification extras vary by Android version
        // and by the app that created the notification.
        try {
            val rawMessages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            val latestMessage = rawMessages
                ?.lastOrNull()
                ?.let { parcelable ->
                    parcelable as? Bundle
                }

            if (latestMessage != null) {
                messageSender = latestMessage.getCharSequence("sender")
                    ?.toString()
                    .orEmpty()
                messageBody = latestMessage.getCharSequence("text")
                    ?.toString()
                    .orEmpty()
            }
        } catch (exception: Exception) {
            Log.d(TAG, "Unable to parse MessagingStyle extras for $notificationKey")
        }

        val textLines = try {
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                ?.mapNotNull { it?.toString()?.takeIf(String::isNotBlank) }
                ?.joinToString("\n")
                .orEmpty()
        } catch (_: Exception) {
            ""
        }

        val title = messageSender.ifBlank {
            standardTitle.ifBlank { appLabel }
        }

        val body = messageBody.ifBlank {
            bigText.ifBlank {
                textLines.ifBlank {
                    standardText.ifBlank { subText }
                }
            }
        }

        val fingerprint = listOf(
            title,
            appLabel,
            body,
            subText
        ).joinToString("\u0000")

        val notifPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Blocked apps never reach the island.
        val blocked = notifPrefs.getStringSet(IslandEventContract.KEY_NOTIF_BLOCKED, emptySet()).orEmpty()
        if (sbn.packageName in blocked) {
            removeStructuredActivity(activityId)
            return
        }

        // Anti-spam: drop exact repeats and bursts from one app.
        if (notifPrefs.getBoolean(IslandEventContract.KEY_NOTIF_ANTISPAM, false) &&
            genericNotificationFingerprints[notificationKey] != fingerprint
        ) {
            val now = System.currentTimeMillis()
            val recent = spamLog.getOrPut(sbn.packageName) { mutableListOf() }
            recent.removeAll { now - it.first > 10_000L }
            val duplicate = recent.any { it.second == fingerprint }
            if (duplicate || recent.size >= 3) {
                genericNotificationFingerprints[notificationKey] = fingerprint
                activeGenericNotificationIds[notificationKey] = activityId
                return
            }
            recent.add(now to fingerprint)
        }

        activeGenericNotificationIds[notificationKey] = activityId

        // NotificationListenerService may refresh the full active list for
        // ranking changes. Avoid republishing unchanged cards, which would
        // continually restart the island's auto-collapse timer.
        if (genericNotificationFingerprints[notificationKey] == fingerprint) {
            return
        }

        genericNotificationFingerprints[notificationKey] = fingerprint

        val intent = Intent(
            IslandEventContract.ACTION_ACTIVITY_UPDATE
        ).apply {
            setPackage(packageName)

            putExtra(
                IslandEventContract.EXTRA_ACTIVITY_ID,
                activityId
            )
            putExtra(
                IslandEventContract.EXTRA_ACTIVITY_TYPE,
                IslandEventContract.EVENT_NOTIFICATIONS
            )
            putExtra(
                IslandEventContract.EXTRA_ACTIVITY_TITLE,
                title
            )
            putExtra(
                IslandEventContract.EXTRA_ACTIVITY_SUBTITLE,
                appLabel
            )
            putExtra(
                IslandEventContract.EXTRA_ACTIVITY_DESCRIPTION,
                body
            )
            putExtra(
                IslandEventContract.EXTRA_ACTIVITY_PROGRESS,
                0f
            )
            putExtra(
                IslandEventContract.EXTRA_ACTIVITY_INDETERMINATE,
                true
            )
            putExtra(
                IslandEventContract.EXTRA_ACTIVITY_UPDATED_AT,
                System.currentTimeMillis()
            )
            putExtra(
                IslandEventContract.EXTRA_ACTIVITY_PRIORITY,
                55
            )
            putExtra(
                IslandEventContract.EXTRA_ACTIVITY_ONGOING,
                true
            )
            putExtra(
                IslandEventContract.EXTRA_ACTIVITY_STATE,
                IslandEventContract.STATE_ACTIVE
            )

            putExtra("dyna_notch_notification_package", sbn.packageName)
            putExtra(
                "dyna_notch_notification_content_intent",
                notification.contentIntent
            )
            addNotificationActionExtras(this, notification)
        }

        sendBroadcast(intent)

        // Optional: hide the system heads-up/shade entry once the island has shown it.
        if (notifPrefs.getBoolean(IslandEventContract.KEY_NOTIF_SUPPRESS, false) &&
            sbn.packageName != packageName
        ) {
            try {
                cancelNotification(sbn.key)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Hands the island the notification's own Reply (a free-form RemoteInput) and one quick
     * action (Like / Mark as read / ...), so the island card can offer them like the shade does.
     */
    private fun addNotificationActionExtras(target: Intent, notification: Notification) {
        try {
            val actions = notification.actions ?: return

            var replyAction: Notification.Action? = null
            var replyInput: android.app.RemoteInput? = null
            for (action in actions) {
                if (action == null || action.actionIntent == null) continue
                val input = action.remoteInputs?.firstOrNull { it.allowFreeFormInput }
                if (input != null) {
                    replyAction = action
                    replyInput = input
                    break
                }
            }

            if (replyAction != null && replyInput != null) {
                target.putExtra("dyna_notch_notification_reply_intent", replyAction.actionIntent)
                target.putExtra("dyna_notch_notification_reply_key", replyInput.resultKey)
                target.putExtra(
                    "dyna_notch_notification_reply_label",
                    replyAction.title?.toString().orEmpty()
                )
            }

            // Quick action. Only a real Like (thumbs-up / titled "Like"), or, on a chat-style
            // notification that has Reply, its "Mark as read" / first harmless action. Plain
            // notifications (games, etc.) get no buttons, and Delete / Archive / Mute are never offered.
            var quick: Notification.Action? = null
            var quickRank = 0
            for (action in actions) {
                if (action == null || action === replyAction) continue
                if (action.actionIntent == null) continue
                val label = action.title?.toString()?.trim().orEmpty()
                if (label.isEmpty()) continue
                if (!action.remoteInputs.isNullOrEmpty()) continue

                val semantic = if (Build.VERSION.SDK_INT >= 28) action.semanticAction else 0
                val rank = when {
                    semantic == Notification.Action.SEMANTIC_ACTION_THUMBS_UP -> 4
                    label.equals("like", ignoreCase = true) || label.contains("\uD83D\uDC4D") -> 3
                    replyAction == null -> 0
                    semantic == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ -> 2
                    semantic == Notification.Action.SEMANTIC_ACTION_DELETE ||
                            semantic == Notification.Action.SEMANTIC_ACTION_ARCHIVE ||
                            semantic == Notification.Action.SEMANTIC_ACTION_MUTE ||
                            semantic == Notification.Action.SEMANTIC_ACTION_UNMUTE ||
                            semantic == Notification.Action.SEMANTIC_ACTION_THUMBS_DOWN ||
                            semantic == Notification.Action.SEMANTIC_ACTION_CALL -> 0
                    else -> 1
                }
                if (rank > quickRank) {
                    quick = action
                    quickRank = rank
                }
            }

            if (quick != null) {
                target.putExtra("dyna_notch_notification_like_intent", quick.actionIntent)
                target.putExtra("dyna_notch_notification_like_label", quick.title.toString())
            }
        } catch (exception: Exception) {
            Log.w("DynaNotch", "Unable to read notification actions", exception)
        }
    }

    private fun isMediaNotification(notification: Notification): Boolean {
        return notification.category == Notification.CATEGORY_TRANSPORT
    }

    private fun isCallNotification(notification: Notification): Boolean {
        val extras = notification.extras ?: Bundle.EMPTY

        val template = extras.getString(
            Notification.EXTRA_TEMPLATE
        ).orEmpty()

        return notification.category == Notification.CATEGORY_CALL ||
                template.contains("CallStyle", ignoreCase = true)
    }

    // ---------------------------------------------------------
    // CALL ACTIVITIES
    // ---------------------------------------------------------

    private fun publishCallActivity(
        sbn: StatusBarNotification,
        activityId: String
    ) {
        val notification = sbn.notification
        val extras = notification.extras ?: Bundle.EMPTY

        val title = extras.getCharSequence(
            Notification.EXTRA_TITLE
        )?.toString()?.takeIf { it.isNotBlank() }
            ?: "Active call"

        val subtitle = extras.getCharSequence(
            Notification.EXTRA_TEXT
        )?.toString().orEmpty()

        val description = extras.getCharSequence(
            Notification.EXTRA_BIG_TEXT
        )?.toString().orEmpty()

        val showChronometer = extras.getBoolean(
            Notification.EXTRA_SHOW_CHRONOMETER,
            false
        )

        val startedAt = if (
            showChronometer && notification.`when` > 0L
        ) {
            notification.`when`
        } else {
            0L
        }

        publishActivity(
            activityId,
            DetectedActivity(
                type = IslandEventContract.EVENT_CALLS,
                title = title,
                subtitle = subtitle,
                description = description,
                startedAt = startedAt,
                priority = 100,
                indeterminate = true
            ),
            sourcePackage = sbn.packageName
        )
    }

    // ---------------------------------------------------------
    // NOTIFICATION ACTIVITY DETECTION
    // ---------------------------------------------------------

    private fun detectNotificationActivity(
        sbn: StatusBarNotification
    ): DetectedActivity? {
        val notification = sbn.notification
        val extras = notification.extras ?: Bundle.EMPTY

        val packageName = sbn.packageName.lowercase()

        val extrasTitle = extras.getCharSequence(
            Notification.EXTRA_TITLE
        )?.toString().orEmpty()

        val extrasText = extras.getCharSequence(
            Notification.EXTRA_TEXT
        )?.toString().orEmpty()

        val extrasBigText = extras.getCharSequence(
            Notification.EXTRA_BIG_TEXT
        )?.toString().orEmpty()

        val extrasSubText = extras.getCharSequence(
            Notification.EXTRA_SUB_TEXT
        )?.toString().orEmpty()

        // Maps/Waze: custom RemoteViews notifications leave the extras empty, so read the
        // visible text instead (order: instruction/distance, street, trip summary).
        val navPackage = NavigationNotifications.isNavigationPackage(packageName)
        val remote = if (
            navPackage &&
            extrasTitle.isBlank() && extrasText.isBlank() && extrasBigText.isBlank()
        ) NavigationNotifications.remoteTexts(this, notification) else emptyList()

        val title = extrasTitle.ifBlank { remote.getOrNull(0).orEmpty() }
        val text = extrasText.ifBlank { remote.getOrNull(1).orEmpty() }
        val bigText = extrasBigText
        val subText = extrasSubText.ifBlank { remote.drop(2).joinToString(" \u2022 ") }

        if (navPackage) {
            Log.d(
                TAG,
                "Nav candidate pkg=$packageName ongoing=${sbn.isOngoing} " +
                        "title='$title' text='$text' sub='$subText' remote=${remote.size}"
            )
        }

        val combined = listOf(
            title,
            text,
            bigText,
            subText,
            notification.tickerText?.toString().orEmpty()
        ).joinToString(" ").lowercase()

        if (combined.isBlank() && !(navPackage && sbn.isOngoing)) return null

        val progress = extras.getInt(
            Notification.EXTRA_PROGRESS,
            0
        )

        val progressMax = extras.getInt(
            Notification.EXTRA_PROGRESS_MAX,
            0
        )

        val indeterminate = extras.getBoolean(
            Notification.EXTRA_PROGRESS_INDETERMINATE,
            progressMax <= 0
        )

        val normalizedProgress = if (progressMax > 0) {
            (progress.toFloat() / progressMax.toFloat())
                .coerceIn(0f, 1f)
        } else {
            0f
        }

        val showChronometer = extras.getBoolean(
            Notification.EXTRA_SHOW_CHRONOMETER,
            false
        )

        val startedAt = if (
            showChronometer && notification.`when` > 0L
        ) {
            notification.`when`
        } else {
            0L
        }

        val safeTitle = title.ifBlank {
            if (navPackage) "Navigation" else "Active activity"
        }

        val safeSubtitle = text.ifBlank {
            subText
        }

        val safeDescription = bigText.ifBlank {
            text
        }

        val signal = NotificationSignal(
            packageName = packageName,
            combined = combined,
            progressMax = progressMax,
            progress = normalizedProgress,
            indeterminate = indeterminate,
            startedAt = startedAt,
            title = safeTitle,
            subtitle = safeSubtitle,
            description = safeDescription,
            ongoing = sbn.isOngoing,
            postTime = sbn.postTime
        )

        fun activity(
            type: String,
            priority: Int,
            forceIndeterminate: Boolean = false
        ) = signal.toActivity(type, priority, forceIndeterminate)

        // Newer modules (Shazam, Flipper, payments, flights, transit, bookings). Checked before
        // navigation so Google Maps in transit mode is not mistaken for turn-by-turn.
        NewActivityDetectors.detect(signal)?.let { return it }

        // Navigation
        val navigationPackage = navPackage

        val navigationText = NavigationNotifications.looksLikeNavigation(
            combined,
            sbn.isOngoing
        )

        if (navigationPackage && navigationText) {
            return activity(
                IslandEventContract.EVENT_NAVIGATION,
                95
            )
        }

        // Timer / Stopwatch (see activities/timer/TimerDetector.kt)
        TimerDetector.detect(signal)?.let { return it }

        // Screen recording
        val recMode = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(ScreenRecordService.PREF_MODE, ScreenRecordService.MODE_BUILTIN)
        if (
            recMode == ScreenRecordService.MODE_PHONE &&
            packageName != this.packageName.lowercase() &&
            (combined.contains("screen recording") ||
                    combined.contains("recording your screen") ||
                    combined.contains("screen recorder"))
        ) {
            return activity(
                IslandEventContract.EVENT_SCREEN_RECORDING,
                90,
                forceIndeterminate = true
            )
        }

        // Screen casting
        if (
            combined.contains("casting screen") ||
            combined.contains("screen cast") ||
            combined.contains("cast screen") ||
            combined.contains("sharing your screen")
        ) {
            return activity(
                IslandEventContract.EVENT_SCREEN_CAST,
                85,
                forceIndeterminate = true
            )
        }

        // File transfer
        val transferPackage =
            packageName.contains("quickshare") ||
                    packageName.contains("nearby") ||
                    packageName.contains("bluetooth")

        val transferText = listOf(
            "sending file",
            "receiving file",
            "transferring file",
            "file transfer",
            "sharing file",
            "quick share",
            "nearby share"
        ).any { combined.contains(it) }

        if (transferPackage || transferText) {
            if (transferText || progressMax > 0) {
                return activity(
                    IslandEventContract.EVENT_FILE_TRANSFER,
                    80
                )
            }
        }

        // Downloads
        val downloadText = listOf(
            "downloading",
            "download in progress",
            "download started",
            "download complete",
            "downloading file"
        ).any { combined.contains(it) }

        val downloadPackage =
            packageName.contains("download") ||
                    packageName.contains("browser")

        if (downloadText || (downloadPackage && progressMax > 0)) {
            return activity(
                IslandEventContract.EVENT_DOWNLOAD,
                75
            )
        }

        // Delivery
        val deliveryPackage =
            packageName.contains("foodpanda") ||
                    packageName.contains("lalamove") ||
                    packageName.contains("grabfood")

        val deliveryText = listOf(
            "out for delivery",
            "delivery is on its way",
            "your order is arriving",
            "order is arriving",
            "delivery arriving",
            "order picked up"
        ).any { combined.contains(it) }

        // New apps/phrases: package alone is not enough (avoids promo pings), so it must be an
        // ongoing notification or carry a delivery phrase.
        val newDelivery = RideDeliveryApps.matchesDeliveryText(combined) ||
                (RideDeliveryApps.isDeliveryPackage(packageName) && sbn.isOngoing)

        if (deliveryPackage || deliveryText || newDelivery) {
            return activity(
                IslandEventContract.EVENT_DELIVERY,
                75
            )
        }

        // Ride tracking
        val ridePackage =
            packageName.contains("grab") ||
                    packageName.contains("joyride") ||
                    packageName.contains("angkas") ||
                    packageName.contains("uber")

        val rideText = listOf(
            "driver is arriving",
            "driver is on the way",
            "your driver",
            "ride is arriving",
            "trip started",
            "your ride"
        ).any { combined.contains(it) }

        val newRide = RideDeliveryApps.matchesRideText(combined) ||
                (RideDeliveryApps.isRidePackage(packageName) && sbn.isOngoing)

        if (ridePackage || rideText || newRide) {
            return activity(
                IslandEventContract.EVENT_RIDE,
                80
            )
        }

        // Sports live updates
        val sportsText = listOf(
            "live score",
            "live scores",
            "match started",
            "match update",
            "half-time",
            "halftime",
            "full-time",
            "final score"
        ).any { combined.contains(it) }

        if (sportsText) {
            return activity(
                IslandEventContract.EVENT_SPORTS,
                60,
                forceIndeterminate = true
            )
        }

        return null
    }

    // ---------------------------------------------------------
    // MEDIA SESSION DETECTION
    // ---------------------------------------------------------

    private fun registerMediaSessionListener() {
        val manager = mediaSessionManager ?: return

        try {
            val component = ComponentName(
                this,
                IslandEventListener::class.java
            )

            val listener =
                MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
                    refreshMediaState(controllers)
                }

            manager.addOnActiveSessionsChangedListener(
                listener,
                component,
                handler
            )

            mediaSessionListener = listener

            refreshMediaState()
        } catch (exception: SecurityException) {
            Log.e(
                TAG,
                "Media session access denied. Notification access may not be granted.",
                exception
            )
        } catch (exception: Exception) {
            Log.e(TAG, "Unable to register media listener", exception)
        }
    }

    private fun unregisterMediaSessionListener() {
        val manager = mediaSessionManager
        val listener = mediaSessionListener

        if (manager != null && listener != null) {
            try {
                manager.removeOnActiveSessionsChangedListener(listener)
            } catch (exception: Exception) {
                Log.w(TAG, "Unable to unregister media listener", exception)
            }
        }

        mediaSessionListener = null
    }

    private fun refreshMediaState(
        suppliedControllers: List<MediaController>? = null
    ) {
        if (!isModuleEnabled(IslandEventContract.EVENT_MEDIA)) {
            activeMediaActivityIds.toList().forEach {
                removeStructuredActivity(it)
            }

            activeMediaActivityIds.clear()
            trackedControllers.clear()
            unregisterTrackedMediaCallbacks()
            handler.removeCallbacks(mediaTicker)
            mediaTickerScheduled = false

            sendEvent(
                IslandEventContract.EVENT_MEDIA,
                false,
                "Media module disabled"
            )

            return
        }

        val controllers = suppliedControllers ?: try {
            mediaSessionManager?.getActiveSessions(
                ComponentName(
                    this,
                    IslandEventListener::class.java
                )
            ).orEmpty()
        } catch (exception: SecurityException) {
            Log.e(TAG, "Unable to access media sessions", exception)
            emptyList()
        } catch (exception: Exception) {
            Log.e(TAG, "Media session refresh failed", exception)
            emptyList()
        }

        val seenIds = mutableSetOf<String>()

        for (controller in controllers) {
            val id = mediaId(controller)
            val metadata = controller.metadata ?: continue
            val playback = controller.playbackState

            val state = playback?.state ?: PlaybackState.STATE_NONE

            val isPlaying =
                state == PlaybackState.STATE_PLAYING ||
                        state == PlaybackState.STATE_BUFFERING ||
                        state == PlaybackState.STATE_CONNECTING

            val isPaused = state == PlaybackState.STATE_PAUSED

            if (!isPlaying && !isPaused) {
                mediaLastActiveElapsed.remove(id)
                removeCachedArtwork(id)
                continue
            }

            val title = metadata.getString(
                MediaMetadata.METADATA_KEY_TITLE
            )?.takeIf { it.isNotBlank() } ?: continue

            val artist = metadata.getString(
                MediaMetadata.METADATA_KEY_ARTIST
            ).orEmpty()

            val album = metadata.getString(
                MediaMetadata.METADATA_KEY_ALBUM
            ).orEmpty()

            val duration = max(
                0L,
                metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
            )

            val position = estimatedPlaybackPosition(playback)

            val progress = if (duration > 0L) {
                (position.toFloat() / duration.toFloat())
                    .coerceIn(0f, 1f)
            } else {
                0f
            }

            val nowElapsed = SystemClock.elapsedRealtime()

            if (isPlaying) {
                mediaLastActiveElapsed[id] = nowElapsed
            }

            // A paused session we never saw playing (apps like Spotify keep the last track
            // around for days) must age from the session's own last update, not from "now",
            // otherwise it never expires and an old song shows up as if it just played.
            if (isPaused && mediaLastActiveElapsed[id] == null) {
                val lastUpdate = playback?.lastPositionUpdateTime ?: 0L
                mediaLastActiveElapsed[id] = if (lastUpdate in 1..nowElapsed) lastUpdate else 0L
            }

            val lastActive = mediaLastActiveElapsed[id] ?: nowElapsed

            if (
                isPaused &&
                nowElapsed - lastActive > PAUSED_MEDIA_GRACE
            ) {
                mediaLastActiveElapsed.remove(id)
                removeCachedArtwork(id)
                continue
            }

            seenIds.add(id)
            registerMediaController(id, controller)

            val artwork = resolveArtworkUri(id, metadata)

            publishActivity(
                id,
                DetectedActivity(
                    type = IslandEventContract.EVENT_MEDIA,
                    title = title,
                    subtitle = artist,
                    description = album.ifBlank {
                        controller.packageName
                    },
                    progress = progress,
                    indeterminate = duration <= 0L,
                    durationMs = duration,
                    priority = if (isPlaying) 75 else 60,
                    state = if (isPaused) {
                        IslandEventContract.STATE_PAUSED
                    } else {
                        IslandEventContract.STATE_ACTIVE
                    }
                ),
                artwork,
                controller.packageName
            )
        }

        val missingIds = activeMediaActivityIds - seenIds

        missingIds.forEach {
            removeStructuredActivity(it)
            mediaLastActiveElapsed.remove(it)
            removeCachedArtwork(it)
        }

        activeMediaActivityIds.clear()
        activeMediaActivityIds.addAll(seenIds)

        removeMissingMediaControllers(seenIds)

        sendEvent(
            IslandEventContract.EVENT_MEDIA,
            seenIds.isNotEmpty(),
            if (seenIds.isNotEmpty()) {
                "${seenIds.size} media session(s)"
            } else {
                "No active media"
            }
        )

        if (hasPlayingMedia()) {
            scheduleMediaTicker()
        } else {
            handler.removeCallbacks(mediaTicker)
            mediaTickerScheduled = false
        }
    }

    private fun resolveArtworkUri(
        activityId: String,
        metadata: MediaMetadata
    ): String? {
        // 1) Embedded bitmap first: it is always readable by us. (Previously the URI won,
        //    but many apps publish URIs we cannot open, e.g. spotify:image:..., or content://
        //    URIs we have no grant for, and the cover silently never showed.)
        val bitmap: Bitmap? = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        if (bitmap != null && !bitmap.isRecycled) {
            try {
                val dir = File(cacheDir, ARTWORK_DIR_NAME).apply { mkdirs() }
                // Name is per TRACK (not per Bitmap instance) so the URI stays stable while
                // a song plays and changes when the song changes.
                val trackKey = listOf(
                    metadata.getString(MediaMetadata.METADATA_KEY_TITLE),
                    metadata.getString(MediaMetadata.METADATA_KEY_ARTIST),
                    metadata.getString(MediaMetadata.METADATA_KEY_ALBUM)
                ).joinToString("|").hashCode()
                val safeName = activityId.replace(Regex("[^A-Za-z0-9._-]"), "_") +
                        "_" + Integer.toHexString(trackKey) + ".png"
                val file = File(dir, safeName)
                val fileUri = Uri.fromFile(file).toString()

                if (!file.exists() || file.length() == 0L) {
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                    }
                }

                val previous = cachedArtworkUris[activityId]
                if (previous != null && previous != fileUri) {
                    removeCachedArtwork(activityId)
                }
                cachedArtworkUris[activityId] = fileUri
                return fileUri
            } catch (e: Exception) {
                android.util.Log.w("DynaNotch", "Unable to cache album art", e)
            }
        }

        // 2) Otherwise a URI we can actually open (http(s) needs INTERNET permission).
        val uriString = listOf(
            MediaMetadata.METADATA_KEY_ART_URI,
            MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI
        ).firstNotNullOfOrNull { key ->
            metadata.getString(key)?.takeIf { value ->
                value.isNotBlank() && Uri.parse(value).scheme?.lowercase() in
                        setOf("http", "https", "content", "file")
            }
        }
        if (uriString != null) return uriString

        return cachedArtworkUris[activityId]
    }

    private fun removeCachedArtwork(activityId: String) {
        cachedArtworkUris.remove(activityId)?.let { uriStr ->
            try {
                val uri = Uri.parse(uriStr)
                if (uri.scheme == "file") {
                    uri.path?.let { File(it).delete() }
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun clearArtworkCache() {
        cachedArtworkUris.keys.toList().forEach(::removeCachedArtwork)
        try {
            File(cacheDir, ARTWORK_DIR_NAME).deleteRecursively()
        } catch (_: Exception) {
        }
    }

    private fun mediaId(controller: MediaController): String {
        return "media:${controller.packageName}:" +
                controller.sessionToken.hashCode()
    }

    private fun estimatedPlaybackPosition(
        playback: PlaybackState?
    ): Long {
        if (playback == null) return 0L

        var position = max(0L, playback.position)

        if (
            playback.state == PlaybackState.STATE_PLAYING &&
            playback.lastPositionUpdateTime > 0L
        ) {
            val elapsed = max(
                0L,
                SystemClock.elapsedRealtime() -
                        playback.lastPositionUpdateTime
            )

            val estimatedAdvance =
                (elapsed * playback.playbackSpeed).toLong()

            position += estimatedAdvance
        }

        return max(0L, position)
    }

    private fun registerMediaController(
        id: String,
        controller: MediaController
    ) {
        if (trackedControllers[id] === controller) return

        trackedControllers[id]?.let { previous ->
            mediaCallbacks[id]?.let { callback ->
                try {
                    previous.unregisterCallback(callback)
                } catch (_: Exception) {
                }
            }
        }

        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                refreshMediaState()
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                refreshMediaState()
            }

            override fun onSessionDestroyed() {
                removeStructuredActivity(id)
                activeMediaActivityIds.remove(id)
                mediaLastActiveElapsed.remove(id)
                removeCachedArtwork(id)
                trackedControllers.remove(id)
                mediaCallbacks.remove(id)
                refreshMediaState()
            }
        }

        try {
            controller.registerCallback(callback, handler)
            trackedControllers[id] = controller
            mediaCallbacks[id] = callback
        } catch (exception: Exception) {
            Log.w(TAG, "Unable to track media controller", exception)
        }
    }

    private fun removeMissingMediaControllers(
        seenIds: Set<String>
    ) {
        val missing = trackedControllers.keys - seenIds

        missing.forEach { id ->
            val controller = trackedControllers.remove(id)
            val callback = mediaCallbacks.remove(id)

            if (controller != null && callback != null) {
                try {
                    controller.unregisterCallback(callback)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun unregisterTrackedMediaCallbacks() {
        trackedControllers.forEach { (id, controller) ->
            mediaCallbacks[id]?.let { callback ->
                try {
                    controller.unregisterCallback(callback)
                } catch (_: Exception) {
                }
            }
        }

        trackedControllers.clear()
        mediaCallbacks.clear()
    }

    private fun clearTrackedMedia() {
        handler.removeCallbacks(mediaTicker)
        mediaTickerScheduled = false

        unregisterTrackedMediaCallbacks()

        activeMediaActivityIds.toList().forEach {
            removeStructuredActivity(it)
            removeCachedArtwork(it)
        }

        activeMediaActivityIds.clear()
        mediaLastActiveElapsed.clear()
    }

    private fun hasPlayingMedia(): Boolean {
        return trackedControllers.values.any { controller ->
            val state = controller.playbackState?.state

            state == PlaybackState.STATE_PLAYING ||
                    state == PlaybackState.STATE_BUFFERING ||
                    state == PlaybackState.STATE_CONNECTING
        }
    }

    private fun scheduleMediaTicker() {
        if (mediaTickerScheduled) return

        mediaTickerScheduled = true

        handler.postDelayed(
            mediaTicker,
            MEDIA_REFRESH_INTERVAL
        )
    }

    // ---------------------------------------------------------
    // STRUCTURED ACTIVITY BROADCASTS
    // ---------------------------------------------------------

    private fun publishActivity(
        activityId: String,
        activity: DetectedActivity,
        artworkUri: String? = null,
        sourcePackage: String? = null
    ) {
        if (!isModuleEnabled(activity.type)) {
            removeStructuredActivity(activityId)
            return
        }

        val intent = Intent(
            IslandEventContract.ACTION_ACTIVITY_UPDATE
        ).apply {
            setPackage(packageName)

            putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, activityId)
            putExtra(IslandEventContract.EXTRA_ACTIVITY_TYPE, activity.type)
            putExtra(IslandEventContract.EXTRA_ACTIVITY_TITLE, activity.title)
            putExtra(IslandEventContract.EXTRA_ACTIVITY_SUBTITLE, activity.subtitle)
            putExtra(IslandEventContract.EXTRA_ACTIVITY_DESCRIPTION, activity.description)
            putExtra(IslandEventContract.EXTRA_ACTIVITY_PROGRESS, activity.progress.coerceIn(0f, 1f))
            putExtra(IslandEventContract.EXTRA_ACTIVITY_INDETERMINATE, activity.indeterminate)
            putExtra(IslandEventContract.EXTRA_ACTIVITY_STARTED_AT, activity.startedAt)
            putExtra(IslandEventContract.EXTRA_ACTIVITY_UPDATED_AT, System.currentTimeMillis())
            putExtra(IslandEventContract.EXTRA_ACTIVITY_PRIORITY, activity.priority)
            putExtra(IslandEventContract.EXTRA_ACTIVITY_ONGOING, true)
            putExtra(IslandEventContract.EXTRA_ACTIVITY_STATE, activity.state)
            putExtra(IslandEventContract.EXTRA_ACTIVITY_DURATION_MS, activity.durationMs)

            if (artworkUri != null) {
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ARTWORK_URI, artworkUri)
            }

            if (!sourcePackage.isNullOrBlank()) {
                putExtra(IslandEventContract.EXTRA_ACTIVITY_PACKAGE, sourcePackage)
            }
        }

        sendBroadcast(intent)
    }

    private fun removeStructuredActivity(activityId: String) {
        val intent = Intent(
            IslandEventContract.ACTION_ACTIVITY_REMOVE
        ).apply {
            setPackage(packageName)
            putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, activityId)
        }

        sendBroadcast(intent)

        activeMediaActivityIds.remove(activityId)
        activeCallActivityIds.remove(activityId)
    }

    private fun clearStructuredActivities() {
        activeCallActivityIds.toList().forEach {
            removeStructuredActivity(it)
        }

        activeNotificationActivityIds.values.toList().forEach {
            removeStructuredActivity(it)
        }

        activeGenericNotificationIds.values.toList().forEach {
            removeStructuredActivity(it)
        }

        activeCallActivityIds.clear()
        activeNotificationActivityIds.clear()
        activeGenericNotificationIds.clear()
        genericNotificationFingerprints.clear()
    }

    // ---------------------------------------------------------
    // LEGACY EVENT BROADCASTS
    // ---------------------------------------------------------

    private fun sendEvent(
        key: String,
        active: Boolean,
        detail: String
    ) {
        if (!isModuleEnabled(key)) {
            if (active) {
                Log.d(TAG, "Module disabled: $key")
            }
            return
        }

        val intent = Intent(
            IslandEventContract.ACTION_EVENT_STATE
        ).apply {
            setPackage(packageName)
            putExtra(IslandEventContract.EXTRA_EVENT_KEY, key)
            putExtra(IslandEventContract.EXTRA_EVENT_ACTIVE, active)
            putExtra(IslandEventContract.EXTRA_EVENT_DETAIL, detail)
        }

        sendBroadcast(intent)
    }
}