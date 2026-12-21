package com.diamantes_lab.dyna_notch

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Choreographer
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.diamantes_lab.dyna_notch.overlay.components.IslandColors
import com.diamantes_lab.dyna_notch.overlay.IslandGestures
import com.diamantes_lab.dyna_notch.overlay.IslandWindow
import com.diamantes_lab.dyna_notch.overlay.MultitaskStyle
import com.diamantes_lab.dyna_notch.overlay.IslandBubbleWindow
import com.diamantes_lab.dyna_notch.overlay.IslandSideBarWindow
import com.diamantes_lab.dyna_notch.overlay.activities.IslandActivity
import com.diamantes_lab.dyna_notch.overlay.IslandRenderer
import com.diamantes_lab.dyna_notch.overlay.activities.IslandHost
import com.diamantes_lab.dyna_notch.overlay.activities.NotificationCardState
import com.diamantes_lab.dyna_notch.overlay.activities.notification.NOTIFICATION_ACTIONS_EXTRA_DP
import com.diamantes_lab.dyna_notch.overlay.activities.notification.renderNotificationCard
import com.diamantes_lab.dyna_notch.overlay.IslandGeometry
import com.diamantes_lab.dyna_notch.overlay.IslandStyle
import com.diamantes_lab.dyna_notch.overlay.activities.ActivityRegistry
import com.diamantes_lab.dyna_notch.overlay.components.CompactModel
import com.diamantes_lab.dyna_notch.overlay.components.NotchBackgroundDrawable
import com.diamantes_lab.dyna_notch.overlay.components.accentColorForType
import com.diamantes_lab.dyna_notch.overlay.components.addSpace
import com.diamantes_lab.dyna_notch.overlay.components.createChatBubbleIcon
import com.diamantes_lab.dyna_notch.overlay.components.createDot
import com.diamantes_lab.dyna_notch.overlay.components.createNavPointerIcon
import com.diamantes_lab.dyna_notch.overlay.components.createNavTurnArrowIcon
import com.diamantes_lab.dyna_notch.overlay.components.createOutputRouteIcon
import com.diamantes_lab.dyna_notch.overlay.components.createPauseIcon
import com.diamantes_lab.dyna_notch.overlay.components.createPlayIcon
import com.diamantes_lab.dyna_notch.overlay.components.createProgress
import com.diamantes_lab.dyna_notch.overlay.components.createSkipNextIcon
import com.diamantes_lab.dyna_notch.overlay.components.createSkipPreviousIcon
import com.diamantes_lab.dyna_notch.overlay.components.IslandMotion
import com.diamantes_lab.dyna_notch.overlay.activities.device.renderAudioDevice
import com.diamantes_lab.dyna_notch.overlay.components.BatteryState
import com.diamantes_lab.dyna_notch.overlay.components.UnlockState
import com.diamantes_lab.dyna_notch.overlay.components.renderBatteryExpanded
import com.diamantes_lab.dyna_notch.overlay.components.createText
import com.diamantes_lab.dyna_notch.overlay.components.createWaveformBars
import com.diamantes_lab.dyna_notch.overlay.components.dp
import com.diamantes_lab.dyna_notch.overlay.components.formatElapsed
import com.diamantes_lab.dyna_notch.overlay.components.rounded
import com.diamantes_lab.dyna_notch.overlay.components.setTextAppearance
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

private data class IslandEventDisplay(
    val key: String,
    val symbol: String,
    val title: String
)


private data class QueuedNotificationItem(
    val id: String,
    val title: String,
    val contextLabel: String,
    val body: String,
    val scale: Float = 1f,
    val packageName: String = "",
    val contentIntent: PendingIntent? = null,
    /** The notification's own Reply (free-form RemoteInput) and one quick action (Like...). */
    val replyIntent: PendingIntent? = null,
    val replyKey: String = "",
    val replyLabel: String = "",
    val likeIntent: PendingIntent? = null,
    val likeLabel: String = ""
) {
    val canReply: Boolean get() = replyIntent != null && replyKey.isNotBlank()
    val hasActions: Boolean get() = canReply || likeIntent != null
}






class IslandOverlayService : Service() {

    companion object {
        private const val UNLOCK_ID = "builtin:unlock"
        private const val UPDATE_ID = "builtin:update"
        private const val CHANNEL_ID = "dyna_notch_overlay"
        private const val NOTIFICATION_ID = 701
        private const val MAX_SECONDARY_ACTIVITIES = 3

        // The small chips for other running activities at the bottom of the expanded island.
        // Off: the island shows only the main activity. Flip to true to bring them back.
        private const val SHOW_SECONDARY_CHIPS = false
        private const val HYPER_GAP_DP = 8f

        // An open reply box with no typing for this long gives the keyboard / focus back.
        private const val REPLY_IDLE_MS = 25_000L
        private const val KEY_NOTIFICATION_AUTO_COLLAPSE_SECONDS =
            "notification_auto_collapse_seconds"

        private const val ACTION_EXPAND_OVERLAY =
            "com.diamantes_lab.dyna_notch.EXPAND_OVERLAY"

        private const val ACTION_COLLAPSE_OVERLAY =
            "com.diamantes_lab.dyna_notch.COLLAPSE_OVERLAY"

        private const val ACTION_SYNC_PREFS =
            "com.diamantes_lab.dyna_notch.SYNC_PREFS"

        private const val ACTION_MEDIA_ACTION =
            "com.diamantes_lab.dyna_notch.MEDIA_ACTION"

        private const val EXTRA_MEDIA_ACTION_NAME =
            "media_action_name"


        fun notifySettingsChanged(context: Context) {
            if (!DynaNotchAccessibilityService.isConnected()) return
            try {
                val intent = Intent(context, IslandOverlayService::class.java).apply {
                    action = ACTION_SYNC_PREFS
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
            }
        }
    }

    private lateinit var windowManager: WindowManager

    private var islandView: FrameLayout? = null
    private var contentLayout: LinearLayout? = null
    private var compactLayout: LinearLayout? = null
    private var lastCompactKey: String? = null
    private var expandedScroll: ScrollView? = null

    private var expanded = false
    private var isCompactPressed = false
    private var idleHidden = false
    private var hadVisibleActivity = false
    private var isNotchModeEnabled = false

    private var selectedActivityId: String? = null

    private val notificationQueue = mutableListOf<QueuedNotificationItem>()
    private var notificationIndex = 0



    private var compactWidth = 132f
    private var compactHeight = 36f
    private var islandRadius = 32f

    private var expandedWidth = 360f
    private var expandedHeight = 142f

    private val handler = Handler(Looper.getMainLooper())

    private var graceRunnable: Runnable? = null
    private var notificationCollapseRunnable: Runnable? = null
    private var expandRunnable: Runnable? = null
    private var receiverRegistered = false
    private var audioCallbackRegistered = false
    private var audioDeviceCallback: AudioDeviceCallback? = null

    private var activityRefreshRunnable: Runnable? = null
    private var activityRefreshRequestRunnable: Runnable? = null

    private val activeEvents = linkedSetOf<String>()
    private val eventDetails = mutableMapOf<String, String>()
    private val activeActivities = linkedMapOf<String, IslandActivity>()

    private var batteryPercentage = -1

    private val bubbleWindow: IslandBubbleWindow by lazy {
        IslandBubbleWindow(this, window) { id -> selectActivity(id) }.also {
            window.onWindowChanged = {
                it.reposition()
                sideBarWindow.reposition()
            }
        }
    }

    /** Lock island position + phone sideways: keeps the bar visible while its card is open. */
    private val sideBarWindow: IslandSideBarWindow by lazy {
        IslandSideBarWindow(this, window) {
            notificationTouched = true
            setExpanded(false)
        }
    }

    /** Shows / hides the multitasking bubble (or card strip) for the next running activity. */
    private fun updateMultitask() {
        // Lock island position + sideways: the next activity is a round bubble above the bar,
        // whatever style is picked (Off stays off).
        val baseStyle = MultitaskStyle.read(prefs)
        val verticalLock = window.verticalBarActive()
        val style = if (verticalLock && baseStyle != MultitaskStyle.OFF) MultitaskStyle.APPLE else baseStyle
        sideBarWindow.setPrimary(if (verticalLock && !idleHidden) getPrimaryActivity() else null)
        val activities = getVisibleActivities()
        val primary = getPrimaryActivity()
        val others = activities.filter { it.id != primary?.id }
        val secondary = others.firstOrNull()

        if (
            style == MultitaskStyle.OFF ||
            (style != MultitaskStyle.CARDS && expanded) ||
            idleHidden ||
            islandView == null ||
            primary == null ||
            secondary == null
        ) {
            stopCompactRotation()
            bubbleWindow.hide(animate = true)
            return
        }

        if (style == MultitaskStyle.CARDS && !expanded) {
            // Collapsed Cards: one island that rotates through the running activities
            // (icon left, value right), with a tab under it tinted by the next activity.
            startCompactRotation()
            bubbleWindow.show(style, others, expanded)
            return
        }

        stopCompactRotation()
        bubbleWindow.show(style, others, expanded)
    }

    private val compactRotation = object : Runnable {
        override fun run() {
            val list = getVisibleActivities()
            if (expanded || list.size < 2 ||
                MultitaskStyle.read(prefs) != MultitaskStyle.CARDS
            ) {
                compactRotating = false
                return
            }
            val ids = list.map { it.id }.sorted()
            val current = getPrimaryActivity()?.id
            val next = ids[(ids.indexOf(current) + 1).mod(ids.size)]
            selectedActivityId = next
            renderCompactActivity()
            handler.postDelayed(this, 3000L)
        }
    }
    private var compactRotating = false

    private fun startCompactRotation() {
        if (compactRotating) return
        compactRotating = true
        handler.postDelayed(compactRotation, 3000L)
    }

    private fun stopCompactRotation() {
        compactRotating = false
        handler.removeCallbacks(compactRotation)
    }

    private val window by lazy {
        IslandWindow(
            context = this,
            prefs = prefs,
            viewProvider = { islandView },
            notchModeProvider = { isNotchModeEnabled },
            expandedProvider = { expanded },
            compactHeightProvider = { compactTargetHeight() },
            compactWidthProvider = { compactTargetWidth() }
        )
    }

    private val prefs by lazy {
        getSharedPreferences(
            IslandEventContract.PREFS_NAME,
            MODE_PRIVATE
        )
    }

    private val eventDisplays: List<IslandEventDisplay> by lazy {
        ActivityModuleRegistry.getAll().map {
            IslandEventDisplay(
                key = it.id,
                symbol = it.symbol,
                title = it.title
            )
        }
    }

    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when {
                key == "island_width" ||
                        key == "island_height" ||
                        key == "island_radius" ||
                        key == IslandEventContract.KEY_NOTCH_MODE_ENABLED ||
                        key == IslandEventContract.KEY_NOTCH_WIDTH_DP ||
                        key == IslandEventContract.KEY_NOTCH_HEIGHT_DP -> {
                    syncNotchAndDimensions()
                }

                key?.contains("_geo_") == true -> {
                    syncNotchAndDimensions()
                }

                key == IslandEventContract.KEY_HIDE_IDLE ||
                        key == IslandEventContract.KEY_IDLE_DURATION -> {
                    updateAutomaticExpansion()
                }

                key == "hide_in_landscape" -> applyLandscapeVisibility()

                key == IslandEventContract.KEY_POSITION_X ||
                        key == IslandEventContract.KEY_POSITION_Y -> {
                    window.applySavedPosition()
                }

                key == IslandEventContract.KEY_LOCK_POSITION -> syncNotchAndDimensions()

                key == IslandEventContract.KEY_MOVE_ENABLED -> Unit

                key?.startsWith("event_") == true ||
                        key?.startsWith(
                            IslandEventContract.PREF_ACTIVITY_PREFIX
                        ) == true -> {
                    removeDisabledEvents()
                    renderActiveEvents()
                    updateAutomaticExpansion()
                }
            }
        }

    private fun syncNotchAndDimensions() {
        loadIslandDimensions()
        updateIslandAppearance()
        window.applySavedPosition()
        if (!expanded) {
            renderCompactActivity()
        } else {
            renderExpandedContent()
        }
    }

    // ---------------------------------------------------------
    // NOTIFICATION QUEUE HELPERS (TAP X NEXT / HOLD X CLEAR ALL)
    // ---------------------------------------------------------

    private fun syncNotificationQueue(
        title: String,
        contextLabel: String,
        body: String,
        scale: Float,
        id: String = "notif_default",
        packageName: String = "",
        contentIntent: PendingIntent? = null,
        replyIntent: PendingIntent? = null,
        replyKey: String = "",
        replyLabel: String = "",
        likeIntent: PendingIntent? = null,
        likeLabel: String = "",
        // A real notification update replaces the actions; a re-render keeps the stored ones.
        updateActions: Boolean = false
    ) {
        val previous = notificationQueue.firstOrNull { it.id == id }
        val item = QueuedNotificationItem(
            id = id,
            title = title.ifBlank { previous?.title ?: "Notification" },
            contextLabel = contextLabel.ifBlank { previous?.contextLabel ?: "Notification" },
            body = body.ifBlank { previous?.body ?: "New message received" },
            scale = scale,
            packageName = packageName.ifBlank { previous?.packageName.orEmpty() },
            contentIntent = contentIntent ?: previous?.contentIntent,
            replyIntent = if (updateActions) replyIntent else previous?.replyIntent,
            replyKey = if (updateActions) replyKey else previous?.replyKey.orEmpty(),
            replyLabel = if (updateActions) replyLabel else previous?.replyLabel.orEmpty(),
            likeIntent = if (updateActions) likeIntent else previous?.likeIntent,
            likeLabel = if (updateActions) likeLabel else previous?.likeLabel.orEmpty()
        )
        val existingIndex = notificationQueue.indexOfFirst { it.id == id }
        if (existingIndex >= 0) {
            notificationQueue[existingIndex] = item
        } else {
            notificationQueue.add(item)
        }
        if (notificationIndex >= notificationQueue.size) {
            notificationIndex = 0
        }
    }

    private fun currentQueuedNotification(): QueuedNotificationItem? {
        if (notificationQueue.isEmpty() || notificationIndex >= notificationQueue.size) {
            return null
        }
        return notificationQueue[notificationIndex]
    }

    private fun advanceNotificationQueue() {
        notificationTouched = true
        if (notificationQueue.isEmpty()) {
            notificationIndex = 0
            return
        }
        if (notificationIndex < notificationQueue.lastIndex) {
            notificationIndex++
        } else {
            notificationIndex = notificationQueue.size
        }
        // The next card may have (or lack) the Reply / Like row, so its height can change.
        endReplyMode()
        refreshExpandedSize()
        renderExpandedContent()
    }

    private fun clearAllQueuedNotifications() {
        cancelNotificationAutoCollapse()
        endReplyMode()
        notificationQueue.clear()
        notificationIndex = 0
        activeEvents.remove(IslandEventContract.EVENT_NOTIFICATIONS)
        eventDetails.remove(IslandEventContract.EVENT_NOTIFICATIONS)
        val notifActivityIds = activeActivities.values
            .filter { it.type == IslandEventContract.EVENT_NOTIFICATIONS }
            .map { it.id }
        notifActivityIds.forEach {
            activeActivities.remove(it)
            if (selectedActivityId == it) selectedActivityId = null
        }
        renderActiveEvents()
        updateAutomaticExpansion()
    }

    // ---------------------------------------------------------
    // NAVIGATION PARSER & CUSTOM VECTOR ICONS
    // ---------------------------------------------------------



    // ---------------------------------------------------------
    // MEDIA CONTROL EXECUTION
    // ---------------------------------------------------------

    private fun sendMediaKey(keyCode: Int) {
        try {
            val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
            val downEvent = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
            val upEvent = KeyEvent(KeyEvent.ACTION_UP, keyCode)
            audioManager.dispatchMediaKeyEvent(downEvent)
            audioManager.dispatchMediaKeyEvent(upEvent)
        } catch (_: Exception) {
        }

        try {
            sendBroadcast(
                Intent(ACTION_MEDIA_ACTION)
                    .setPackage(packageName)
                    .putExtra(EXTRA_MEDIA_ACTION_NAME, keyCode)
            )
        } catch (_: Exception) {
        }
    }

    /** Seek the song: needs the notification-listener access the island already asks for. */
    private fun handleMediaSeek(fraction: Float, activity: IslandActivity) {
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as android.media.session.MediaSessionManager
            val sessions = manager.getActiveSessions(ComponentName(this, IslandEventListener::class.java))
            val controller = sessions.firstOrNull { it.packageName == activity.sourcePackage }
                ?: sessions.firstOrNull { it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING }
                ?: sessions.firstOrNull()
                ?: return
            val duration = controller.metadata?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION) ?: 0L
            if (duration <= 0L) return
            controller.transportControls.seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
            activeActivities[activity.id] = activity.copy(
                progress = fraction.coerceIn(0f, 1f),
                updatedAt = System.currentTimeMillis()
            )
        } catch (_: Exception) {
        }
    }

    private fun handleMediaTransportAction(actionType: String, activity: IslandActivity) {
        when (actionType) {
            "prev" -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            "play_pause" -> {
                val isPaused = activity.state == IslandEventContract.STATE_PAUSED
                sendMediaKey(
                    if (isPaused) KeyEvent.KEYCODE_MEDIA_PLAY else KeyEvent.KEYCODE_MEDIA_PAUSE
                )
                val nextState = if (isPaused) {
                    IslandEventContract.STATE_ACTIVE
                } else {
                    IslandEventContract.STATE_PAUSED
                }
                activeActivities[activity.id] = activity.copy(state = nextState)
                renderActiveEvents()
            }
            "next" -> sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            "output" -> {
                try {
                    startActivity(
                        Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {
                }
            }
        }
    }

    // ---------------------------------------------------------
    // LIFECYCLE
    // ---------------------------------------------------------

    override fun onCreate() {
        super.onCreate()

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        ActivityModuleRegistry.migrateLegacyPreferences(prefs)
        createNotificationChannel()
        loadIslandDimensions()

        prefs.registerOnSharedPreferenceChangeListener(
            preferenceListener
        )

        registerEventReceiver()
        registerAudioCallback()
        registerBluetoothReceiver()
        restorePersistedEvents()
        startUpdateWatcher()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        if (!startAsForegroundService()) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!DynaNotchAccessibilityService.isConnected()) {
            stopSelf()
            return START_NOT_STICKY
        }

        loadIslandDimensions()

        if (islandView == null) showIsland()

        if (islandView == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        refreshBatteryState()
        updateAudioState()
        renderActiveEvents()
        updateAutomaticExpansion()

        when (intent?.action) {
            ACTION_EXPAND_OVERLAY -> {
                cancelGraceTimer()
                if (hasVisibleActivity()) setExpanded(true)
            }

            ACTION_COLLAPSE_OVERLAY -> setExpanded(false)

            ACTION_SYNC_PREFS -> {
                syncNotchAndDimensions()
                updateMultitask()
            }
        }

        requestCurrentActivities()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ---------------------------------------------------------
    // FOREGROUND SERVICE
    // ---------------------------------------------------------

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Dyna-Notch overlay",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps the Dyna-Notch overlay running"
            setShowBadge(false)
        }

        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    private fun createServicePendingIntent(
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(
            this,
            IslandOverlayService::class.java
        ).apply {
            this.action = action
        }

        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun startAsForegroundService(): Boolean {
        val builder =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }

        builder
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Dyna-Notch is active")
            .setContentText("Monitoring enabled island events")
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_view,
                    "Expand",
                    createServicePendingIntent(
                        ACTION_EXPAND_OVERLAY,
                        702
                    )
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Collapse",
                    createServicePendingIntent(
                        ACTION_COLLAPSE_OVERLAY,
                        703
                    )
                ).build()
            )

        return try {
            val notification = builder.build()

            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }

            true
        } catch (exception: Exception) {
            exception.printStackTrace()
            false
        }
    }

    // ---------------------------------------------------------
    // ACTIVITY REFRESH
    // ---------------------------------------------------------

    private fun requestCurrentActivities() {
        activityRefreshRequestRunnable?.let {
            handler.removeCallbacks(it)
        }

        sendActivityRefreshRequest()

        val retry = Runnable { sendActivityRefreshRequest() }
        activityRefreshRequestRunnable = retry
        handler.postDelayed(retry, 900L)
    }

    private fun sendActivityRefreshRequest() {
        try {
            sendBroadcast(
                Intent(IslandEventContract.ACTION_REFRESH_ACTIVITIES)
                    .setPackage(packageName)
            )
        } catch (exception: Exception) {
            exception.printStackTrace()
        }
    }

    private fun startActivityUiTicker() {
        stopActivityUiTicker()

        val runnable = object : Runnable {
            override fun run() {
                if (!expanded || islandView == null) {
                    activityRefreshRunnable = null
                    return
                }

                val needsRefresh = getVisibleActivities().any {
                    it.startedAt > 0L &&
                            it.type in setOf(
                        IslandEventContract.EVENT_CALLS,
                        IslandEventContract.EVENT_STOPWATCH,
                        IslandEventContract.EVENT_TIMER,
                        IslandEventContract.EVENT_MEDIA
                    )
                }

                if (needsRefresh && !replyOpen) renderActiveEvents()

                handler.postDelayed(this, 1000L)
            }
        }

        activityRefreshRunnable = runnable
        handler.postDelayed(runnable, 1000L)
    }

    private fun stopActivityUiTicker() {
        activityRefreshRunnable?.let(handler::removeCallbacks)
        activityRefreshRunnable = null
    }

    // ---------------------------------------------------------
    // DIMENSIONS & SPRING MOTION
    // ---------------------------------------------------------

    private fun loadIslandDimensions() {
        isNotchModeEnabled = prefs.getBoolean(
            IslandEventContract.KEY_NOTCH_MODE_ENABLED,
            false
        )

        if (isNotchModeEnabled && !expanded) {
            // Notch mode shares the Shape sliders (Width / Height) with the pill island, with notch-sized limits.
            compactWidth = prefs.getFloat("island_width", 205f).coerceIn(30f, 260f)
            compactHeight = prefs.getFloat("island_height", 30f).coerceIn(24f, 44f)

            islandRadius = prefs.getFloat(
                "island_radius",
                16f
            ).coerceIn(8f, 26f)
        } else {
            compactWidth = prefs.getFloat("island_width", 132f)
                .coerceIn(30f, 340f)

            compactHeight = prefs.getFloat("island_height", 36f)
                .coerceIn(30f, 190f)

            islandRadius = prefs.getFloat("island_radius", 32f)
                .coerceIn(10f, 80f)
        }

        updateExpandedDimensions()
    }

    private fun getPrimaryActivity(): IslandActivity? {
        val activities = getVisibleActivities()
        val selected = selectedActivityId

        return activities.firstOrNull { it.id == selected }
            ?: activities.firstOrNull()
    }

    private fun updateExpandedDimensions() {
        val bounds = window.getAvailableDisplayBounds()
        val screenWidthDp =
            bounds.width() / resources.displayMetrics.density

        expandedWidth = if (isNotchModeEnabled) {
            screenWidthDp.coerceAtLeast(compactWidth)
        } else {
            minOf(360f, screenWidthDp - 20f)
                .coerceAtLeast(compactWidth)
        }

        if (hyperStackMode()) {
            val heights = stackCardHeightsDp()
            expandedHeight = heights.sum() + stackGapDp * (heights.size - 1)
            return
        }

        val activity = getPrimaryActivity()

        val secondaryCount = if (SHOW_SECONDARY_CHIPS) {
            (getVisibleActivities().size - 1).coerceAtLeast(0) +
                    getVisibleEvents().size
        } else 0

        val legacyType = if (activity == null &&
            getVisibleEvents().firstOrNull()?.key == IslandEventContract.EVENT_NOTIFICATIONS
        ) IslandEventContract.EVENT_NOTIFICATIONS else null

        expandedHeight = IslandGeometry.expandedHeightDp(
            activity?.type ?: legacyType,
            secondaryCount > 0
        ) + notificationActionsExtraDp()
    }

    /** Extra card height for the Reply / Like row when the notification on screen has actions. */
    private fun notificationActionsExtraDp(): Float {
        val type = getPrimaryActivity()?.type ?: getVisibleEvents().firstOrNull()?.key
        if (type != IslandEventContract.EVENT_NOTIFICATIONS) return 0f
        return if (currentQueuedNotification()?.hasActions == true) NOTIFICATION_ACTIONS_EXTRA_DP else 0f
    }

    /** Re-measures the expanded card (the Reply / Like row changes its height) and resizes if open. */
    private fun refreshExpandedSize() {
        updateExpandedDimensions()
        if (!expanded) return
        val params = window.layoutParams ?: return
        if (abs(params.height - dp(getTargetHeight())) > dp(2)) {
            window.animateLayoutSpringTo(getTargetWidth(), getTargetHeight(), getTargetRadius())
        }
    }

    private fun geoOverride(field: String): Float? =
        IslandGeometry.override(
            prefs,
            getPrimaryActivity()?.type ?: getVisibleEvents().firstOrNull()?.key,
            field
        )

    private fun isBatteryCard(): Boolean {
        if (getPrimaryActivity() != null) return false
        val key = getVisibleEvents().firstOrNull()?.key
        return key == IslandEventContract.EVENT_CHARGING || key == IslandEventContract.EVENT_BATTERY
    }

    private fun getTargetWidth(): Float {
        if (expanded) {
            val maxW = window.getAvailableDisplayBounds().width() / resources.displayMetrics.density - 12f
            return (geoOverride(IslandGeometry.EW)?.coerceAtMost(maxW) ?: expandedWidth).coerceIn(120f, maxW)
        }
        // Lock island position + phone sideways: the compact island is a vertical bar.
        if (verticalBar()) return compactTargetHeight()
        return geoOverride(IslandGeometry.CW)
            ?: if (isBatteryCard() && !isNotchModeEnabled) maxOf(compactWidth, 190f) else compactWidth
    }

    private fun getTargetHeight(): Float =
        if (expanded) {
            val card = if (hyperStackMode()) {
                // HyperOS stack: every active activity is a card, so the island grows with them.
                val maxCard = window.getAvailableDisplayBounds().height() / resources.displayMetrics.density - 140f
                expandedHeight.coerceIn(80f, maxCard.coerceAtLeast(280f))
            } else (
                geoOverride(IslandGeometry.EH)?.plus(notificationActionsExtraDp()) ?: expandedHeight
            ).coerceIn(80f, 280f)
            // HyperOS: the pill stays on top, so the window also holds the pill band above the card.
            if (hyperCardMode()) card + hyperBandDp() else card
        } else if (verticalBar()) {
            compactTargetWidth()
        } else geoOverride(IslandGeometry.CH) ?: compactHeight

    // ---- HyperOS card layout (Island style > HyperOS): pill on top, card below it ----

    // Very tall compact islands (slider up to 190dp) keep the normal expanded shape.
    // Latched when the island expands: HyperOS stack only for 2+ open activities; a single one opens like iOS.
    private var hyperStack = false

    /** HyperOS style with 2+ active activities: the expanded island stacks all of them. */
    private fun hyperStackMode(): Boolean = hyperCardMode() && getVisibleActivities().size >= 2

    private val stackGapDp = 8f

    /** Each stacked card's height in dp (the Reply / Like row is added to a leading notification). */
    private fun stackCardHeightsDp(): List<Float> =
        stackedActivities().mapIndexed { i, a ->
            IslandGeometry.expandedHeightDp(a.type, false) + if (i == 0) notificationActionsExtraDp() else 0f
        }

    /** Primary first, then the rest by priority; at most 3 cards. */
    private fun stackedActivities(): List<IslandActivity> {
        val primary = getPrimaryActivity()
        return (listOfNotNull(primary) + getVisibleActivities().filter { it.id != primary?.id }).take(3)
    }

    private fun hyperCardMode(): Boolean =
        hyperStack && IslandStyle.isHyper(prefs) && !isNotchModeEnabled && !window.verticalBarActive() &&
            (geoOverride(IslandGeometry.CH) ?: compactHeight) <= 64f

    private fun compactTargetWidth(): Float =
        geoOverride(IslandGeometry.CW)
            ?: if (isBatteryCard() && !isNotchModeEnabled) maxOf(compactWidth, 190f) else compactWidth

    private fun compactTargetHeight(): Float =
        geoOverride(IslandGeometry.CH) ?: compactHeight

    /** Compact island drawn as a vertical bar (Lock island position on, phone sideways). */
    private fun verticalBar(): Boolean = !expanded && window.verticalBarActive()

    private fun compactTargetRadius(): Float =
        (geoOverride(IslandGeometry.CR) ?: islandRadius).coerceAtMost(compactTargetHeight() / 2f)

    /** Height above the card reserved for the pill plus a small gap. */
    private fun hyperBandDp(): Float = compactTargetHeight() + HYPER_GAP_DP

    /** Keeps the expanded content inside the card (below the pill band) in HyperOS style. */
    private fun applyHyperInset() {
        val scroll = expandedScroll ?: return
        val lp = scroll.layoutParams as? FrameLayout.LayoutParams ?: return
        val top = if (expanded && hyperCardMode()) dp(hyperBandDp()) else 0
        if (lp.topMargin != top) {
            lp.topMargin = top
            scroll.layoutParams = lp
        }
    }

    private fun getTargetRadius(): Float =
        if (expanded) geoOverride(IslandGeometry.ER) ?: IslandGeometry.expandedRadiusDp(islandRadius)
        // Compact island: soft rounded pill (42% of height), not a full capsule.
        else if (isNotchModeEnabled) islandRadius
        else {
            val h = getTargetHeight()
            // Same rule idle and active, so the corners never change shape when an activity starts.
            (geoOverride(IslandGeometry.CR) ?: islandRadius).coerceAtMost(h / 2f)
        }

    private fun updateIslandAppearance() {
        val view = islandView ?: return

        isCompactPressed = false
        window.scaleXSpring.target = 1f
        window.scaleYSpring.target = 1f
        view.background = createIslandBackground(window.radiusSpring.value)
        applyMultiAccent()
        applyHyperInset()

        window.animateLayoutSpringTo(getTargetWidth(), getTargetHeight(), getTargetRadius())
    }

        /** Hold the island: open the app that owns the main activity. */
    private fun openSourceApp(): Boolean {
        val pkg = getPrimaryActivity()?.sourcePackage.orEmpty()
        if (pkg.isBlank() || pkg == packageName) return false
        val launch = packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return try {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launch)
            islandView?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            if (expanded) setExpanded(false)
            true
        } catch (_: Exception) {
            false
        }
    }

    private var holdFired = false

    /** Set by the hold gesture so the next expand stacks every activity (HyperOS). */
    private var forceStack = false

    private val holdRunnable = Runnable {
        if (expanded) return@Runnable
        if (getPrimaryActivity()?.type == IslandEventContract.EVENT_UPDATE) {
            if (openOwnApp()) holdFired = true
            return@Runnable
        }
        val expandOnHold = prefs.getString(IslandGestures.KEY_EXPAND, IslandGestures.TAP) == IslandGestures.LONG
        if (expandOnHold) {
            // "Long tap" expand gesture: the hold opens the island (a plain tap does nothing).
            if (hasVisibleActivity()) {
                holdFired = true
                islandView?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                setExpanded(true)
            }
            return@Runnable
        }
        when (prefs.getString(IslandGestures.KEY_HOLD, IslandGestures.STACK)) {
            IslandGestures.OPEN_APP -> if (openSourceApp()) holdFired = true
            IslandGestures.STACK -> if (hasVisibleActivity()) {
                forceStack = true
                holdFired = true
                islandView?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                setExpanded(true)
            }
            else -> Unit
        }
    }

    /** Accent outline on the island while 2+ activities are running (collapsed only). */
    private fun applyMultiAccent() {
        val bg = islandView?.background as? NotchBackgroundDrawable ?: return
        val primary = getPrimaryActivity()
        val count = getVisibleActivities().size + getVisibleEvents().size
        if (true || expanded || count < 2 || primary == null) {
            bg.setAccent(0)
        } else {
            bg.setAccent((accentColorForType(primary.type) and 0x00FFFFFF) or 0xB3000000.toInt())
        }
        // HyperOS style: soft accent glow along the bottom of the expanded island.
        val hyper = com.diamantes_lab.dyna_notch.overlay.IslandStyle.isHyper(prefs) &&
            !com.diamantes_lab.dyna_notch.overlay.AnimationPrefs.reduce(prefs)
        bg.setGlow(if (hyper && expanded && primary != null) accentColorForType(primary.type) else 0)
    }

    private fun createIslandBackground(currentRadiusDp: Float = islandRadius): Drawable {
        val drawable = NotchBackgroundDrawable(
            isNotchMode = isNotchModeEnabled,
            currentRadiusDp = currentRadiusDp,
            isExpanded = expanded,
            density = resources.displayMetrics.density,
            fillColor = IslandColors.IOS_BLACK,
            borderColor = IslandColors.BORDER_SUBTLE
        )
        if (hyperCardMode()) {
            drawable.setHyperCard(
                dp(hyperBandDp()).toFloat(),
                dp(compactTargetWidth()).toFloat(),
                dp(compactTargetHeight()).toFloat(),
                compactTargetRadius()
            )
            if (hyperStackMode()) {
                val glowOn = !com.diamantes_lab.dyna_notch.overlay.AnimationPrefs.reduce(prefs)
                drawable.setHyperStack(
                    stackCardHeightsDp().toFloatArray(),
                    dp(stackGapDp).toFloat(),
                    if (glowOn) stackedActivities().map { accentColorForType(it.type) }.toIntArray() else null
                )
            }
        }
        return drawable
    }


    // ---------------------------------------------------------
    // EVENT RECEIVER
    // ---------------------------------------------------------

    private fun registerEventReceiver() {
        if (receiverRegistered) return

        val internalFilter = IntentFilter().apply {
            addAction(IslandEventContract.ACTION_EVENT_STATE)
            addAction(IslandEventContract.ACTION_ACTIVITY_UPDATE)
            addAction(IslandEventContract.ACTION_ACTIVITY_REMOVE)
            addAction(DynaNotchAccessibilityService.ACTION_SERVICE_STATE_CHANGED)
        }

        val systemPowerFilter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }

        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(
                    eventReceiver,
                    internalFilter,
                    Context.RECEIVER_NOT_EXPORTED
                )
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(eventReceiver, internalFilter)
            }

            registerReceiver(
                eventReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_USER_PRESENT)
                }
            )
            val sticky = registerReceiver(eventReceiver, systemPowerFilter)
            receiverRegistered = true

            if (sticky?.action == Intent.ACTION_BATTERY_CHANGED) {
                handleBatteryIntent(sticky)
            }
        } catch (exception: Exception) {
            exception.printStackTrace()
        }
    }

    private val eventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return

            when (intent.action) {
                IslandEventContract.ACTION_ACTIVITY_UPDATE ->
                    handleStructuredActivity(intent)

                IslandEventContract.ACTION_ACTIVITY_REMOVE ->
                    handleStructuredActivityRemoval(intent)

                IslandEventContract.ACTION_EVENT_STATE ->
                    handleLegacyEvent(intent)

                DynaNotchAccessibilityService.ACTION_SERVICE_STATE_CHANGED -> {
                    val connected = intent.getBooleanExtra(
                        DynaNotchAccessibilityService.EXTRA_SERVICE_CONNECTED,
                        false
                    )
                    if (!connected) stopSelf()
                }

                Intent.ACTION_POWER_CONNECTED ->
                    setEventActive(
                        IslandEventContract.EVENT_CHARGING,
                        true,
                        "Power connected"
                    )

                Intent.ACTION_POWER_DISCONNECTED ->
                    setEventActive(
                        IslandEventContract.EVENT_CHARGING,
                        false
                    )

                Intent.ACTION_BATTERY_CHANGED ->
                    handleBatteryIntent(intent)

                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_SCREEN_OFF,
                Intent.ACTION_USER_PRESENT ->
                    handleScreenSignal(intent.action.orEmpty())
            }
        }
    }

    // ---------------------------------------------------------
    // UNLOCK (padlock + visual-only Face ID scan)
    // ---------------------------------------------------------

    private val unlockHandler = Handler(Looper.getMainLooper())
    private val unlockClear = Runnable { removeUnlockActivity() }

    private fun postUnlockActivity(state: String, ttlMs: Long) {
        val now = System.currentTimeMillis()
        handleStructuredActivity(
            Intent(IslandEventContract.ACTION_ACTIVITY_UPDATE).apply {
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, UNLOCK_ID)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_TYPE, IslandEventContract.EVENT_UNLOCK)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_TITLE, "Unlock")
                putExtra(IslandEventContract.EXTRA_ACTIVITY_SUBTITLE, "")
                putExtra(IslandEventContract.EXTRA_ACTIVITY_DESCRIPTION, state)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_PROGRESS, 0f)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_INDETERMINATE, true)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_STARTED_AT, now)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_UPDATED_AT, now)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_PRIORITY, 99)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ONGOING, true)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_STATE, IslandEventContract.STATE_ACTIVE)
            }
        )
        unlockHandler.removeCallbacks(unlockClear)
        unlockHandler.postDelayed(unlockClear, ttlMs)
    }

    // ---------------------------------------------------------
    // UPDATE FOUND (island card: version, progress, Go to app / Download)
    // ---------------------------------------------------------

    private val updateHandler = Handler(Looper.getMainLooper())
    private val updateScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main
    )
    private val updateClear = Runnable { clearUpdateActivity() }
    private val updatePoll = object : Runnable {
        override fun run() {
            updateScope.launch { UpdateManager.checkAutomatically(applicationContext) }
            updateHandler.postDelayed(this, 60_000L)
        }
    }

    private fun startUpdateWatcher() {
        UpdateManager.loadCardStyle(applicationContext)
        UpdateManager.onUpdateFound = { info -> postUpdateActivity(info) }
        updateHandler.removeCallbacks(updatePoll)
        updateHandler.postDelayed(updatePoll, 15_000L)
    }

    private fun stopUpdateWatcher() {
        UpdateManager.onUpdateFound = null
        updateHandler.removeCallbacks(updatePoll)
        updateHandler.removeCallbacks(updateClear)
        updateScope.cancel()
    }

    private fun postUpdateActivity(info: UpdateInfo) {
        if (!isEventEnabled(IslandEventContract.EVENT_UPDATE)) return
        val now = System.currentTimeMillis()
        handleStructuredActivity(
            Intent(IslandEventContract.ACTION_ACTIVITY_UPDATE).apply {
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, UPDATE_ID)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_TYPE, IslandEventContract.EVENT_UPDATE)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_TITLE, "Update found")
                putExtra(IslandEventContract.EXTRA_ACTIVITY_SUBTITLE, "v${info.versionName}")
                putExtra(IslandEventContract.EXTRA_ACTIVITY_DESCRIPTION, "")
                putExtra(IslandEventContract.EXTRA_ACTIVITY_PROGRESS, 0f)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_INDETERMINATE, false)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_STARTED_AT, now)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_UPDATED_AT, now)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_PRIORITY, 97)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ONGOING, true)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_STATE, IslandEventContract.STATE_ACTIVE)
            }
        )
        updateHandler.removeCallbacks(updateClear)
        updateHandler.postDelayed(updateClear, 20_000L)
    }

    private fun clearUpdateActivity() {
        // Never remove the card while a download / install is running.
        if (UpdateManager.installing) {
            updateHandler.postDelayed(updateClear, 5_000L)
            return
        }
        handleStructuredActivityRemoval(
            Intent(IslandEventContract.ACTION_ACTIVITY_REMOVE).apply {
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, UPDATE_ID)
            }
        )
    }

    /** Hold on the collapsed island while an update card is on top: open Dyna-Notch itself. */
    private fun openOwnApp(): Boolean = try {
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        islandView?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        true
    } catch (_: Exception) {
        false
    }

    private fun removeUnlockActivity() {
        handleStructuredActivityRemoval(
            Intent(IslandEventContract.ACTION_ACTIVITY_REMOVE).apply {
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, UNLOCK_ID)
            }
        )
    }

    private fun handleScreenSignal(action: String) {
        if (!isEventEnabled(IslandEventContract.EVENT_UNLOCK)) return
        val scan = prefs.getBoolean(IslandEventContract.KEY_UNLOCK_SCAN, true)
        when (action) {
            Intent.ACTION_SCREEN_ON -> {
                // Always show on wake; the keyguard check is unreliable on some phones.
                postUnlockActivity(if (scan) UnlockState.SCAN else UnlockState.LOCKED, 3500L)
            }
            Intent.ACTION_USER_PRESENT ->
                postUnlockActivity(if (scan) UnlockState.UNLOCKED else UnlockState.OPEN, 2200L)
            Intent.ACTION_SCREEN_OFF -> {
                unlockHandler.removeCallbacks(unlockClear)
                removeUnlockActivity()
            }
        }
    }

    private fun handleLegacyEvent(intent: Intent) {
        val key = intent.getStringExtra(
            IslandEventContract.EXTRA_EVENT_KEY
        ) ?: return

        val active = intent.getBooleanExtra(
            IslandEventContract.EXTRA_EVENT_ACTIVE,
            false
        )

        val detail = intent.getStringExtra(
            IslandEventContract.EXTRA_EVENT_DETAIL
        ).orEmpty()

        // Notification previews are populated exclusively by structured
        // NotificationListenerService activity updates. The legacy event only
        // maintains the module's active-state indicator and must not create a
        // duplicate placeholder queue item.
        if (key == IslandEventContract.EVENT_NOTIFICATIONS && !active &&
            notificationQueue.isEmpty()
        ) {
            notificationIndex = 0
        }

        setEventActive(key, active, detail)

        // Structured notification updates already pop the island; the legacy count must not.
        if (key == IslandEventContract.EVENT_NOTIFICATIONS && !active) {
            cancelNotificationAutoCollapse()
            if (expanded) setExpanded(false)
        }
    }

    @Suppress("DEPRECATION")
    private fun getNotificationContentIntent(intent: Intent): PendingIntent? {
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(
                "dyna_notch_notification_content_intent",
                PendingIntent::class.java
            )
        } else {
            intent.getParcelableExtra(
                "dyna_notch_notification_content_intent"
            ) as? PendingIntent
        }
    }

    @Suppress("DEPRECATION")
    private fun getPendingIntentExtra(intent: Intent, name: String): PendingIntent? {
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(name, PendingIntent::class.java)
        } else {
            intent.getParcelableExtra(name) as? PendingIntent
        }
    }

    // ---------------------------------------------------------
    // STRUCTURED ACTIVITIES
    // ---------------------------------------------------------

    private fun handleStructuredActivity(intent: Intent) {
        val id = intent.getStringExtra(
            IslandEventContract.EXTRA_ACTIVITY_ID
        ) ?: return

        val type = intent.getStringExtra(
            IslandEventContract.EXTRA_ACTIVITY_TYPE
        ) ?: return

        val active = intent.getBooleanExtra(
            IslandEventContract.EXTRA_EVENT_ACTIVE,
            true
        )

        if (!active || !isEventEnabled(type)) {
            activeActivities.remove(id)
            if (type == IslandEventContract.EVENT_NOTIFICATIONS) {
                notificationQueue.removeAll { it.id == id }
                if (notificationIndex >= notificationQueue.size) {
                    notificationIndex = 0
                }
                if (notificationQueue.isEmpty()) {
                    cancelNotificationAutoCollapse()
                    if (expanded) setExpanded(false)
                }
            }

            if (selectedActivityId == id) {
                selectedActivityId = null
            }

            renderActiveEvents()
            updateAutomaticExpansion()
            return
        }

        val resolvedTitle = intent.getStringExtra(
            IslandEventContract.EXTRA_ACTIVITY_TITLE
        ).orEmpty().ifBlank { defaultTitle(type) }

        val resolvedSubtitle = intent.getStringExtra(
            IslandEventContract.EXTRA_ACTIVITY_SUBTITLE
        ).orEmpty()

        val resolvedDescription = intent.getStringExtra(
            IslandEventContract.EXTRA_ACTIVITY_DESCRIPTION
        ).orEmpty()

        val activity = IslandActivity(
            id = id,
            type = type,
            title = resolvedTitle,
            subtitle = resolvedSubtitle,
            description = resolvedDescription,
            progress = intent.getFloatExtra(
                IslandEventContract.EXTRA_ACTIVITY_PROGRESS,
                0f
            ).coerceIn(0f, 1f),
            indeterminate = intent.getBooleanExtra(
                IslandEventContract.EXTRA_ACTIVITY_INDETERMINATE,
                false
            ),
            artworkUri = intent.getStringExtra(
                IslandEventContract.EXTRA_ACTIVITY_ARTWORK_URI
            ),
            startedAt = intent.getLongExtra(
                IslandEventContract.EXTRA_ACTIVITY_STARTED_AT,
                0L
            ),
            updatedAt = intent.getLongExtra(
                IslandEventContract.EXTRA_ACTIVITY_UPDATED_AT,
                System.currentTimeMillis()
            ),
            priority = intent.getIntExtra(
                IslandEventContract.EXTRA_ACTIVITY_PRIORITY,
                0
            ),
            ongoing = intent.getBooleanExtra(
                IslandEventContract.EXTRA_ACTIVITY_ONGOING,
                true
            ),
            state = intent.getStringExtra(
                IslandEventContract.EXTRA_ACTIVITY_STATE
            ) ?: IslandEventContract.STATE_ACTIVE,
            sourcePackage = intent.getStringExtra(
                IslandEventContract.EXTRA_ACTIVITY_PACKAGE
            ).orEmpty().ifBlank {
                intent.getStringExtra("dyna_notch_notification_package").orEmpty()
            },
            durationMs = intent.getLongExtra(
                IslandEventContract.EXTRA_ACTIVITY_DURATION_MS,
                0L
            )
        )

        val isNewActivity = !activeActivities.containsKey(id)
        activeActivities[id] = activity
        if (isNewActivity && (type == IslandEventContract.EVENT_CALLS || type == IslandEventContract.EVENT_NOTIFICATIONS)) {
            shakeIsland()
        }

        if (type == IslandEventContract.EVENT_NOTIFICATIONS) {
            syncNotificationQueue(
                title = activity.title,
                contextLabel = activity.subtitle.ifBlank { "Notification" },
                body = activity.description.ifBlank { activity.subtitle },
                scale = getEventSize(type),
                id = id,
                packageName = intent.getStringExtra("dyna_notch_notification_package").orEmpty(),
                contentIntent = getNotificationContentIntent(intent),
                replyIntent = getPendingIntentExtra(intent, "dyna_notch_notification_reply_intent"),
                replyKey = intent.getStringExtra("dyna_notch_notification_reply_key").orEmpty(),
                replyLabel = intent.getStringExtra("dyna_notch_notification_reply_label").orEmpty(),
                likeIntent = getPendingIntentExtra(intent, "dyna_notch_notification_like_intent"),
                likeLabel = intent.getStringExtra("dyna_notch_notification_like_label").orEmpty(),
                updateActions = true
            )
            // A new notification takes the island over (even with music / calls / etc. running),
            // then the previous activity comes back when it auto-collapses.
            val current = selectedActivityId
            if (current == null || activeActivities[current]?.type != IslandEventContract.EVENT_NOTIFICATIONS) {
                notificationPrevSelected = current
            }
            selectedActivityId = id
            showNotificationAutomatically()
        }

        renderActiveEvents()
        updateAutomaticExpansion()
    }

    private var notificationPrevSelected: String? = null

    /** Short sideways wiggle to draw attention (calls, new notifications). */
    private fun shakeIsland() {
        if (!com.diamantes_lab.dyna_notch.overlay.AnimationPrefs.shake(prefs)) return
        val v = islandView ?: return
        val d = resources.displayMetrics.density
        android.animation.ObjectAnimator.ofFloat(
            v, android.view.View.TRANSLATION_X, 0f, -6f * d, 6f * d, -4f * d, 4f * d, -2f * d, 0f
        ).apply { duration = 420L }.start()
    }

    /** Brief blur that clears as the island content changes (Android 12+, optional). */
    private var lastBlurId: String? = null

    private fun blurPulse() {
        val sel = selectedActivityId
        if (sel == lastBlurId) return
        lastBlurId = sel
        if (!com.diamantes_lab.dyna_notch.overlay.AnimationPrefs.blur(prefs)) return
        if (android.os.Build.VERSION.SDK_INT < 31) return
        val v = islandView ?: return
        android.animation.ValueAnimator.ofFloat(10f, 0f).apply {
            duration = 260L
            addUpdateListener {
                val r = it.animatedValue as Float
                v.setRenderEffect(
                    if (r <= 0.5f) null
                    else android.graphics.RenderEffect.createBlurEffect(r, r, android.graphics.Shader.TileMode.CLAMP)
                )
            }
            start()
        }
    }

    private fun restoreAfterNotification() {
        val sel = selectedActivityId
        if (sel != null && activeActivities[sel]?.type == IslandEventContract.EVENT_NOTIFICATIONS) {
            val prev = notificationPrevSelected
            selectedActivityId = prev?.takeIf { activeActivities.containsKey(it) }
            notificationPrevSelected = null
        }
    }

    // ---- "Read" tracking: open a notification card, close the island, and it leaves the island ----

    /** A notification card was drawn while the island was expanded. */
    private var notificationCardShown = false

    /** The person opened this expansion themselves (not the automatic pop-up for a new notification). */
    private var expandedByUser = false

    /** The person touched the card (next, like, reply, open) or closed the island themselves. */
    private var notificationTouched = false

    /** Set only while the new-notification pop-up is opening / its own timer is closing the island. */
    private var autoPopExpanding = false
    private var notificationTimerClosing = false

    /**
     * Called as the island collapses. A notification card that was opened (or touched) and then closed
     * is read: it, and anything skipped with the next button before it, leave the island and the next
     * unread one takes its place. The system notification itself is left alone. True when something went.
     * An automatic pop-up that just times out is not read and stays on the island.
     */
    private fun consumeReadNotifications(): Boolean {
        val shown = notificationCardShown
        val read = shown && (notificationTouched || (expandedByUser && !notificationTimerClosing))
        notificationCardShown = false
        notificationTouched = false
        if (!read || notificationQueue.isEmpty()) return false

        cancelNotificationAutoCollapse()
        val readCount = if (notificationIndex >= notificationQueue.size) {
            notificationQueue.size
        } else {
            notificationIndex + 1
        }
        val readIds = notificationQueue.take(readCount).map { it.id }.toSet()
        notificationQueue.removeAll { it.id in readIds }
        notificationIndex = 0
        readIds.forEach { activeActivities.remove(it) }

        val nextId = notificationQueue.firstOrNull()?.id?.takeIf { activeActivities.containsKey(it) }
        if (notificationQueue.isEmpty()) {
            activeEvents.remove(IslandEventContract.EVENT_NOTIFICATIONS)
            eventDetails.remove(IslandEventContract.EVENT_NOTIFICATIONS)
        }

        // The island was on the card that just went: move to the next unread one, or hand back to
        // whatever was running before the notifications came in.
        val sel = selectedActivityId
        val wasOnRead = sel == null || sel in readIds
        if (nextId != null) {
            if (wasOnRead) selectedActivityId = nextId
        } else {
            if (wasOnRead) {
                selectedActivityId = notificationPrevSelected?.takeIf { activeActivities.containsKey(it) }
            }
            notificationPrevSelected = null
        }
        return true
    }

    private fun handleStructuredActivityRemoval(intent: Intent) {
        val id = intent.getStringExtra(
            IslandEventContract.EXTRA_ACTIVITY_ID
        ) ?: return

        val removed = activeActivities.remove(id)
        if (removed?.type == IslandEventContract.EVENT_NOTIFICATIONS) {
            notificationQueue.removeAll { it.id == id }
            if (notificationIndex >= notificationQueue.size) {
                notificationIndex = 0
            }
            if (notificationQueue.isEmpty()) {
                cancelNotificationAutoCollapse()
                if (expanded) setExpanded(false)
            }
        }

        if (selectedActivityId == id) {
            selectedActivityId = null
        }

        renderActiveEvents()
        updateAutomaticExpansion()
    }

    private fun defaultTitle(type: String): String =
        ActivityModuleRegistry.getModule(type)?.title
            ?: type.replace('_', ' ').replaceFirstChar { it.uppercase() }

    private fun getActivitySymbol(type: String): String =
        ActivityModuleRegistry.getSymbol(type)

    // ---------------------------------------------------------
    // ACTIVITY PREFERENCES
    // ---------------------------------------------------------

    private fun isEventEnabled(key: String): Boolean =
        ActivityModuleRegistry.isEnabled(prefs, key)

    private fun getEventSize(key: String): Float =
        ActivityModuleRegistry.getSize(prefs, key)

    private fun removeDisabledEvents() {
        eventDisplays.forEach {
            if (!isEventEnabled(it.key)) {
                activeEvents.remove(it.key)
                eventDetails.remove(it.key)
            }
        }

        val disabled = activeActivities.values
            .filter { !isEventEnabled(it.type) }
            .map { it.id }

        disabled.forEach {
            activeActivities.remove(it)
            if (selectedActivityId == it) selectedActivityId = null
        }
    }

    // ---------------------------------------------------------
    // AUDIO DEVICE DETECTION
    // ---------------------------------------------------------

    private fun registerAudioCallback() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return

        val manager = getSystemService(AUDIO_SERVICE) as AudioManager

        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(
                addedDevices: Array<out AudioDeviceInfo>
            ) {
                updateAudioState()
            }

            override fun onAudioDevicesRemoved(
                removedDevices: Array<out AudioDeviceInfo>
            ) {
                updateAudioState()
            }
        }

        try {
            manager.registerAudioDeviceCallback(callback, handler)
            audioDeviceCallback = callback
            audioCallbackRegistered = true
            updateAudioState()
        } catch (exception: Exception) {
            exception.printStackTrace()
        }
    }

    private val audioTypes: Set<Int> by lazy {
        val base = mutableSetOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE
        )
        if (Build.VERSION.SDK_INT >= 31) {
            base += AudioDeviceInfo.TYPE_BLE_HEADSET
            base += AudioDeviceInfo.TYPE_BLE_SPEAKER
            base += AudioDeviceInfo.TYPE_HEARING_AID
        }
        base
    }

    private var btAclName: String? = null

    private fun updateAudioState() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return

        val manager = getSystemService(AUDIO_SERVICE) as AudioManager

        val device = try {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .firstOrNull { it.type in audioTypes }
        } catch (_: Exception) {
            null
        }

        val isBluetooth = device != null && (
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        (Build.VERSION.SDK_INT >= 31 && (
                                device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                                        device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)))

        val name: String? = when {
            device != null -> device.productName?.toString()
                ?.takeIf { it.isNotBlank() }
                ?: if (isBluetooth) "Bluetooth audio" else "Headphones"
            btAclName != null -> btAclName
            else -> null
        }

        setEventActive(
            IslandEventContract.EVENT_AUDIO,
            name != null,
            name.orEmpty()
        )
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    btAclName = try {
                        @Suppress("DEPRECATION")
                        val d = intent.getParcelableExtra<android.bluetooth.BluetoothDevice>(
                            android.bluetooth.BluetoothDevice.EXTRA_DEVICE
                        )
                        d?.name
                    } catch (_: SecurityException) {
                        null
                    } ?: "Bluetooth device"
                    updateAudioState()
                    handler.postDelayed({ updateAudioState() }, 1500L)
                }

                android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    btAclName = null
                    updateAudioState()
                    handler.postDelayed({ updateAudioState() }, 800L)
                }
            }
        }
    }

    private fun registerBluetoothReceiver() {
        try {
            registerReceiver(
                bluetoothReceiver,
                IntentFilter().apply {
                    addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED)
                    addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED)
                }
            )
        } catch (exception: Exception) {
            exception.printStackTrace()
        }
    }

    // ---------------------------------------------------------
    // BATTERY
    // ---------------------------------------------------------

    private fun refreshBatteryState() {
        try {
            val intent = registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            ) ?: return

            handleBatteryIntent(intent)
        } catch (_: Exception) {
        }
    }

    private fun handleBatteryIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)

        val charging =
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

        batteryPercentage =
            if (level >= 0 && scale > 0) level * 100 / scale else -1
        BatteryState.percent = batteryPercentage
        BatteryState.charging = charging

        setEventActive(
            IslandEventContract.EVENT_CHARGING,
            charging,
            if (charging) "Power connected" else ""
        )

        setEventActive(
            IslandEventContract.EVENT_BATTERY,
            batteryPercentage in 0..15 && !charging,
            if (batteryPercentage >= 0) {
                "$batteryPercentage% battery"
            } else ""
        )

        // Keep the percentage on screen current while a battery card is showing.
        if (islandView != null && getPrimaryActivity() == null) {
            val key = getVisibleEvents().firstOrNull()?.key
            if (key == IslandEventContract.EVENT_CHARGING || key == IslandEventContract.EVENT_BATTERY) {
                if (expanded) renderExpandedContent() else renderCompactActivity()
            }
        }
    }

    // ---------------------------------------------------------
    // LEGACY EVENTS
    // ---------------------------------------------------------

    private fun restorePersistedEvents() {
        eventDisplays.forEach { event ->
            val active = prefs.getBoolean(
                "event_state_${event.key}",
                false
            )

            val detail = prefs.getString(
                "event_detail_${event.key}",
                ""
            ).orEmpty()

            if (active) setEventActive(event.key, true, detail)
        }
    }

    private fun setEventActive(
        key: String,
        active: Boolean,
        detail: String = ""
    ) {
        if (eventDisplays.none { it.key == key }) return

        if (!isEventEnabled(key)) {
            activeEvents.remove(key)
            eventDetails.remove(key)
            renderActiveEvents()
            updateAutomaticExpansion()
            return
        }

        if (active) {
            activeEvents.add(key)
            if (detail.isNotBlank()) eventDetails[key] = detail
        } else {
            activeEvents.remove(key)
            eventDetails.remove(key)
        }

        renderActiveEvents()
        updateAutomaticExpansion()
    }

    // ---------------------------------------------------------
    // ACTIVITY COLLECTION
    // ---------------------------------------------------------

    private fun getVisibleActivities(): List<IslandActivity> =
        activeActivities.values
            .filter { isEventEnabled(it.type) }
            .sortedWith(
                compareByDescending<IslandActivity> {
                    it.id == selectedActivityId
                }.thenByDescending { it.priority }
                    .thenByDescending { it.updatedAt }
            )

    private fun getVisibleEvents(): List<IslandEventDisplay> =
        eventDisplays.filter { event ->
            val structured = activeActivities.values.any {
                it.type == event.key
            }

            // The legacy "N notification(s)" indicator must never render a placeholder card;
            // real notification cards come only from structured activities.
            event.key != IslandEventContract.EVENT_NOTIFICATIONS &&
                    event.key in activeEvents &&
                    isEventEnabled(event.key) &&
                    !structured
        }

    private fun hasVisibleActivity(): Boolean =
        getVisibleActivities().isNotEmpty() ||
                getVisibleEvents().isNotEmpty()

    // ---------------------------------------------------------
    // VISUAL HELPERS (iOS ISLAND & NOTCH)
    // ---------------------------------------------------------



    // ---------------------------------------------------------
    // COMPACT PILL / NOTCH (FLANKED LEADING / TRAILING)
    // ---------------------------------------------------------

    /**
     * HyperOS card open: the compact content is held inside the pill band at the top of the window.
     * Every other time it fills the window as before.
     */
    private fun pinCompactToPill() {
        val compact = compactLayout ?: return
        val lp = compact.layoutParams as? FrameLayout.LayoutParams ?: return
        val pinned = expanded && hyperCardMode()
        val w = if (pinned) dp(compactTargetWidth()) else FrameLayout.LayoutParams.MATCH_PARENT
        val h = if (pinned) dp(compactTargetHeight()) else FrameLayout.LayoutParams.MATCH_PARENT
        val g = if (pinned) Gravity.TOP or Gravity.CENTER_HORIZONTAL
        else FrameLayout.LayoutParams.UNSPECIFIED_GRAVITY
        if (lp.width != w || lp.height != h || lp.gravity != g) {
            lp.width = w
            lp.height = h
            lp.gravity = g
            compact.layoutParams = lp
        }
    }

    private fun renderCompactActivity() {
        blurPulse()
        val container = compactLayout ?: return

        container.removeAllViews()
        pinCompactToPill()

        if (expanded) {
            if (!hyperCardMode()) {
                container.visibility = View.GONE
                return
            }
            // HyperOS card: the pill stays on top with its live content while the card is open.
            container.animate().cancel()
            container.alpha = 1f
            container.scaleX = 1f
            container.scaleY = 1f
            container.visibility = View.VISIBLE
        }

        val activity = getPrimaryActivity()
        val legacy = if (activity == null) {
            getVisibleEvents().firstOrNull()
        } else null

        // A different activity taking over the pill pops in instead of swapping instantly.
        val compactKey = activity?.id ?: legacy?.key
        if (compactKey != null && lastCompactKey != null && compactKey != lastCompactKey) {
            IslandMotion.enter(container, delayMs = 0L, durationMs = 220L, fromScale = 0.86f)
        }
        lastCompactKey = compactKey

        IslandRenderer.renderCompact(
            this,
            container,
            CompactModel(
                activity = activity,
                legacyType = legacy?.key,
                legacySymbol = legacy?.symbol,
                scale = activity?.let { getEventSize(it.type) } ?: 1f,
                totalCount = getVisibleActivities().size + getVisibleEvents().size,
                notchMode = isNotchModeEnabled,
                widthDp = if (verticalBar()) compactTargetHeight() else compactTargetWidth(),
                heightDp = if (verticalBar()) compactTargetWidth() else compactTargetHeight(),
                notificationCount = (notificationQueue.size - notificationIndex).coerceAtLeast(0),
                notificationPackage = currentQueuedNotification()?.packageName.orEmpty()
            )
        )

        // Compact size depends on the active activity (battery width, per-activity
        // geometry). Re-target it whenever the pill changes, including back to idle,
        // then once more after the collapse/expand animation has settled.
        window.animateLayoutSpringTo(getTargetWidth(), getTargetHeight(), getTargetRadius())
        applyMultiAccent()
        scheduleSizeResync()
    }

    private val sizeResync = Runnable {
        if (!expanded && islandView != null) {
            val tw = getTargetWidth()
            val th = getTargetHeight()
            val tr = getTargetRadius()
            val params = window.layoutParams
            // If the window is still not at the size the current state wants, jump to it.
            if (params != null &&
                (abs(params.width - dp(tw)) > dp(3) || abs(params.height - dp(th)) > dp(3))
            ) {
                window.snapSizeTo(tw, th, tr)
            }
            updateIslandAppearance()
        }
    }

    private fun scheduleSizeResync() {
        handler.removeCallbacks(sizeResync)
        handler.postDelayed(sizeResync, 450L)
        handler.postDelayed(sizeResync, 1000L)
    }

    // ---------------------------------------------------------
    // EXPANDED LIVE ACTIVITY LAYOUTS (iOS STYLE)
    // ---------------------------------------------------------

    private fun createDismissOrClearAllButton(): TextView {
        val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
        var longPressTriggered = false
        var downX = 0f
        var downY = 0f
        var dragged = false
        lateinit var dismissButton: TextView

        val longPressRunnable = Runnable {
            longPressTriggered = true
            try {
                dismissButton.performHapticFeedback(
                    HapticFeedbackConstants.LONG_PRESS
                )
            } catch (_: Exception) {
            }
            clearAllQueuedNotifications()
        }

        dismissButton = createText("✕", 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(0xFF2C2C2E.toInt(), 50f)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))

            setOnTouchListener { touchedView, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        longPressTriggered = false
                        dragged = false
                        downX = event.rawX
                        downY = event.rawY
                        // A held finger drifts a little: the card (scroll view) must not steal the touch.
                        touchedView.parent?.requestDisallowInterceptTouchEvent(true)
                        handler.postDelayed(longPressRunnable, longPressTimeout)
                        true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val slop = dp(24).toFloat()
                        if (!longPressTriggered &&
                            (abs(event.rawX - downX) > slop || abs(event.rawY - downY) > slop)
                        ) {
                            dragged = true
                            handler.removeCallbacks(longPressRunnable)
                        }
                        true
                    }

                    MotionEvent.ACTION_UP -> {
                        handler.removeCallbacks(longPressRunnable)
                        if (!longPressTriggered && !dragged) {
                            try {
                                touchedView.performHapticFeedback(
                                    HapticFeedbackConstants.KEYBOARD_TAP
                                )
                            } catch (_: Exception) {
                            }
                            advanceNotificationQueue()
                        }
                        true
                    }

                    MotionEvent.ACTION_CANCEL -> {
                        handler.removeCallbacks(longPressRunnable)
                        true
                    }

                    else -> false
                }
            }
        }

        return dismissButton
    }

    private fun renderNotificationActivity(
        parent: LinearLayout,
        titleText: String,
        contextText: String,
        bodyText: String,
        scale: Float,
        activityId: String = "notif_default"
    ) {
        val state = buildNotificationState(titleText, contextText, bodyText, scale, activityId)
        renderNotificationCard(parent, state, isNotchModeEnabled)
    }

    /** Syncs the queue and describes the current card; drawing lives in the shared renderer. */
    private fun buildNotificationState(
        titleText: String,
        contextText: String,
        bodyText: String,
        scale: Float,
        activityId: String
    ): NotificationCardState {
        syncNotificationQueue(
            title = titleText,
            contextLabel = contextText,
            body = bodyText,
            scale = scale,
            id = activityId
        )

        val current = currentQueuedNotification()
        if (expanded) notificationCardShown = true

        val appIcon = current?.packageName?.takeIf { it.isNotBlank() }?.let { packageId ->
            try {
                packageManager.getApplicationIcon(packageId)
            } catch (_: Exception) {
                null
            }
        }

        val remaining = notificationQueue.size - notificationIndex
        val pendingIntent = current?.contentIntent
        val replyItem = current?.takeIf { it.canReply }
        val likeItem = current?.takeIf { it.likeIntent != null }

        return NotificationCardState(
            appIcon = appIcon,
            title = current?.title ?: "All caught up",
            queueStatus = if (current != null) {
                "${current.contextLabel} • $remaining left"
            } else {
                "All read • Hold ✕ to clear"
            },
            body = current?.body.orEmpty(),
            scale = current?.scale ?: scale,
            hasCurrent = current != null,
            dismissButton = { createDismissOrClearAllButton() },
            onOpen = pendingIntent?.let { intent ->
                {
                    notificationTouched = true
                    try {
                        intent.send()
                    } catch (exception: PendingIntent.CanceledException) {
                        android.util.Log.w("DynaNotch", "Notification launch action expired", exception)
                    } catch (exception: Exception) {
                        android.util.Log.w("DynaNotch", "Unable to open notification", exception)
                    }
                }
            },
            onReplay = {
                if (notificationQueue.isNotEmpty()) {
                    notificationIndex = 0
                    refreshExpandedSize()
                    renderExpandedContent()
                }
            },
            replyLabel = replyItem?.replyLabel?.ifBlank { "Reply" }.orEmpty(),
            likeLabel = likeItem?.likeLabel?.ifBlank { "Like" }.orEmpty(),
            onLike = likeItem?.let { _ -> { likeCurrentNotification() } },
            replyOpen = replyItem != null && replyOpen && replyOpenId == replyItem.id,
            replyDraft = replyDraft,
            onReplyOpen = replyItem?.let { _ -> { openReply() } },
            onReplyCancel = { closeReplyAndResume() },
            onReplyDraft = { text ->
                replyDraft = text
                scheduleReplyIdle()
            },
            onReplySend = { text -> sendReplyFromCard(text) }
        )
    }

    // ---------------------------------------------------------
    // NOTIFICATION REPLY / QUICK ACTION (Reply + Like on the card)
    // ---------------------------------------------------------

    private var replyOpen = false
    private var replyOpenId: String? = null
    private var replyDraft = ""
    private val replyIdleRunnable = Runnable { closeReplyAndResume() }

    private fun scheduleReplyIdle() {
        handler.removeCallbacks(replyIdleRunnable)
        handler.postDelayed(replyIdleRunnable, REPLY_IDLE_MS)
    }

    /** Swaps the Reply / Like buttons for the reply box and lets the island take the keyboard. */
    private fun openReply() {
        val item = currentQueuedNotification() ?: return
        if (!item.canReply) return
        notificationTouched = true
        if (replyOpenId != item.id) replyDraft = ""

        replyOpen = true
        replyOpenId = item.id

        // Hold every auto-collapse while the person is typing.
        handler.removeCallbacks(autoCollapseRunnable)
        cancelNotificationAutoCollapse()
        scheduleReplyIdle()

        window.setKeyboardFocusable(true)
        renderExpandedContent()
    }

    /** Leaves reply mode: gives the keyboard / focus back to the app underneath. No re-render. */
    private fun endReplyMode(keepDraft: Boolean = false) {
        handler.removeCallbacks(replyIdleRunnable)
        if (!keepDraft) replyDraft = ""
        if (!replyOpen) return

        replyOpen = false
        // Keeps the owner of a kept draft, so reopening the same notification restores its text.
        if (!keepDraft) replyOpenId = null
        try {
            val token = islandView?.windowToken
            if (token != null) {
                (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                    ?.hideSoftInputFromWindow(token, 0)
            }
        } catch (_: Exception) {
        }
        window.setKeyboardFocusable(false)
    }

    /** Back / idle: closes the reply box, keeps the text, and the island shrinks as usual later. */
    private fun closeReplyAndResume() {
        if (!replyOpen) return
        endReplyMode(keepDraft = true)
        renderExpandedContent()
        scheduleAutoCollapse()
    }

    private fun sendReplyFromCard(text: String) {
        val item = currentQueuedNotification()
        if (item == null || !sendNotificationReply(item, text)) {
            Toast.makeText(this, "Couldn't send reply", Toast.LENGTH_SHORT).show()
            return
        }
        endReplyMode()
        // Same hand-back as the normal auto-collapse: the previous activity returns.
        cancelNotificationAutoCollapse()
        restoreAfterNotification()
        setExpanded(false)
        renderActiveEvents()
    }

    private fun sendNotificationReply(item: QueuedNotificationItem, text: String): Boolean {
        val pending = item.replyIntent ?: return false
        if (item.replyKey.isBlank()) return false
        return try {
            val remoteInput = android.app.RemoteInput.Builder(item.replyKey).build()
            val results = Bundle().apply { putCharSequence(item.replyKey, text) }
            val fillIn = Intent()
            android.app.RemoteInput.addResultsToIntent(arrayOf(remoteInput), fillIn, results)
            if (Build.VERSION.SDK_INT >= 28) {
                android.app.RemoteInput.setResultsSource(
                    fillIn,
                    android.app.RemoteInput.SOURCE_FREE_FORM_INPUT
                )
            }
            pending.send(this, 0, fillIn)
            true
        } catch (exception: PendingIntent.CanceledException) {
            android.util.Log.w("DynaNotch", "Reply action expired", exception)
            false
        } catch (exception: Exception) {
            android.util.Log.w("DynaNotch", "Unable to send reply", exception)
            false
        }
    }

    /** Fires the notification's quick action (Like / Mark as read ...). True when it went out. */
    private fun likeCurrentNotification(): Boolean {
        val pending = currentQueuedNotification()?.likeIntent ?: return false
        notificationTouched = true
        return try {
            pending.send()
            true
        } catch (exception: PendingIntent.CanceledException) {
            android.util.Log.w("DynaNotch", "Quick action expired", exception)
            Toast.makeText(this, "That action has expired", Toast.LENGTH_SHORT).show()
            false
        } catch (exception: Exception) {
            android.util.Log.w("DynaNotch", "Unable to run quick action", exception)
            false
        }
    }

    /** Behaviour handed to the shared renderers (media transport + notification queue). */
    private val overlayHost = object : IslandHost {
        override val notchMode: Boolean get() = isNotchModeEnabled

        override fun onMediaTransport(action: String, activity: IslandActivity) {
            handleMediaTransportAction(action, activity)
        }

        override fun onMediaSeek(fraction: Float, activity: IslandActivity) {
            handleMediaSeek(fraction, activity)
        }

        override fun onInteraction(active: Boolean) {
            notificationTouched = true
            if (active) {
                handler.removeCallbacks(autoCollapseRunnable)
                cancelNotificationAutoCollapse()
            } else {
                scheduleAutoCollapse()
            }
        }

        override fun notificationState(
            activity: IslandActivity,
            scale: Float
        ): NotificationCardState = buildNotificationState(
            titleText = activity.title,
            contextText = activity.subtitle.ifBlank { "Notification" },
            bodyText = activity.description.ifBlank { activity.subtitle },
            scale = scale,
            activityId = activity.id
        )
    }






    // ---------------------------------------------------------
    // SECONDARY ACTIVITIES
    // ---------------------------------------------------------

    private fun selectActivity(id: String) {
        if (activeActivities[id] == null) return

        selectedActivityId = id
        updateExpandedDimensions()
        renderActiveEvents()
        window.animateLayoutSpringTo(getTargetWidth(), getTargetHeight(), getTargetRadius())

        try {
            islandView?.performHapticFeedback(
                HapticFeedbackConstants.KEYBOARD_TAP
            )
        } catch (_: Exception) {
        }
    }

    private fun createActivityChip(
        symbol: String,
        title: String,
        onClick: (() -> Unit)? = null
    ): View {
        val chip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(IslandColors.SURFACE, 50f)
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }

        chip.addView(createText(symbol, 11f, Color.WHITE, true))

        val label = createText(title, 9.5f, 0xFFE5E5EA.toInt(), true)
        setTextAppearance(label)

        chip.addView(
            label,
            LinearLayout.LayoutParams(0, -2, 1f).apply {
                leftMargin = dp(5)
            }
        )

        if (onClick != null) {
            chip.isClickable = true
            chip.isFocusable = true
            chip.setOnClickListener { onClick() }
        }

        return chip
    }

    private fun renderSecondaryActivities(
        parent: LinearLayout,
        primary: IslandActivity?
    ) {
        if (!SHOW_SECONDARY_CHIPS) return

        val secondary = getVisibleActivities()
            .filter { it.id != primary?.id }
            .take(MAX_SECONDARY_ACTIVITIES)

        val legacy = getVisibleEvents()

        if (secondary.isEmpty() && legacy.isEmpty()) return

        parent.addView(
            View(this).apply { setBackgroundColor(IslandColors.DIVIDER) },
            LinearLayout.LayoutParams(-1, dp(1)).apply {
                topMargin = dp(10)
                bottomMargin = dp(8)
            }
        )

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val items = mutableListOf<View>()

        secondary.forEach { activity ->
            val label = activity.title.ifBlank { defaultTitle(activity.type) }
            items.add(
                createActivityChip(getActivitySymbol(activity.type), label) {
                    selectActivity(activity.id)
                }
            )
        }

        legacy.forEach { event ->
            items.add(createActivityChip(event.symbol, event.title))
        }

        items.take(4).forEachIndexed { index, chip ->
            if (index > 0) addSpace(row, 7)
            row.addView(chip, LinearLayout.LayoutParams(0, dp(28), 1f))
        }

        parent.addView(row)
    }

    // ---------------------------------------------------------
    // EXPANDED CONTENT
    // ---------------------------------------------------------

    private fun renderExpandedContent() {
        val container = contentLayout ?: return

        container.removeAllViews()

        if (hyperStackMode()) {
            val heights = stackCardHeightsDp()
            stackedActivities().forEachIndexed { index, act ->
                if (index > 0) {
                    container.addView(View(this), LinearLayout.LayoutParams(-1, dp(stackGapDp)))
                }
                val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                IslandRenderer.renderExpanded(this, card, act, getEventSize(act.type), overlayHost)
                container.addView(card, LinearLayout.LayoutParams(-1, dp(heights[index])))
            }
            return
        }

        val primary = getPrimaryActivity()

        if (primary == null) {
            val legacy = getVisibleEvents().firstOrNull()

            if (legacy != null) {
                val detailText = eventDetails[legacy.key].orEmpty()
                if (legacy.key == IslandEventContract.EVENT_NOTIFICATIONS) {
                    renderNotificationActivity(
                        parent = container,
                        titleText = legacy.title,
                        contextText = "Notification",
                        bodyText = detailText,
                        scale = getEventSize(legacy.key),
                        activityId = "legacy_${legacy.key}"
                    )
                } else if (
                    legacy.key == IslandEventContract.EVENT_CHARGING ||
                    legacy.key == IslandEventContract.EVENT_BATTERY
                ) {
                    renderBatteryExpanded(container, legacy.key)
                } else if (legacy.key == IslandEventContract.EVENT_AUDIO) {
                    renderAudioDevice(container, detailText.ifBlank { "Audio device" }, "Connected")
                } else {
                    container.setPadding(dp(16), dp(14), dp(16), dp(14))
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }

                    val icon = createText(legacy.symbol, 20f, Color.WHITE, true).apply {
                        gravity = Gravity.CENTER
                        background = rounded(IslandColors.SURFACE_ELEVATED, 14f)
                    }
                    row.addView(icon, LinearLayout.LayoutParams(dp(46), dp(46)))

                    val textCol = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    textCol.addView(createText(legacy.title, 14.5f, Color.WHITE, true))
                    if (detailText.isNotBlank()) {
                        textCol.addView(
                            createText(detailText, 11.5f, IslandColors.TEXT_SECONDARY),
                            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) }
                        )
                    }

                    row.addView(
                        textCol,
                        LinearLayout.LayoutParams(0, -2, 1f).apply {
                            leftMargin = dp(12)
                        }
                    )

                    container.addView(row)
                }
                addSecondaryLegacyOnly(container, legacy)
            } else {
                container.setPadding(dp(16), dp(14), dp(16), dp(14))
                container.addView(
                    createText("No active activities", 12f, IslandColors.TEXT_SECONDARY)
                )
            }

            return
        }

        IslandRenderer.renderExpanded(
            this,
            container,
            primary,
            getEventSize(primary.type),
            overlayHost
        )

        renderSecondaryActivities(container, primary)
    }

    private fun addSecondaryLegacyOnly(
        parent: LinearLayout,
        primary: IslandEventDisplay
    ) {
        if (!SHOW_SECONDARY_CHIPS) return

        val others = getVisibleEvents().filter { it.key != primary.key }
        if (others.isEmpty()) return

        parent.addView(
            View(this).apply { setBackgroundColor(IslandColors.DIVIDER) },
            LinearLayout.LayoutParams(-1, dp(1)).apply {
                topMargin = dp(10)
                bottomMargin = dp(8)
            }
        )

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        others.take(3).forEachIndexed { index, event ->
            if (index > 0) addSpace(row, 8)
            row.addView(
                createActivityChip(event.symbol, event.title),
                LinearLayout.LayoutParams(0, dp(28), 1f)
            )
        }

        parent.addView(row)
    }

    // ---------------------------------------------------------
    // RENDERING
    // ---------------------------------------------------------

    private fun renderActiveEvents() {
        updateExpandedDimensions()
        renderCompactActivity()
        updateMultitask()

        if (!expanded) return

        renderExpandedContent()

        val params = window.layoutParams
        if (params != null) {
            val targetWidth = dp(getTargetWidth())
            val targetHeight = dp(getTargetHeight())

            if (
                abs(params.height - targetHeight) > dp(2) ||
                abs(params.width - targetWidth) > dp(2)
            ) {
                window.animateLayoutSpringTo(getTargetWidth(), getTargetHeight(), getTargetRadius())
            }
        }
    }

    // ---------------------------------------------------------
    // NOTIFICATION AUTO EXPANSION
    // ---------------------------------------------------------

    private fun showNotificationAutomatically() {
        if (!isEventEnabled(IslandEventContract.EVENT_NOTIFICATIONS)) return
        if (notificationQueue.isEmpty() || islandView == null) return

        cancelNotificationAutoCollapse()

        if (idleHidden) setIdleHidden(false, true)
        if (!expanded) {
            // Notifications may always pop the island open, even with 2+ activities running.
            expandRunnable?.let(handler::removeCallbacks)
            expandRunnable = null
            autoPopExpanding = true
            setExpanded(true)
            autoPopExpanding = false
        } else {
            // Arrived while the island was already open on something else: only touching it counts as read.
            expandedByUser = false
            refreshExpandedSize()
            renderExpandedContent()
        }

        // Cards with Reply / Like stay a little longer so the buttons can actually be reached.
        val seconds = prefs.getInt(
            KEY_NOTIFICATION_AUTO_COLLAPSE_SECONDS,
            3
        ).coerceIn(2, 5) + if (currentQueuedNotification()?.hasActions == true) 2 else 0

        val pending = Runnable {
            notificationCollapseRunnable = null

            // Keep the notification data in the queue. Only collapse the
            // presentation; the notification remains available on the island.
            if (notificationQueue.isNotEmpty() && expanded && !replyOpen) {
                restoreAfterNotification()
                notificationTimerClosing = true
                setExpanded(false)
                notificationTimerClosing = false
                renderActiveEvents()
            }
        }

        notificationCollapseRunnable = pending
        handler.postDelayed(pending, seconds * 1000L)
    }

    private fun cancelNotificationAutoCollapse() {
        notificationCollapseRunnable?.let(handler::removeCallbacks)
        notificationCollapseRunnable = null
    }

    // ---------------------------------------------------------
    // HIDE WHEN IDLE
    // ---------------------------------------------------------

    private fun updateAutomaticExpansion() {
        val hideWhenIdle = prefs.getBoolean(
            IslandEventContract.KEY_HIDE_IDLE,
            false
        )

        val active = hasVisibleActivity()

        if (active) {
            cancelGraceTimer()
            hadVisibleActivity = true

            if (idleHidden) {
                setIdleHidden(false, true)
            } else {
                applyEffectiveVisibility()
            }

            renderActiveEvents()
            return
        }

        renderCompactActivity()

        if (expanded) setExpanded(false)

        if (hideWhenIdle) {
            if (hadVisibleActivity) {
                scheduleGraceCollapse()
            } else {
                setIdleHidden(true, false)
            }
        } else {
            cancelGraceTimer()
            hadVisibleActivity = false
            setIdleHidden(false, false)
        }
    }

    private fun scheduleGraceCollapse() {
        cancelGraceTimer()

        val seconds = prefs.getInt(
            IslandEventContract.KEY_IDLE_DURATION,
            5
        ).coerceIn(0, 30)

        val runnable = Runnable {
            graceRunnable = null

            val stillIdle = !hasVisibleActivity()
            val hideWhenIdle = prefs.getBoolean(
                IslandEventContract.KEY_HIDE_IDLE,
                false
            )

            if (stillIdle && hideWhenIdle) {
                if (expanded) {
                    setExpanded(false)

                    handler.postDelayed({
                        if (
                            !hasVisibleActivity() &&
                            prefs.getBoolean(
                                IslandEventContract.KEY_HIDE_IDLE,
                                false
                            )
                        ) {
                            hadVisibleActivity = false
                            setIdleHidden(true, true)
                        }
                    }, 430L)
                } else {
                    hadVisibleActivity = false
                    setIdleHidden(true, true)
                }
            }
        }

        graceRunnable = runnable
        handler.postDelayed(runnable, seconds * 1000L)
    }

    private fun cancelGraceTimer() {
        graceRunnable?.let(handler::removeCallbacks)
        graceRunnable = null
    }

    private fun setIdleHidden(hidden: Boolean, animate: Boolean) {
        if (idleHidden == hidden) {
            applyEffectiveVisibility()
            return
        }

        idleHidden = hidden
        updateMultitask()
        val view = islandView ?: return

        view.animate().cancel()

        if (hidden) {
            if (animate) {
                view.animate()
                    .alpha(0f)
                    .scaleX(0.88f)
                    .scaleY(0.88f)
                    .setDuration(180L)
                    .setInterpolator(DecelerateInterpolator(1.6f))
                    .withEndAction {
                        if (idleHidden) applyEffectiveVisibility()
                    }
                    .start()
            } else {
                view.alpha = 1f
                window.scaleXSpring.snapTo(1f)
                window.scaleYSpring.snapTo(1f)
                view.scaleX = 1f
                view.scaleY = 1f
                applyEffectiveVisibility()
            }
        } else {
            applyEffectiveVisibility()

            if (animate) {
                view.alpha = 0f
                window.scaleXSpring.snapTo(0.88f)
                window.scaleYSpring.snapTo(0.88f)
                window.scaleXSpring.target = 1f
                window.scaleYSpring.target = 1f
                view.scaleX = 0.88f
                view.scaleY = 0.88f

                view.animate()
                    .alpha(1f)
                    .setDuration(240L)
                    .setInterpolator(DecelerateInterpolator(1.4f))
                    .start()
                window.startSpringLoop()
            } else {
                view.alpha = 1f
                window.scaleXSpring.snapTo(1f)
                window.scaleYSpring.snapTo(1f)
                view.scaleX = 1f
                view.scaleY = 1f
            }
        }
    }

    private fun applyEffectiveVisibility() {
        val view = islandView ?: return

        val hideLandscape = prefs.getBoolean(
            "hide_in_landscape",
            false
        )

        val landscape =
            resources.configuration.orientation ==
                    Configuration.ORIENTATION_LANDSCAPE

        view.visibility = if (idleHidden || (hideLandscape && landscape)) {
            View.GONE
        } else {
            View.VISIBLE
        }
    }

    // ---------------------------------------------------------
    // OVERLAY CREATION & TOUCH ISOLATION
    // The AccessibilityService owns the actual window token so the island
    // can use TYPE_ACCESSIBILITY_OVERLAY instead of a normal app overlay.
    // ---------------------------------------------------------

    private fun showIsland() {
        val root = FrameLayout(this).apply {
            background = createIslandBackground(islandRadius)
            elevation = dp(18).toFloat()
            clipToOutline = true
            isClickable = true
        }

        val compact = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(9), dp(4), dp(9), dp(4))
        }

        compactLayout = compact

        root.addView(
            compact,
            FrameLayout.LayoutParams(-1, -1)
        )

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            visibility = View.GONE
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Short content (Timer, Stopwatch...) sits in the middle of the island, not at the top.
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            isClickable = true
            setOnClickListener {
                notificationTouched = true
                if (expanded) setExpanded(false)
            }
            setOnLongClickListener {
                notificationTouched = true
                openSourceApp()
            }
            setOnTouchListener { _, e ->
                if (e.actionMasked == MotionEvent.ACTION_DOWN) scheduleAutoCollapse()
                false
            }
        }

        scroll.addView(
            content,
            FrameLayout.LayoutParams(-1, -2)
        )

        scroll.setOnTouchListener { _, event ->
            if (!expanded) return@setOnTouchListener false
            if (event.action == MotionEvent.ACTION_UP) {
                val child = scroll.getChildAt(0)
                if (child != null) {
                    val hit = Rect()
                    child.getHitRect(hit)
                    if (!hit.contains(event.x.toInt(), event.y.toInt())) {
                        notificationTouched = true
                        setExpanded(false)
                    }
                }
            }
            false
        }

        root.addView(
            scroll,
            FrameLayout.LayoutParams(-1, -1)
        )

        contentLayout = content
        expandedScroll = scroll

        val wPx = dp(compactWidth)
        val hPx = dp(compactHeight)

        window.snapSizeTo(compactWidth, compactHeight, islandRadius)

        val params = window.createLayoutParams(wPx, hPx)

        islandView = root
        replyOpen = false
        replyOpenId = null

        root.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                // A touch elsewhere on the screen just closes the island: it does not count as reading.
                if (expanded) setExpanded(false)
                return@setOnTouchListener true
            }

            if (expanded) {
                // The hold that just opened the island is still down: its release must not close it again.
                if (holdFired) {
                    if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
                        holdFired = false
                    }
                    return@setOnTouchListener true
                }
                if (event.action == MotionEvent.ACTION_UP) {
                    val inside = event.x >= 0f &&
                            event.y >= 0f &&
                            event.x <= root.width &&
                            event.y <= root.height
                    if (inside) {
                        notificationTouched = true
                        setExpanded(false)
                        return@setOnTouchListener true
                    }
                }
                return@setOnTouchListener false
            }

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    holdFired = false
                    handler.removeCallbacks(holdRunnable)
                    handler.postDelayed(holdRunnable, ViewConfiguration.getLongPressTimeout().toLong())
                    animateCompactPress(true)
                    true
                }

                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(holdRunnable)
                    animateCompactPress(false)
                    if (holdFired) {
                        holdFired = false
                        return@setOnTouchListener true
                    }
                    val tapExpands = prefs.getString(IslandGestures.KEY_EXPAND, IslandGestures.TAP) != IslandGestures.LONG
                    if (tapExpands && hasVisibleActivity()) {
                        expandRunnable?.let(handler::removeCallbacks)
                        val pending = Runnable {
                            expandRunnable = null
                            if (
                                islandView === root &&
                                !expanded &&
                                hasVisibleActivity()
                            ) {
                                setExpanded(true)
                            }
                        }
                        expandRunnable = pending
                        handler.postDelayed(pending, 75L)
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(holdRunnable)
                    animateCompactPress(false)
                    true
                }

                else -> true
            }
        }

        try {
            check(DynaNotchAccessibilityService.addIslandOverlay(root, params)) {
                "Accessibility overlay service is not connected"
            }

            idleHidden = prefs.getBoolean(
                IslandEventContract.KEY_HIDE_IDLE,
                false
            ) && !hasVisibleActivity()

            renderCompactActivity()
            applyEffectiveVisibility()
        } catch (exception: Exception) {
            exception.printStackTrace()
            islandView = null
            compactLayout = null
            contentLayout = null
            expandedScroll = null
            window.layoutParams = null
            stopSelf()
        }
    }

    // ---------------------------------------------------------
    // COMPACT PRESS ANIMATION (ELASTIC + HAPTIC, COMPACT ONLY)
    // ---------------------------------------------------------

    private fun animateCompactPress(pressed: Boolean) {
        if (expanded) return
        val view = islandView ?: return

        isCompactPressed = pressed

        if (pressed) {
            window.scaleXSpring.stiffness = 640f
            window.scaleXSpring.dampingRatio = 0.74f
            window.scaleYSpring.stiffness = 640f
            window.scaleYSpring.dampingRatio = 0.74f
            window.scaleXSpring.target = 1.05f
            window.scaleYSpring.target = 1.035f

            try {
                view.performHapticFeedback(
                    HapticFeedbackConstants.KEYBOARD_TAP
                )
            } catch (_: Exception) {
            }
        } else {
            window.scaleXSpring.stiffness = 470f
            window.scaleXSpring.dampingRatio = 0.80f
            window.scaleYSpring.stiffness = 470f
            window.scaleYSpring.dampingRatio = 0.80f
            window.scaleXSpring.target = 1f
            window.scaleYSpring.target = 1f
        }

        window.startSpringLoop()
    }

    // ---------------------------------------------------------
    // EXPANSION
    // ---------------------------------------------------------

    private val autoCollapseRunnable = Runnable {
        if (expanded) setExpanded(false)
    }

    /** Shrinks the expanded island after N seconds (Customize > Auto-shrink; 0 = never). */
    private fun scheduleAutoCollapse() {
        handler.removeCallbacks(autoCollapseRunnable)
        if (replyOpen) return // never close the island under a half-typed reply
        val secs = prefs.getInt("expanded_autocollapse_secs", 4)
        if (secs > 0 && expanded) {
            handler.postDelayed(autoCollapseRunnable, secs * 1000L)
        }
    }

    private fun setExpanded(value: Boolean) {
        if (expanded == value) return

        val view = islandView ?: return
        val scroll = expandedScroll
        val compact = compactLayout

        expanded = value
        isCompactPressed = false
        var consumedNotifications = false
        if (value) {
            hyperStack = getVisibleActivities().size >= 2 &&
                (forceStack || prefs.getBoolean(IslandGestures.KEY_STACK_ON_TAP, true))
            forceStack = false
            notificationCardShown = false
            notificationTouched = false
            expandedByUser = !autoPopExpanding
        } else {
            endReplyMode()
            consumedNotifications = consumeReadNotifications()
        }
        updateMultitask()

        loadIslandDimensions()

        expandRunnable?.let(handler::removeCallbacks)
        expandRunnable = null

        window.scaleXSpring.target = 1f
        window.scaleYSpring.target = 1f
        window.scaleXSpring.stiffness = 490f
        window.scaleXSpring.dampingRatio = 0.88f // FIX: was missing (scaleY set twice)
        window.scaleYSpring.stiffness = 490f
        window.scaleYSpring.dampingRatio = 0.88f
        if (!expanded) handler.removeCallbacks(autoCollapseRunnable)

        if (expanded) {
            cancelGraceTimer()
            scheduleAutoCollapse()

            if (idleHidden) setIdleHidden(false, true)

            updateExpandedDimensions()

            view.background = createIslandBackground(window.radiusSpring.value)
            applyHyperInset()

            // Crossfade instead of a hard swap: compact fades out, expanded content rises in.
            if (compact != null) {
                if (hyperCardMode()) {
                    // The pill stays on top; only the card opens below it.
                    pinCompactToPill()
                    compact.animate().cancel()
                    compact.alpha = 1f
                    compact.scaleX = 1f
                    compact.scaleY = 1f
                    compact.visibility = View.VISIBLE
                } else {
                    IslandMotion.leave(compact, 90L) {
                        if (expanded) compact.visibility = View.GONE
                    }
                }
            }
            // Build the heavy expanded content one frame AFTER the island starts moving, so the
            // first animation frames are never blocked by view inflation.
            scroll?.alpha = 0f
            scroll?.visibility = View.VISIBLE
            handler.post {
                if (!expanded || islandView !== view) return@post
                renderExpandedContent()
                val content = contentLayout
                if (scroll != null && content != null) {
                    IslandMotion.enterExpanded(scroll, content, resources.displayMetrics.density)
                }
            }

            startActivityUiTicker()
        } else {
            stopActivityUiTicker()

            val content = contentLayout
            if (scroll != null) {
                IslandMotion.leave(scroll, 100L) {
                    if (!expanded) {
                        scroll.visibility = View.GONE
                        content?.removeAllViews()
                        applyHyperInset()
                    }
                }
            }

            if (compact != null) {
                val wasPinned = (compact.layoutParams?.height ?: -1) != FrameLayout.LayoutParams.MATCH_PARENT
                compact.visibility = View.VISIBLE
                renderCompactActivity()
                // A pill that never left (HyperOS) does not pop in again.
                if (!wasPinned) {
                    IslandMotion.enter(compact, delayMs = 90L, durationMs = 240L, fromScale = 0.9f)
                }
            }

            view.background = createIslandBackground(window.radiusSpring.value)
        }

        window.layoutParams?.let { window.applyPinnedNotchPosition(it) }
        applyMultiAccent()
        window.animateLayoutSpringTo(getTargetWidth(), getTargetHeight(), getTargetRadius())
        if (expanded && hyperCardMode()) {
            // HyperOS stack: bigger, springier open.
            window.heightSpring.dampingRatio = 0.72f
            window.widthSpring.dampingRatio = 0.76f
            window.scaleXSpring.dampingRatio = 0.70f
            window.scaleYSpring.dampingRatio = 0.70f
        }
        if (!expanded) scheduleSizeResync()
        // A read notification just left: refresh the compact island / idle state for what is left.
        if (consumedNotifications) updateAutomaticExpansion()
    }

    // ---------------------------------------------------------
    // LANDSCAPE
    // ---------------------------------------------------------

    private fun applyLandscapeVisibility() {
        applyEffectiveVisibility()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)

        loadIslandDimensions()
        applyLandscapeVisibility()

        // Lock island position: switch between the normal pill and the sideways vertical bar.
        if (!expanded) {
            renderCompactActivity()
        } else {
            window.animateLayoutSpringTo(getTargetWidth(), getTargetHeight(), getTargetRadius())
        }
        updateMultitask()

        window.layoutParams?.let { params ->
            window.clampPosition(params)

            try {
                islandView?.let {
                    window.pushToWindow(it, params)
                }
            } catch (_: Exception) {
            }

            window.applySavedPosition()
        }
    }

    // ---------------------------------------------------------
    // CLEANUP
    // ---------------------------------------------------------

    override fun onDestroy() {
        cancelGraceTimer()
        cancelNotificationAutoCollapse()
        handler.removeCallbacks(replyIdleRunnable)
        stopActivityUiTicker()
        window.stopSpringLoop()

        expandRunnable?.let(handler::removeCallbacks)
        expandRunnable = null

        activityRefreshRequestRunnable?.let {
            handler.removeCallbacks(it)
        }
        activityRefreshRequestRunnable = null

        prefs.unregisterOnSharedPreferenceChangeListener(
            preferenceListener
        )

        try {
            unregisterReceiver(bluetoothReceiver)
        } catch (_: Exception) {
        }
        unlockHandler.removeCallbacks(unlockClear)
        stopUpdateWatcher()

        if (receiverRegistered) {
            try {
                unregisterReceiver(eventReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }

        if (
            audioCallbackRegistered &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
        ) {
            try {
                val manager = getSystemService(AUDIO_SERVICE) as AudioManager
                audioDeviceCallback?.let {
                    manager.unregisterAudioDeviceCallback(it)
                }
            } catch (_: Exception) {
            }
        }

        bubbleWindow.hide()
        sideBarWindow.hide()

        islandView?.animate()?.cancel()

        islandView?.let {
            try {
                DynaNotchAccessibilityService.removeIslandOverlay(it)
            } catch (_: Exception) {
            }
        }

        islandView = null
        compactLayout = null
        contentLayout = null
        expandedScroll = null
        window.layoutParams = null

        activeEvents.clear()
        eventDetails.clear()
        activeActivities.clear()
        notificationQueue.clear()
        notificationIndex = 0

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        super.onDestroy()
    }
}