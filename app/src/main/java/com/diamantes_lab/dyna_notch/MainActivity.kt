package com.diamantes_lab.dyna_notch

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import com.diamantes_lab.dyna_notch.overlay.IslandRendererHost
import com.diamantes_lab.dyna_notch.overlay.hasLivePreview
import com.diamantes_lab.dyna_notch.overlay.IslandGeometry
import com.diamantes_lab.dyna_notch.overlay.IslandGestures
import com.diamantes_lab.dyna_notch.overlay.AnimationPrefs
import com.diamantes_lab.dyna_notch.overlay.IslandStyle
import com.diamantes_lab.dyna_notch.overlay.IslandRefreshRate
import com.diamantes_lab.dyna_notch.overlay.MultitaskStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.diamantes_lab.dyna_notch.ui.theme.DynaNotchTheme
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val Background = Color(0xFF090A10)
private val CardSurface = Color(0xFF141621)
private val ElevatedCardSurface = Color(0xFF1C1F2B)
private val RailSurface = Color(0xFF11131C)
private val BorderHairline = Color(0xFF292C3B)
private val Purple = Color(0xFF9B7BFF)
private val VioletAccent = Color(0xFF6C5CE7)
private val ActionBlue = Color(0xFF2B7FFF)
private val Muted = Color(0xFF8E8E99)
private val ActiveGreen = Color(0xFF34C759)
private val WarningAmber = Color(0xFFFFB454)
private val DangerRed = Color(0xFFFF453A)
private val HyperCyan = Color(0xFF56CCF2)
private val HotspotTeal = Color(0xFF2EC4B6)
private val OrangeAccent = Color(0xFFFF6B35)
private val IOSInactiveTrack = Color(0xFF393B4A)

/**
 * Liquid-glass surface used by every card: a soft translucent fill with a light top edge and a
 * gradient hairline, so cards read as frosted glass over the ambient background.
 */
private fun Modifier.glassSurface(shape: Shape): Modifier = this
    .background(
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.085f), Color.White.copy(alpha = 0.035f))
        ),
        shape
    )
    .border(
        1.dp,
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.06f))
        ),
        shape
    )

/** Soft colored glows behind the page, so the glass cards have something to refract. */
private fun Modifier.ambientGlow(): Modifier = this.drawBehind {
    drawRect(
        Brush.radialGradient(
            listOf(Purple.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(size.width * 0.10f, size.height * 0.02f),
            radius = size.width * 0.95f
        )
    )
    drawRect(
        Brush.radialGradient(
            listOf(ActionBlue.copy(alpha = 0.15f), Color.Transparent),
            center = Offset(size.width * 0.98f, size.height * 0.38f),
            radius = size.width * 0.85f
        )
    )
    drawRect(
        Brush.radialGradient(
            listOf(HotspotTeal.copy(alpha = 0.11f), Color.Transparent),
            center = Offset(size.width * 0.18f, size.height * 0.96f),
            radius = size.width * 0.95f
        )
    )
}

private val NavigationPages = listOf("Home", "Customize", "Events", "Settings")

private const val PREFS_NAME = IslandEventContract.PREFS_NAME
private const val TELEGRAM_URL = "https://t.me/+8jnxSUQ3v8llMzRl"
private const val SUPPORT_URL = "https://ko-fi.com/diamantesstudios"
private const val DISCORD_URL = "https://discord.gg/Tj7pNTEfe"

private const val KEY_WELCOME_DONE = "welcome_done"
private const val KEY_LIQUID_CONTROLS = "ui_liquid_controls"

/** App-wide: true = Kyant liquid glass sliders/switches, false = Normal (default, lighter). */
private val liquidControlsState = mutableStateOf(false)

private const val KEY_ISLAND_WIDTH = "island_width"
private const val KEY_ISLAND_HEIGHT = "island_height"
private const val KEY_ISLAND_RADIUS = "island_radius"
private const val KEY_PREVIEW_EXPANDED = "preview_expanded"
private const val KEY_HIDE_IDLE = IslandEventContract.KEY_HIDE_IDLE
private const val KEY_HIDE_LANDSCAPE = "hide_in_landscape"
private const val KEY_IDLE_DURATION = IslandEventContract.KEY_IDLE_DURATION
private const val KEY_POSITION_X = IslandEventContract.KEY_POSITION_X
private const val KEY_POSITION_Y = IslandEventContract.KEY_POSITION_Y
private const val KEY_NOTCH_MODE_ENABLED = IslandEventContract.KEY_NOTCH_MODE_ENABLED
private const val KEY_APP_LANGUAGE = "app_language"
private const val KEY_NAV_STYLE = "nav_style"
private const val KEY_NOTIFICATION_AUTO_COLLAPSE_SECONDS = "notification_auto_collapse_seconds"

private const val NAV_STYLE_LIQUID_GLASS = "liquid_glass"
private const val NAV_STYLE_FROSTED_GLASS = "frosted_glass"
private const val NAV_STYLE_KYANT0_DOCK = "kyant0_dock"
private const val NAV_STYLE_FULL_SOLID = "full_solid"

private const val KYANT_BACKDROP_URL = "https://github.com/Kyant0/Backdrop"

private val IDLE_DURATION_PRESETS = listOf(0, 2, 5, 10, 15, 30)

private const val DEFAULT_MODULE_WIDTH_DP = 320f
private const val DEFAULT_MODULE_HEIGHT_DP = 196f

private fun moduleWidthKey(moduleId: String): String =
    "${IslandEventContract.PREF_ACTIVITY_PREFIX}${moduleId}_width_dp"

private fun moduleHeightKey(moduleId: String): String =
    "${IslandEventContract.PREF_ACTIVITY_PREFIX}${moduleId}_height_dp"

private fun loadEventModules(preferences: SharedPreferences): List<ActivityModuleSettings> =
    ActivityModuleRegistry.loadSettings(preferences)

private fun saveEventModules(preferences: SharedPreferences, modules: List<ActivityModuleSettings>) {
    ActivityModuleRegistry.saveSettings(preferences, modules)
}

internal fun isDynaNotchAccessibilityEnabled(context: Context): Boolean {
    return try {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val expectedComponent = ComponentName(
            context,
            DynaNotchAccessibilityService::class.java
        )

        enabledServices.split(':').any { flattened ->
            ComponentName.unflattenFromString(flattened) == expectedComponent
        }
    } catch (_: Exception) {
        false
    }
}

internal fun isNotificationAccessEnabled(context: Context): Boolean {
    return try {
        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        manager.isNotificationListenerAccessGranted(
            ComponentName(context, IslandEventListener::class.java)
        )
    } catch (_: Exception) {
        false
    }
}

class MainActivity : ComponentActivity() {
    var permissionRefresh by mutableIntStateOf(0)
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UpdateManager.loadCardStyle(applicationContext)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.BLACK
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        window.decorView.systemUiVisibility = 0
        setContent {
            DynaNotchTheme {
                DynaNotchApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        permissionRefresh++
    }
}

@Composable
fun DynaNotchApp() {
    val context = LocalContext.current
    val activity = context as? MainActivity

    val preferences = remember {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    remember(preferences) {
        liquidControlsState.value = preferences.getBoolean(KEY_LIQUID_CONTROLS, false)
        true
    }

    var showWelcome by remember { mutableStateOf(!preferences.getBoolean(KEY_WELCOME_DONE, false)) }

    var launched by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { launched = true }

    // Once per app start (UpdateManager itself limits this to one GitHub request per day).
    LaunchedEffect(Unit) {
        // Checks on open, then re-checks while the app stays open (interval is enforced inside).
        while (true) {
            UpdateManager.checkAutomatically(context.applicationContext)
            kotlinx.coroutines.delay(60_000L)
        }
    }

    val screenAlpha by animateFloatAsState(
        targetValue = if (launched) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "mochy_screen_alpha"
    )
    val screenOffsetY by animateDpAsState(
        targetValue = if (launched) 0.dp else 18.dp,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 480f),
        label = "mochy_screen_offset"
    )
    val logoScale by animateFloatAsState(
        targetValue = if (launched) 1f else 0.72f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "mochy_logo_scale"
    )

    var selectedPage by remember { mutableStateOf("Home") }
    // Activities tab: which chip is open (null = All). Lives here so the tab keeps its place.
    var activitiesOpenId by remember { mutableStateOf<String?>(null) }
    var useSideRail by remember { mutableStateOf(false) }

    var islandWidth by remember {
        mutableFloatStateOf(preferences.getFloat(KEY_ISLAND_WIDTH, 126f))
    }
    var islandHeight by remember {
        mutableFloatStateOf(preferences.getFloat(KEY_ISLAND_HEIGHT, 38f))
    }
    var islandRadius by remember {
        mutableFloatStateOf(preferences.getFloat(KEY_ISLAND_RADIUS, 30f))
    }
    var islandPositionX by remember {
        mutableFloatStateOf(preferences.getFloat(KEY_POSITION_X, 50f).coerceIn(0f, 100f))
    }
    var islandPositionY by remember {
        mutableFloatStateOf(preferences.getFloat(KEY_POSITION_Y, 0f).coerceIn(0f, 100f))
    }
    var notchModeEnabled by remember {
        mutableStateOf(preferences.getBoolean(KEY_NOTCH_MODE_ENABLED, false))
    }
    var expanded by remember {
        mutableStateOf(preferences.getBoolean(KEY_PREVIEW_EXPANDED, false))
    }
    var hideWhenIdle by remember {
        mutableStateOf(preferences.getBoolean(KEY_HIDE_IDLE, false))
    }
    var idleDuration by remember {
        mutableIntStateOf(preferences.getInt(KEY_IDLE_DURATION, 5).coerceIn(0, 30))
    }
    var hideInLandscape by remember {
        mutableStateOf(preferences.getBoolean(KEY_HIDE_LANDSCAPE, false))
    }
    var navStyle by remember {
        mutableStateOf(
            preferences.getString(KEY_NAV_STYLE, NAV_STYLE_LIQUID_GLASS)
                ?: NAV_STYLE_LIQUID_GLASS
        )
    }
    var eventModules by remember {
        mutableStateOf(loadEventModules(preferences))
    }
    var overlayEnabled by remember {
        mutableStateOf(Settings.canDrawOverlays(context))
    }
    var accessibilityConnected by remember {
        mutableStateOf(DynaNotchAccessibilityService.isConnected())
    }
    var overlayRunning by remember {
        mutableStateOf(DynaNotchAccessibilityService.isConnected())
    }

    val enabledEvents = eventModules.filter { it.enabled }

    fun notifyServiceIfRunning() {
        if (overlayRunning && DynaNotchAccessibilityService.isConnected()) {
            IslandOverlayService.notifySettingsChanged(context)
        }
    }

    LaunchedEffect(islandWidth) {
        // Debounce: dragging a slider changes this every frame; only save/notify once it settles.
        kotlinx.coroutines.delay(150)
        preferences.edit().putFloat(KEY_ISLAND_WIDTH, islandWidth).apply()
        notifyServiceIfRunning()
    }
    LaunchedEffect(islandHeight) {
        // Debounce: dragging a slider changes this every frame; only save/notify once it settles.
        kotlinx.coroutines.delay(150)
        preferences.edit().putFloat(KEY_ISLAND_HEIGHT, islandHeight).apply()
        notifyServiceIfRunning()
    }
    LaunchedEffect(islandRadius) {
        // Debounce: dragging a slider changes this every frame; only save/notify once it settles.
        kotlinx.coroutines.delay(150)
        preferences.edit().putFloat(KEY_ISLAND_RADIUS, islandRadius).apply()
        notifyServiceIfRunning()
    }
    LaunchedEffect(islandPositionX) {
        // Debounce: dragging a slider changes this every frame; only save/notify once it settles.
        kotlinx.coroutines.delay(150)
        preferences.edit().putFloat(KEY_POSITION_X, islandPositionX.coerceIn(0f, 100f)).apply()
        notifyServiceIfRunning()
    }
    LaunchedEffect(islandPositionY) {
        // Debounce: dragging a slider changes this every frame; only save/notify once it settles.
        kotlinx.coroutines.delay(150)
        preferences.edit().putFloat(KEY_POSITION_Y, islandPositionY.coerceIn(0f, 100f)).apply()
        notifyServiceIfRunning()
    }
    LaunchedEffect(notchModeEnabled) {
        preferences.edit().putBoolean(KEY_NOTCH_MODE_ENABLED, notchModeEnabled).apply()
        notifyServiceIfRunning()
    }
    LaunchedEffect(expanded) {
        preferences.edit().putBoolean(KEY_PREVIEW_EXPANDED, expanded).apply()
    }
    LaunchedEffect(hideWhenIdle) {
        preferences.edit().putBoolean(KEY_HIDE_IDLE, hideWhenIdle).apply()
        notifyServiceIfRunning()
    }
    LaunchedEffect(idleDuration) {
        preferences.edit().putInt(KEY_IDLE_DURATION, idleDuration).apply()
        notifyServiceIfRunning()
    }
    LaunchedEffect(hideInLandscape) {
        preferences.edit().putBoolean(KEY_HIDE_LANDSCAPE, hideInLandscape).apply()
        notifyServiceIfRunning()
    }
    LaunchedEffect(navStyle) {
        preferences.edit().putString(KEY_NAV_STYLE, navStyle).apply()
    }
    LaunchedEffect(eventModules) {
        kotlinx.coroutines.delay(150)
        saveEventModules(preferences, eventModules)
        notifyServiceIfRunning()
    }
    LaunchedEffect(activity?.permissionRefresh) {
        overlayEnabled = Settings.canDrawOverlays(context)
        accessibilityConnected = DynaNotchAccessibilityService.isConnected()
        if (!accessibilityConnected) {
            overlayRunning = false
        }
    }

    val startOverlay = {
        preferences.edit()
            .putFloat(KEY_ISLAND_WIDTH, islandWidth)
            .putFloat(KEY_ISLAND_HEIGHT, islandHeight)
            .putFloat(KEY_ISLAND_RADIUS, islandRadius)
            .putFloat(KEY_POSITION_X, islandPositionX.coerceIn(0f, 100f))
            .putFloat(KEY_POSITION_Y, islandPositionY.coerceIn(0f, 100f))
            .putBoolean(KEY_NOTCH_MODE_ENABLED, notchModeEnabled)
            .putBoolean(KEY_HIDE_IDLE, hideWhenIdle)
            .putInt(KEY_IDLE_DURATION, idleDuration)
            .putBoolean(KEY_HIDE_LANDSCAPE, hideInLandscape)
            .putBoolean(KEY_PREVIEW_EXPANDED, expanded)
            .putString(KEY_NAV_STYLE, navStyle)
            .apply()

        saveEventModules(preferences, eventModules)

        if (!DynaNotchAccessibilityService.isConnected()) {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } else {
            val overlayIntent = Intent(context, IslandOverlayService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= 26) {
                    context.startForegroundService(overlayIntent)
                } else {
                    context.startService(overlayIntent)
                }
                overlayRunning = true
            } catch (exception: Exception) {
                overlayRunning = false
                exception.printStackTrace()
            }
        }
    }

    val stopOverlay = {
        context.stopService(Intent(context, IslandOverlayService::class.java))
        overlayRunning = false
    }

    val resetAllSettings = {
        islandWidth = 126f
        islandHeight = 38f
        islandRadius = 30f
        islandPositionX = 50f
        islandPositionY = 0f
        notchModeEnabled = false
        preferences.edit()
            .putBoolean(IslandEventContract.KEY_NOTCH_MODE_ENABLED, false)
            .putFloat(IslandEventContract.KEY_NOTCH_WIDTH_DP, 205f)
            .putFloat(IslandEventContract.KEY_NOTCH_HEIGHT_DP, 30f)
            .putInt(KEY_NOTIFICATION_AUTO_COLLAPSE_SECONDS, 3)
            .remove(IslandRefreshRate.KEY)
            .remove(IslandRefreshRate.KEY_IGNORE_LIMIT)
            .apply()
        expanded = false
        hideWhenIdle = false
        idleDuration = 5
        hideInLandscape = false
        navStyle = NAV_STYLE_LIQUID_GLASS
        notifyServiceIfRunning()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .alpha(screenAlpha)
            .offset(y = screenOffsetY)
    ) {
        if (showWelcome) {
            WelcomeFlow(
                permissionRefresh = activity?.permissionRefresh ?: 0,
                onApplyTune = { result ->
                    liquidControlsState.value = result.liquidControls
                    preferences.edit()
                        .putBoolean(KEY_LIQUID_CONTROLS, result.liquidControls)
                        .putInt(IslandRefreshRate.KEY, result.refreshRate)
                        .putBoolean(AnimationPrefs.KEY_BLUR, result.tier == "Max")
                        .putBoolean(AnimationPrefs.KEY_EQUALIZER, result.tier != "Light")
                        .putBoolean(AnimationPrefs.KEY_SHAKE, result.tier != "Light")
                        .putBoolean(IslandRefreshRate.KEY_IGNORE_LIMIT, false)
                        .apply()
                },
                onFinish = {
                    preferences.edit().putBoolean(KEY_WELCOME_DONE, true).apply()
                    showWelcome = false
                },
                modifier = Modifier.zIndex(100f)
            )
        }

        if (UpdateManager.dialogVisible && UpdateManager.info != null && !showWelcome) {
            UpdateOverlay(modifier = Modifier.zIndex(50f))
        }

        val backdrop = rememberLayerBackdrop {
            drawRect(Background)
            drawContent()
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            if (useSideRail) {
                SidePillNavigationRail(
                    selectedPage = selectedPage,
                    onPageSelected = { selectedPage = it },
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .padding(start = 10.dp)
                )
            }

            val pageScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .layerBackdrop(backdrop)
                    .background(Background)
                    .ambientGlow()
                    .verticalScroll(pageScroll)
                    .padding(horizontal = if (useSideRail) 16.dp else 22.dp)
                    .padding(top = 24.dp, bottom = if (useSideRail) 28.dp else 116.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Header(logoScale = logoScale)
                Spacer(Modifier.height(22.dp))

                AnimatedContent(
                    targetState = selectedPage,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(220, delayMillis = 60)) +
                                androidx.compose.animation.slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 24 }) togetherWith
                                fadeOut(animationSpec = tween(120))
                    },
                    label = "page-content"
                ) { page ->
                    when (page) {
                        "Home" -> HomePage(
                            islandWidth = islandWidth,
                            islandHeight = islandHeight,
                            islandRadius = islandRadius,
                            notchModeEnabled = notchModeEnabled,
                            expanded = expanded,
                            enabledEvents = enabledEvents,
                            totalModules = eventModules.size,
                            overlayEnabled = overlayEnabled,
                            accessibilityConnected = accessibilityConnected,
                            overlayRunning = overlayRunning,
                            permissionRefresh = activity?.permissionRefresh ?: 0,
                            onTogglePreviewExpand = { expanded = !expanded },
                            onStartOverlay = startOverlay,
                            onStopOverlay = stopOverlay,
                            onOpenCustomize = { selectedPage = "Customize" },
                            onOpenEvents = { selectedPage = "Events" }
                        )

                        "Customize" -> CustomizePage(
                            preferences = preferences,
                            islandWidth = islandWidth,
                            islandHeight = islandHeight,
                            islandRadius = islandRadius,
                            positionX = islandPositionX,
                            positionY = islandPositionY,
                            notchModeEnabled = notchModeEnabled,
                            expanded = expanded,
                            hideWhenIdle = hideWhenIdle,
                            idleDuration = idleDuration,
                            hideInLandscape = hideInLandscape,
                            enabledEvents = enabledEvents,
                            onWidthChange = { islandWidth = it },
                            onHeightChange = { islandHeight = it },
                            onRadiusChange = { islandRadius = it },
                            onPositionXChange = { islandPositionX = it.coerceIn(0f, 100f) },
                            onPositionYChange = { islandPositionY = it.coerceIn(0f, 100f) },
                            onCenterPosition = {
                                islandPositionX = 50f
                                islandPositionY = 0f
                            },
                            onNotchModeChange = { notchModeEnabled = it },
                            onExpandedChange = { expanded = it },
                            onHideIdleChange = { hideWhenIdle = it },
                            onIdleDurationChange = { idleDuration = it },
                            onHideLandscapeChange = { hideInLandscape = it },
                            onReset = resetAllSettings
                        )

                        "Events" -> EventsPage(
                            openId = activitiesOpenId,
                            onOpenIdChange = { activitiesOpenId = it },
                            eventModules = eventModules,
                            islandWidth = islandWidth,
                            islandHeight = islandHeight,
                            islandRadius = islandRadius,
                            notchModeEnabled = notchModeEnabled,
                            pageScroll = pageScroll,
                            onEventChange = { updated ->
                                eventModules = eventModules.map {
                                    if (it.module.id == updated.module.id) updated else it
                                }
                            }
                        )

                        else -> SettingsPage(
                            navStyle = navStyle,
                            onNavStyleChange = { navStyle = it },
                            useSideRail = useSideRail,
                            onUseSideRailChange = { useSideRail = it },
                            notchModeEnabled = notchModeEnabled,
                            islandWidth = islandWidth,
                            islandHeight = islandHeight,
                            islandRadius = islandRadius,
                            hideWhenIdle = hideWhenIdle,
                            hideInLandscape = hideInLandscape,
                            onOpenCustomize = { selectedPage = "Customize" },
                            onRunSetup = { showWelcome = true },
                            onReset = resetAllSettings
                        )
                    }
                }
            }
        }

        if (!useSideRail) {
            FloatingGlassNavigation(
                selectedPage = selectedPage,
                onPageSelected = { selectedPage = it },
                backdrop = backdrop,
                navStyle = navStyle,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
                    .zIndex(10f)
            )
        }
    }
}

/**
 * Full-screen "Update available" page. Shown from [UpdateManager] state: release notes,
 * the APK that will be installed, and three choices (install here / release page / remind later).
 */
@Composable
private fun UpdateOverlay(modifier: Modifier = Modifier) {
    val info = UpdateManager.info ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current = remember { UpdateManager.currentVersion(context) }
    val installing = UpdateManager.installing
    val progress = UpdateManager.progress
    val message = UpdateManager.installMessage

    androidx.activity.compose.BackHandler(enabled = !installing) { UpdateManager.dismiss() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Background)
            .pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(8.dp))
                DynaNotchMark(scale = 1.3f)
                Spacer(Modifier.height(20.dp))
                Text(
                    "Update available",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (current.isNotBlank()) "Dyna-Notch v$current  →  v${info.versionName}"
                    else "Dyna-Notch v${info.versionName}",
                    color = Purple,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(22.dp))

                SettingsCard {
                    Text(
                        "What changed on v${info.versionName}",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        info.notes.ifBlank { "No release notes were written for this version." },
                        color = Muted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }

                Spacer(Modifier.height(14.dp))
                SectionEyebrow("TO BE INSTALLED")
                Spacer(Modifier.height(9.dp))
                SettingsCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsIconTile("↓", Purple)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                info.assetName ?: "No APK attached to this release",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val size = formatMegabytes(info.assetSize)
                            Text(
                                if (size.isNotEmpty()) "$size • GitHub release ${info.tag}" else "GitHub release ${info.tag}",
                                color = Muted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp)
            ) {
                if (installing) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(ElevatedCardSurface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(Purple)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (message.isNotBlank()) {
                    Text(
                        message,
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Button(
                    onClick = {
                        scope.launch { UpdateManager.downloadAndInstall(context.applicationContext) }
                    },
                    enabled = !installing && info.assetUrl != null,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Purple,
                        contentColor = Color.White,
                        disabledContainerColor = Purple.copy(alpha = 0.35f),
                        disabledContentColor = Color.White.copy(alpha = 0.7f)
                    )
                ) {
                    Text(
                        if (installing) "Installing…" else "Install here",
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { UpdateManager.openReleasePage(context) },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElevatedCardSurface,
                        contentColor = Color.White
                    )
                ) {
                    Text("Open release page", fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "No thanks, remind me in 24 hours",
                    color = Muted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !installing) { UpdateManager.snooze(context) }
                        .padding(vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun DynaNotchMark(
    modifier: Modifier = Modifier,
    scale: Float = 1f
) {
    Box(
        modifier = modifier
            .size(46.dp)
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF12121B))
            .border(1.dp, BorderHairline, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(30.dp)) {
            val w = size.width
            val h = size.height
            val grad = Brush.verticalGradient(
                colors = listOf(VioletAccent, Purple, Color(0xFFC4B5FD))
            )

            val curvePath = Path().apply {
                moveTo(w * 0.16f, h * 0.14f)
                lineTo(w * 0.36f, h * 0.14f)
                lineTo(w * 0.36f, h * 0.60f)
                quadraticTo(w * 0.36f, h * 0.78f, w * 0.54f, h * 0.78f)
                quadraticTo(w * 0.74f, h * 0.78f, w * 0.80f, h * 0.56f)
                quadraticTo(w * 0.78f, h * 0.90f, w * 0.48f, h * 0.90f)
                quadraticTo(w * 0.16f, h * 0.90f, w * 0.16f, h * 0.58f)
                close()
            }
            drawPath(path = curvePath, brush = grad)

            drawRoundRect(
                brush = grad,
                topLeft = Offset(w * 0.52f, h * 0.34f),
                size = Size(w * 0.14f, h * 0.32f),
                cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
            )

            val sx = w * 0.76f
            val sy = h * 0.24f
            val sr = w * 0.13f
            val sparkle = Path().apply {
                moveTo(sx, sy - sr)
                quadraticTo(sx, sy, sx + sr, sy)
                quadraticTo(sx, sy, sx, sy + sr)
                quadraticTo(sx, sy, sx - sr, sy)
                quadraticTo(sx, sy, sx, sy - sr)
                close()
            }
            drawPath(path = sparkle, color = Color(0xFFD8CCFF))
        }
    }
}

@Composable
private fun SidePillNavigationRail(
    selectedPage: String,
    onPageSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(52.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(RailSurface)
            .border(1.dp, BorderHairline, RoundedCornerShape(28.dp))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NavigationPages.forEach { page ->
            val active = selectedPage == page
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (active) VioletAccent else Color.Transparent)
                    .clickable { onPageSelected(page) },
                contentAlignment = Alignment.Center
            ) {
                NavPageIcon(
                    page = page,
                    tint = if (active) Color.White else Muted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun Header(logoScale: Float = 1f) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Dyna-Notch",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Your island. Your experience.",
                color = Muted,
                fontSize = 13.sp,
                letterSpacing = 0.15.sp
            )
        }

        Spacer(Modifier.width(14.dp))

        DynaNotchMark(scale = logoScale)
    }
}

@Composable
private fun HomePage(
    islandWidth: Float,
    islandHeight: Float,
    islandRadius: Float,
    notchModeEnabled: Boolean,
    expanded: Boolean,
    enabledEvents: List<ActivityModuleSettings>,
    totalModules: Int,
    overlayEnabled: Boolean,
    accessibilityConnected: Boolean,
    overlayRunning: Boolean,
    permissionRefresh: Int,
    onTogglePreviewExpand: () -> Unit,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenEvents: () -> Unit
) {
    val context = LocalContext.current

    var notificationAccessGranted by remember {
        mutableStateOf(isNotificationAccessEnabled(context))
    }

    var accessibilityGranted by remember {
        mutableStateOf(isDynaNotchAccessibilityEnabled(context))
    }

    var notificationPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                    context.checkSelfPermission(
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            notificationPermissionGranted =
                Build.VERSION.SDK_INT < 33 ||
                        context.checkSelfPermission(
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
        }

    LaunchedEffect(permissionRefresh) {
        notificationAccessGranted = isNotificationAccessEnabled(context)
        accessibilityGranted = isDynaNotchAccessibilityEnabled(context)
        notificationPermissionGranted =
            Build.VERSION.SDK_INT < 33 ||
                    context.checkSelfPermission(
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
    }

    val active = overlayRunning && accessibilityConnected
    val missingAny = !overlayEnabled || !notificationAccessGranted || !accessibilityGranted || !notificationPermissionGranted
    val grantedCount = listOf(accessibilityGranted, notificationAccessGranted, overlayEnabled, notificationPermissionGranted).count { it }
    var permsOpen by remember { mutableStateOf(false) }

    fun grantNext() {
        when {
            !accessibilityGranted -> context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            !overlayEnabled -> context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            )
            !notificationAccessGranted -> context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            !notificationPermissionGranted && Build.VERSION.SDK_INT >= 33 ->
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // ---- Hero: status + one big action + live island preview ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Purple.copy(alpha = 0.22f), CardSurface)
                    )
                )
                .border(1.dp, Purple.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (active) ActiveGreen else if (accessibilityConnected) Color(0xFFFFB020) else DangerRed)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        when {
                            active -> "Island is running"
                            accessibilityConnected -> "Island is stopped"
                            else -> "Service not connected"
                        },
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        when {
                            active -> "Showing live activities on top of your apps."
                            accessibilityConnected -> "Tap Start to show the island."
                            else -> "Turn on the Accessibility Service to begin."
                        },
                        color = Muted,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0B0C12))
                    .padding(vertical = 20.dp, horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                IslandPreview(
                    width = islandWidth,
                    height = islandHeight,
                    radius = islandRadius,
                    notchModeEnabled = notchModeEnabled,
                    expanded = expanded,
                    enabledEvents = enabledEvents,
                    onClick = onTogglePreviewExpand
                )
            }
            Spacer(Modifier.height(6.dp))
            Text("Tap the island to preview it", color = Muted, fontSize = 11.sp)

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = {
                    when {
                        overlayRunning -> onStopOverlay()
                        else -> onStartOverlay()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (overlayRunning) ElevatedCardSurface else Purple,
                    contentColor = Color.White
                )
            ) {
                Text(
                    when {
                        overlayRunning -> "Stop island"
                        accessibilityConnected -> "Start island"
                        else -> "Enable service"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---- Status chips ----
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeStat(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                value = "${enabledEvents.size}/$totalModules",
                label = "Activities on",
                onClick = onOpenEvents
            )
            HomeStat(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                value = if (notchModeEnabled) "Notch" else "Island",
                label = "Mode · tap to edit",
                accent = if (notchModeEnabled) ActiveGreen else Purple,
                onClick = onOpenCustomize
            )
            HomeStat(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                value = "$grantedCount/4",
                label = "Permissions",
                accent = if (missingAny) Color(0xFFFFB020) else ActiveGreen,
                onClick = { permsOpen = !permsOpen }
            )
        }

        // ---- Permissions: open by default only when something is missing ----
        if (missingAny || permsOpen) {
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .glassSurface(RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Permissions", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (missingAny) ActionBlue else ActiveGreen.copy(alpha = 0.2f))
                            .clickable { grantNext() }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            if (missingAny) "Grant next" else "All set",
                            color = if (missingAny) Color.White else ActiveGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                PermissionChecklistRow(
                    title = "Accessibility Service",
                    description = "Draws the island over your apps and keeps it positioned. Does not read what is on your screen.",
                    granted = accessibilityGranted,
                    required = true,
                    onEnable = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                )
                Spacer(Modifier.height(10.dp))
                PermissionChecklistRow(
                    title = "Notification Access",
                    description = "Reads media, calls, timers, navigation and notifications to show them on the island.",
                    granted = notificationAccessGranted,
                    required = false,
                    onEnable = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                )
                Spacer(Modifier.height(10.dp))
                PermissionChecklistRow(
                    title = "Overlay permission",
                    description = "Lets Dyna-Notch show previews and the Cards tab above other apps.",
                    granted = overlayEnabled,
                    required = false,
                    onEnable = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                        )
                    }
                )
                Spacer(Modifier.height(10.dp))
                PermissionChecklistRow(
                    title = "Post notifications",
                    description = "Shows the small status notification while the island is running.",
                    granted = notificationPermissionGranted,
                    required = false,
                    onEnable = {
                        if (Build.VERSION.SDK_INT >= 33) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        TryItCard(
            overlayRunning = overlayRunning,
            enabledEvents = enabledEvents
        )

        Spacer(Modifier.height(14.dp))

        InfoCard(
            "Enabled activities",
            if (enabledEvents.isEmpty()) {
                "None enabled. Open the Events tab to turn some on."
            } else {
                enabledEvents.joinToString(", ") { it.module.title }
            }
        )
    }
}

@Composable
private fun HomeStat(
    modifier: Modifier = Modifier,
    value: String,
    label: String,
    accent: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .glassSurface(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(value, color = accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = Muted, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun TryItCard(
    overlayRunning: Boolean,
    enabledEvents: List<ActivityModuleSettings>
) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(22.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .glassSurface(shape)
            .animateContentSize(spring(0.86f, 380f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { open = !open }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Purple),
                contentAlignment = Alignment.Center
            ) {
                // flask
                Canvas(Modifier.size(24.dp)) {
                    val s = size.minDimension / 24f
                    val flask = Path().apply {
                        moveTo(9.2f * s, 3f * s); lineTo(14.8f * s, 3f * s)
                        lineTo(14.8f * s, 9.4f * s); lineTo(20.2f * s, 18.6f * s)
                        quadraticTo(21.2f * s, 20.8f * s, 19f * s, 20.8f * s)
                        lineTo(5f * s, 20.8f * s)
                        quadraticTo(2.8f * s, 20.8f * s, 3.8f * s, 18.6f * s)
                        lineTo(9.2f * s, 9.4f * s); close()
                    }
                    drawPath(flask, Color.White)
                    drawLine(Purple, Offset(8f * s, 3f * s), Offset(16f * s, 3f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                    drawLine(Purple.copy(alpha = 0.55f), Offset(6.4f * s, 15.4f * s), Offset(17.6f * s, 15.4f * s), strokeWidth = 1.6f * s)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Try it", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Send a sample activity to the island to see how it looks.",
                    color = Muted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
            Spacer(Modifier.width(8.dp))
            Canvas(Modifier.size(12.dp)) {
                val p = Path().apply {
                    if (open) {
                        moveTo(size.width * 0.1f, size.height * 0.3f)
                        lineTo(size.width * 0.5f, size.height * 0.8f)
                        lineTo(size.width * 0.9f, size.height * 0.3f)
                    } else {
                        moveTo(size.width * 0.3f, size.height * 0.1f)
                        lineTo(size.width * 0.8f, size.height * 0.5f)
                        lineTo(size.width * 0.3f, size.height * 0.9f)
                    }
                }
                drawPath(p, Muted, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        if (open) {
            val demos = ActivityModuleRegistry.getAll().filter { DemoActivities.hasDemo(it.id) }
            Box(
                modifier = Modifier.fillMaxWidth().height(1.dp).background(BorderHairline.copy(alpha = 0.7f))
            )
            if (!overlayRunning) {
                Text(
                    "Start the island first (the overlay must be running).",
                    color = WarningAmber,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                demos.forEach { module ->
                    val enabled = enabledEvents.any { it.module.id == module.id }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                when {
                                    !overlayRunning -> android.widget.Toast.makeText(
                                        context, "Start the island first", android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                    !enabled -> android.widget.Toast.makeText(
                                        context, "Enable ${module.title} in Events first", android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                    else -> DemoActivities.trigger(context, module.id)
                                }
                            }
                            .alpha(if (enabled) 1f else 0.45f)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val accent = moduleAccentFor(module.id)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) { EventIcon(module.id, accent, size = 20.dp) }
                        Spacer(Modifier.width(12.dp))
                        Text(module.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Text(if (enabled) "Show" else "Off", color = if (enabled) Purple else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionChecklistRow(
    title: String,
    description: String,
    granted: Boolean,
    required: Boolean,
    onEnable: () -> Unit
) {
    val statusColor = if (granted) ActiveGreen else WarningAmber
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !granted) 0.97f else 1f, spring(0.7f, 600f), label = "perm-press")
    val shape = RoundedCornerShape(18.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(ElevatedCardSurface)
            .border(1.dp, if (granted) BorderHairline else statusColor.copy(alpha = 0.30f), shape)
            .clickable(interactionSource = src, indication = null, enabled = !granted, onClick = onEnable)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .animateContentSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(statusColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(18.dp)) {
                val w = 2.2.dp.toPx()
                if (granted) {
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width * 0.12f, size.height * 0.55f)
                        lineTo(size.width * 0.40f, size.height * 0.82f)
                        lineTo(size.width * 0.90f, size.height * 0.20f)
                    }
                    drawPath(path, statusColor, style = androidx.compose.ui.graphics.drawscope.Stroke(w, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                } else {
                    drawLine(statusColor, Offset(size.width / 2f, size.height * 0.12f), Offset(size.width / 2f, size.height * 0.62f), strokeWidth = w, cap = StrokeCap.Round)
                    drawCircle(statusColor, radius = w * 0.65f, center = Offset(size.width / 2f, size.height * 0.88f))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (!required) {
                    Spacer(Modifier.width(6.dp))
                    Text("OPTIONAL", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(description, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Spacer(Modifier.width(10.dp))
        if (!granted) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Purple.copy(alpha = 0.30f))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text("Enable", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun CustomizePage(
    preferences: SharedPreferences,
    islandWidth: Float,
    islandHeight: Float,
    islandRadius: Float,
    positionX: Float,
    positionY: Float,
    notchModeEnabled: Boolean,
    expanded: Boolean,
    hideWhenIdle: Boolean,
    idleDuration: Int,
    hideInLandscape: Boolean,
    enabledEvents: List<ActivityModuleSettings>,
    onWidthChange: (Float) -> Unit,
    onHeightChange: (Float) -> Unit,
    onRadiusChange: (Float) -> Unit,
    onPositionXChange: (Float) -> Unit,
    onPositionYChange: (Float) -> Unit,
    onCenterPosition: () -> Unit,
    onNotchModeChange: (Boolean) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    onHideIdleChange: (Boolean) -> Unit,
    onIdleDurationChange: (Int) -> Unit,
    onHideLandscapeChange: (Boolean) -> Unit,
    onReset: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        Text("Customize", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.35).sp)
        Spacer(Modifier.height(4.dp))
        Text(
            "Make the island yours. Changes show instantly in the preview.",
            color = Muted,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(16.dp))

        // ---- Live preview with a compact / expanded switch ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(listOf(Purple.copy(alpha = 0.2f), CardSurface)))
                .border(1.dp, Purple.copy(alpha = 0.3f), RoundedCornerShape(28.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0B0C12))
                    .padding(vertical = 22.dp, horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                IslandPreview(
                    width = islandWidth,
                    height = islandHeight,
                    radius = islandRadius,
                    notchModeEnabled = notchModeEnabled,
                    expanded = expanded,
                    enabledEvents = enabledEvents,
                    onClick = { onExpandedChange(!expanded) }
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF14151C))
                    .padding(3.dp)
            ) {
                listOf(false to "Compact", true to "Expanded").forEach { (value, label) ->
                    val on = expanded == value
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (on) Purple else Color.Transparent)
                            .clickable { onExpandedChange(value) }
                            .padding(horizontal = 22.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            color = if (on) Color.White else Muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .glassSurface(RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            SettingSwitch(
                "Notch Mode",
                "iPhone X-13 Pro style top cutout & speaker. Width, Height and Corner radius below shape it.",
                notchModeEnabled
            ) { on ->
                preferences.edit().putBoolean(IslandEventContract.KEY_NOTCH_MODE_ENABLED, on).apply()
                if (on) {
                    if (islandHeight < 24f || islandHeight > 44f) onHeightChange(30f)
                }
                onNotchModeChange(on)
                IslandOverlayService.notifySettingsChanged(context)
            }
        }

        // ---- SHAPE ----
        Spacer(Modifier.height(20.dp))
        SectionEyebrow("SHAPE")
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .glassSurface(RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            SettingSlider("Width", "${islandWidth.coerceIn(if (notchModeEnabled) 30f..260f else 30f..340f).roundToInt()} dp", islandWidth.coerceIn(if (notchModeEnabled) 30f..260f else 30f..340f), if (notchModeEnabled) 30f..260f else 30f..340f) {
                clearGeoOverrides(preferences, IslandGeometry.CW)
                onWidthChange(it)
            }
            Spacer(Modifier.height(12.dp))
            SettingSlider("Height", "${islandHeight.coerceIn(if (notchModeEnabled) 24f..44f else 30f..190f).roundToInt()} dp", islandHeight.coerceIn(if (notchModeEnabled) 24f..44f else 30f..190f), if (notchModeEnabled) 24f..44f else 30f..190f) {
                clearGeoOverrides(preferences, IslandGeometry.CH)
                onHeightChange(it)
            }
            Spacer(Modifier.height(12.dp))
            SettingSlider("Corner radius", "${islandRadius.coerceIn(if (notchModeEnabled) 8f..26f else 10f..80f).roundToInt()} dp", islandRadius.coerceIn(if (notchModeEnabled) 8f..26f else 10f..80f), if (notchModeEnabled) 8f..26f else 10f..80f) {
                clearGeoOverrides(preferences, IslandGeometry.CR)
                onRadiusChange(it)
            }
        }

        // ---- POSITION ----
        Spacer(Modifier.height(20.dp))
        SectionEyebrow("POSITION")
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .glassSurface(RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            SettingSlider("Horizontal (X)", "${positionX.roundToInt()}%", positionX, 0f..100f, onPositionXChange)
            Spacer(Modifier.height(12.dp))
            SettingSlider("Vertical (Y)", "${positionY.roundToInt()}%", positionY, 0f..100f, onPositionYChange)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onCenterPosition,
                modifier = Modifier.fillMaxWidth().height(42.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElevatedCardSurface,
                    contentColor = Color.White
                )
            ) {
                Text("Center island", fontWeight = FontWeight.SemiBold)
            }
        }

        // ---- BEHAVIOR ----
        Spacer(Modifier.height(20.dp))
        SectionEyebrow("BEHAVIOR")
        Spacer(Modifier.height(10.dp))
        var autoCollapse by remember {
            mutableStateOf(preferences.getInt("expanded_autocollapse_secs", 4).toFloat())
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .glassSurface(RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            SettingSwitch(
                "Hide when idle",
                "Hide the island when nothing is running.",
                hideWhenIdle,
                onHideIdleChange
            )

            if (hideWhenIdle) {
                Spacer(Modifier.height(8.dp))
                IdleDurationSelector(idleDuration, onIdleDurationChange)
                Spacer(Modifier.height(10.dp))
            }

            SettingSwitch(
                "Hide in landscape",
                "Hide the island when the phone is rotated.",
                hideInLandscape,
                onHideLandscapeChange
            )

            var lockPosition by remember {
                mutableStateOf(preferences.getBoolean(IslandEventContract.KEY_LOCK_POSITION, false))
            }
            SettingSwitch(
                "Lock island position",
                "Keeps the island on its spot on the phone. Turn the phone sideways and it moves to the side edge as a vertical bar.",
                lockPosition
            ) {
                lockPosition = it
                preferences.edit().putBoolean(IslandEventContract.KEY_LOCK_POSITION, it).apply()
            }

            Spacer(Modifier.height(10.dp))
            SettingSlider(
                "Auto-shrink when expanded",
                if (autoCollapse.roundToInt() == 0) "Never" else "${autoCollapse.roundToInt()} s",
                autoCollapse,
                0f..15f
            ) {
                autoCollapse = it
                preferences.edit().putInt("expanded_autocollapse_secs", it.roundToInt()).apply()
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Touching the island keeps it open. 0 keeps it open until you tap.",
                color = Muted,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(10.dp))
        }

        // ---- ISLAND STYLE ----
        var animStyle by remember { mutableStateOf(AnimationPrefs.style(preferences)) }
        var animSpeed by remember { mutableStateOf(AnimationPrefs.speed(preferences)) }
        var animElastic by remember { mutableStateOf(AnimationPrefs.elastic(preferences)) }
        var animEq by remember { mutableStateOf(preferences.getBoolean(AnimationPrefs.KEY_EQUALIZER, true)) }
        var animShake by remember { mutableStateOf(preferences.getBoolean(AnimationPrefs.KEY_SHAKE, true)) }
        var animBlur by remember { mutableStateOf(preferences.getBoolean(AnimationPrefs.KEY_BLUR, false)) }
        var animReduce by remember { mutableStateOf(AnimationPrefs.reduce(preferences)) }
        var islandStyle by remember { mutableStateOf(IslandStyle.current(preferences)) }
        Spacer(Modifier.height(20.dp))
        SectionEyebrow("ISLAND STYLE")
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .glassSurface(RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                if (islandStyle == IslandStyle.HYPEROS)
                    "HyperOS: smooth motion with no bounce, accent glow, blur on change, HyperOS music and timer cards shown in a card below the status bar, and in Cards mode a round bubble beside the island. Sets size, corners and animation."
                else
                    "iOS: the original Dyna-Notch look. Resets size, corners and animation to the defaults.",
                color = Muted, fontSize = 12.sp, lineHeight = 16.sp
            )
            Spacer(Modifier.height(12.dp))
            val applyStyle: (Boolean) -> Unit = { hyper ->
                islandStyle = if (hyper) IslandStyle.HYPEROS else IslandStyle.IOS
                val geo = if (hyper) EventGeo(cw = 112f, ch = 32f, cr = 16f, ew = 340f, er = 32f) else EventGeo()
                val ids = (
                    enabledEvents.map { it.module.id } +
                        preferences.all.keys
                            .filter { it.startsWith("activity_") && it.endsWith("_geo_cw") }
                            .map { it.removePrefix("activity_").removeSuffix("_geo_cw") }
                    ).distinct()
                ids.forEach { id ->
                    val old = loadEventGeo(preferences, id)
                    saveEventGeo(preferences, id, geo.copy(eh = old.eh))
                }
                val reduce = AnimationPrefs.reduce(preferences)
                animStyle = 0
                animElastic = if (hyper) 0 else 1
                animSpeed = 1f
                if (hyper && !reduce) animBlur = true
                val ed = preferences.edit()
                ed.putString(IslandStyle.KEY, islandStyle)
                ed.putInt(AnimationPrefs.KEY_STYLE, 0)
                ed.putInt(AnimationPrefs.KEY_ELASTIC, if (hyper) 0 else 1)
                ed.putFloat(AnimationPrefs.KEY_SPEED, 1f)
                if (hyper && !reduce) ed.putBoolean(AnimationPrefs.KEY_BLUR, true)
                ed.apply()
                IslandOverlayService.notifySettingsChanged(context)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("iOS" to false, "HyperOS" to true).forEach { (label, hyper) ->
                    val on = (islandStyle == IslandStyle.HYPEROS) == hyper
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) Purple.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.06f))
                            .border(1.dp, if (on) Purple.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable { applyStyle(hyper) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (on) Color.White else Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // ---- GESTURES ----
        var gExpand by remember { mutableStateOf(preferences.getString(IslandGestures.KEY_EXPAND, IslandGestures.TAP) ?: IslandGestures.TAP) }
        var gHold by remember { mutableStateOf(preferences.getString(IslandGestures.KEY_HOLD, IslandGestures.STACK) ?: IslandGestures.STACK) }
        var gStackTap by remember { mutableStateOf(preferences.getBoolean(IslandGestures.KEY_STACK_ON_TAP, true)) }
        Spacer(Modifier.height(20.dp))
        SectionEyebrow("GESTURES")
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .glassSurface(RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text("Expand gesture", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            GestureSegment(
                options = listOf("One tap" to IslandGestures.TAP, "Long tap" to IslandGestures.LONG),
                selected = gExpand
            ) {
                gExpand = it
                preferences.edit().putString(IslandGestures.KEY_EXPAND, it).apply()
            }
            Spacer(Modifier.height(16.dp))
            Text("Hold the island", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (gExpand == IslandGestures.LONG) "Not used: with Long tap, holding opens the island."
                else "Stack all opens every active activity as separate cards (HyperOS).",
                color = Muted, fontSize = 12.sp, lineHeight = 16.sp
            )
            Spacer(Modifier.height(8.dp))
            GestureSegment(
                options = listOf("Stack all" to IslandGestures.STACK, "Open app" to IslandGestures.OPEN_APP, "None" to IslandGestures.NONE),
                selected = gHold
            ) {
                gHold = it
                preferences.edit().putString(IslandGestures.KEY_HOLD, it).apply()
            }
            Spacer(Modifier.height(8.dp))
            SettingSwitch(
                "Stack on tap",
                "HyperOS: a tap also stacks all activities when 2 or more are running. Off = a tap shows only the main one.",
                gStackTap
            ) {
                gStackTap = it
                preferences.edit().putBoolean(IslandGestures.KEY_STACK_ON_TAP, it).apply()
            }
        }

        // ---- ANIMATIONS ----
        Spacer(Modifier.height(20.dp))
        SectionEyebrow("ANIMATIONS")
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .glassSurface(RoundedCornerShape(22.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // tap-to-try preview
            var previewOpen by remember { mutableStateOf(false) }
            val pvDamp = when (animElastic) { 0 -> 1f; 2 -> 0.55f; else -> 0.8f }.let { if (animStyle == 1) it - 0.08f else it }
            val pvStiff = 380f * animSpeed * (if (animStyle == 2) 1.3f else 1f)
            val pvW by animateDpAsState(
                if (previewOpen) 250.dp else 96.dp,
                spring(pvDamp.coerceIn(0.4f, 1f), pvStiff.coerceAtLeast(120f)),
                label = "anim-pv-w"
            )
            val pvH by animateDpAsState(
                if (previewOpen) 70.dp else 28.dp,
                spring(pvDamp.coerceIn(0.4f, 1f), pvStiff.coerceAtLeast(120f)),
                label = "anim-pv-h"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0E1230))
                    .clickable { previewOpen = !previewOpen },
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .size(pvW, pvH)
                        .clip(RoundedCornerShape(minOf(pvH / 2, 30.dp)))
                        .background(Color.Black)
                )
                Text("Tap to try", color = Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp))
            }
            Spacer(Modifier.height(14.dp))

            @Composable
            fun ChipRow(items: List<String>, selected: Int, onPick: (Int) -> Unit) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items.forEachIndexed { i, label ->
                        val on = i == selected
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (on) Purple.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.06f))
                                .border(1.dp, if (on) Purple.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(12.dp))
                                .clickable { onPick(i) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = if (on) Color.White else Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Text("Expansion style", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            ChipRow(listOf("Smooth", "Bouncy", "Snappy"), animStyle) {
                animStyle = it
                preferences.edit().putInt(AnimationPrefs.KEY_STYLE, it).apply()
            }
            Spacer(Modifier.height(12.dp))
            SettingSlider("Speed", "${(animSpeed * 100f).roundToInt()}%", animSpeed, 0.6f..1.6f) {
                animSpeed = it
                preferences.edit().putFloat(AnimationPrefs.KEY_SPEED, it).apply()
            }
            Spacer(Modifier.height(6.dp))
            Text("Elasticity", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            ChipRow(listOf("None", "Light", "Strong"), animElastic) {
                animElastic = it
                preferences.edit().putInt(AnimationPrefs.KEY_ELASTIC, it).apply()
            }
            Spacer(Modifier.height(12.dp))
            SettingSwitch("Live equalizer", "Music and call bars dance. Off keeps them still and saves power.", animEq) {
                animEq = it
                preferences.edit().putBoolean(AnimationPrefs.KEY_EQUALIZER, it).apply()
            }
            SettingSwitch("Shake", "The island wiggles for new calls and notifications.", animShake) {
                animShake = it
                preferences.edit().putBoolean(AnimationPrefs.KEY_SHAKE, it).apply()
            }
            SettingSwitch(
                "Blur on change",
                if (android.os.Build.VERSION.SDK_INT >= 31) "Content blurs briefly when the island switches activity." else "Needs Android 12 or newer.",
                animBlur && android.os.Build.VERSION.SDK_INT >= 31
            ) {
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    animBlur = it
                    preferences.edit().putBoolean(AnimationPrefs.KEY_BLUR, it).apply()
                }
            }
            SettingSwitch("Reduce effects", "Turns off blur, equalizer and shake. Helps weaker phones.", animReduce) {
                animReduce = it
                preferences.edit().putBoolean(AnimationPrefs.KEY_REDUCE, it).apply()
            }
        }

        // ---- MULTITASKING ----
        Spacer(Modifier.height(20.dp))
        SectionEyebrow("MULTITASKING")
        Spacer(Modifier.height(10.dp))
        var multitaskStyle by remember { mutableStateOf(MultitaskStyle.read(preferences)) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .glassSurface(RoundedCornerShape(22.dp))
                .padding(12.dp)
        ) {
            MultitaskPreview(style = multitaskStyle)
            Spacer(Modifier.height(8.dp))
            val styles = listOf(
                Triple(MultitaskStyle.OFF, "Off", "Main only"),
                Triple(MultitaskStyle.APPLE, "Apple", "Split iOS"),
                Triple(MultitaskStyle.CIRCLE, "Circle", "Detached bubble"),
                Triple(MultitaskStyle.FLUID, "Fluid", "Touching bubble"),
                Triple(MultitaskStyle.FLUID_APP, "Fluid App", "Merged icon"),
                Triple(MultitaskStyle.CARDS, "Cards", "Tab + rotation")
            )
            styles.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { (id, title, subtitle) ->
                        val selected = multitaskStyle == id
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) Purple.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                .border(
                                    1.dp,
                                    if (selected) Purple else Color.Transparent,
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    multitaskStyle = id
                                    preferences.edit().putString(MultitaskStyle.KEY, id).apply()
                                    IslandOverlayService.notifySettingsChanged(context)
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                title,
                                color = if (selected) Purple else Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(subtitle, color = Muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "How extra running activities appear next to the main one. Tap a bubble to make it the main one.",
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onReset,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElevatedCardSurface,
                contentColor = Color.White
            )
        ) {
            Text("Reset customization", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun IdleDurationSelector(
    selectedDuration: Int,
    onDurationSelected: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ElevatedCardSurface)
            .padding(14.dp)
    ) {
        Text("Collapse delay", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            IDLE_DURATION_PRESETS.forEach { duration ->
                val selected = selectedDuration == duration
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) Purple.copy(alpha = 0.25f) else Color(0xFF222430))
                        .clickable { onDurationSelected(duration) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (duration == 0) "0s" else "${duration}s",
                        color = if (selected) Color.White else Muted,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun IOSSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (!enabled || !liquidControlsState.value) {
        IOSSwitchClassic(checked, onCheckedChange, modifier, enabled)
        return
    }

    // Kyant0 liquid glass toggle. Like the slider, its thumb samples a small backdrop that is a
    // SIBLING of the toggle, never the page layer it lives in.
    val cardBackdrop = rememberLayerBackdrop()
    val latestChecked = rememberUpdatedState(checked)

    Box(modifier = modifier.size(64.dp, 28.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .layerBackdrop(cardBackdrop)
                // Almost clear, so the glass card shows through (an opaque fill was a dark box).
                .background(Color.Transparent)
        )
        LiquidToggle(
            selected = { latestChecked.value },
            onSelect = onCheckedChange,
            backdrop = cardBackdrop,
            accentColor = ActiveGreen,
            trackColor = IOSInactiveTrack
        )
    }
}

@Composable
private fun IOSSwitchClassic(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) ActiveGreen else IOSInactiveTrack,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
        label = "ios-switch-track"
    )

    val thumbOffset by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 480f),
        label = "ios-switch-thumb"
    )

    Box(
        modifier = modifier
            .width(51.dp)
            .height(31.dp)
            .clip(CircleShape)
            .background(if (enabled) trackColor else trackColor.copy(alpha = 0.5f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled
            ) { onCheckedChange(!checked) }
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val maxOffset = maxWidth - 27.dp
            Box(
                modifier = Modifier
                    .offset(x = maxOffset * thumbOffset)
                    .size(27.dp)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

@Composable
private fun IOSSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (!enabled || !liquidControlsState.value) {
        IOSSliderClassic(value, onValueChange, valueRange, modifier, enabled)
        return
    }

    // Kyant0 liquid glass slider. Its glass thumb samples a small self-contained backdrop that is a
    // SIBLING of the slider (not the page layer), so the thumb never samples itself.
    val cardBackdrop = rememberLayerBackdrop()
    val span = valueRange.endInclusive - valueRange.start
    // State-backed so LiquidSlider (which reads it inside snapshotFlow) sees every new value.
    val latestValue = rememberUpdatedState(value)

    Box(modifier = modifier.fillMaxWidth().height(36.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .layerBackdrop(cardBackdrop)
                // Almost clear, so the glass card shows through (an opaque fill was a dark box).
                .background(Color.Transparent)
        )
        LiquidSlider(
            value = { latestValue.value },
            onValueChange = onValueChange,
            valueRange = valueRange,
            visibilityThreshold = (span / 1000f).coerceAtLeast(0.0001f),
            backdrop = cardBackdrop,
            modifier = Modifier.align(Alignment.Center),
            accentColor = Purple,
            trackColor = IOSInactiveTrack
        )
    }
}

@Composable
private fun IOSSliderClassic(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var isDragging by remember { mutableStateOf(false) }

    val normalizedValue = remember(value, valueRange) {
        ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
    }

    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.18f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "ios-slider-scale"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(enabled, valueRange) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = { offset ->
                        isDragging = true
                        val newPct = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(valueRange.start + newPct * (valueRange.endInclusive - valueRange.start))
                        tryAwaitRelease()
                        isDragging = false
                    }
                )
            }
            .pointerInput(enabled, valueRange) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, _ ->
                        change.consume()
                        val newPct = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onValueChange(valueRange.start + newPct * (valueRange.endInclusive - valueRange.start))
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val totalWidth = maxWidth
        val thumbRadius = 13.dp
        val availableTrackWidth = (totalWidth - thumbRadius * 2).coerceAtLeast(0.dp)
        val thumbOffset = thumbRadius + (availableTrackWidth * normalizedValue)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(if (enabled) IOSInactiveTrack else IOSInactiveTrack.copy(alpha = 0.4f))
        )

        Box(
            modifier = Modifier
                .width(thumbOffset)
                .height(6.dp)
                .clip(CircleShape)
                .background(if (enabled) Purple else Purple.copy(alpha = 0.4f))
        )

        Box(
            modifier = Modifier
                .offset(x = thumbOffset - thumbRadius)
                .size(thumbRadius * 2)
                .scale(thumbScale)
                .shadow(5.dp, CircleShape)
                .clip(CircleShape)
                .background(if (enabled) Color.White else Color.White.copy(alpha = 0.5f))
        )
    }
}

@Composable
private fun BlockedAppsDialog(
    selected: Set<String>,
    onChange: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val apps = remember {
        val pm = context.packageManager
        val launcher = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .filter { it.first != context.packageName }
            .sortedBy { it.second.lowercase() }
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF14151C))
                .border(1.dp, BorderHairline, RoundedCornerShape(22.dp))
                .padding(18.dp)
        ) {
            Text("Blocked apps", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("Notifications from these apps won't show on the island.", color = Muted, fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))
            androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.height(380.dp)) {
                items(apps.size) { index ->
                    val (pkg, label) = apps[index]
                    val on = pkg in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onChange(if (on) selected - pkg else selected + pkg) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        IOSSwitch(checked = on, onCheckedChange = { onChange(if (on) selected - pkg else selected + pkg) })
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Done",
                color = Purple,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.End)
                    .clickable { onDismiss() }
                    .padding(8.dp)
            )
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Spacer(Modifier.height(3.dp))
            Text(description, color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(14.dp))
        IOSSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text(valueText, color = Purple, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(4.dp))
        IOSSlider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

private fun moduleAccentFor(eventId: String): Color = when (eventId) {
    IslandEventContract.EVENT_CALLS,
    IslandEventContract.EVENT_CHARGING,
    IslandEventContract.EVENT_NAVIGATION -> ActiveGreen
    IslandEventContract.EVENT_RIDE,
    IslandEventContract.EVENT_PAYMENT -> ActiveGreen
    IslandEventContract.EVENT_SCREEN_RECORDING,
    IslandEventContract.EVENT_SPORTS -> DangerRed
    IslandEventContract.EVENT_DELIVERY,
    IslandEventContract.EVENT_FLIPPER -> OrangeAccent
    IslandEventContract.EVENT_FLIGHT,
    IslandEventContract.EVENT_SHAZAM -> ActionBlue
    IslandEventContract.EVENT_NOTIFICATIONS,
    IslandEventContract.EVENT_TRANSIT -> HyperCyan
    IslandEventContract.EVENT_BOOKING -> WarningAmber
    IslandEventContract.EVENT_MEDIA,
    IslandEventContract.EVENT_TIMER,
    IslandEventContract.EVENT_STOPWATCH -> WarningAmber
    IslandEventContract.EVENT_DOWNLOAD,
    IslandEventContract.EVENT_FILE_TRANSFER,
    IslandEventContract.EVENT_SCREEN_CAST -> HyperCyan
    IslandEventContract.EVENT_HOTSPOT -> HotspotTeal
    IslandEventContract.EVENT_UPDATE -> ActionBlue
    else -> Purple
}

/** Per-activity size overrides; null = automatic. Mirrors the keys the overlay service reads. */
/** The global Width/Height/Radius sliders win: drop per-activity (or preset) overrides of that field. */
private fun clearGeoOverrides(prefs: SharedPreferences, field: String) {
    val suffix = "_geo_$field"
    val keys = prefs.all.keys.filter { it.startsWith("activity_") && it.endsWith(suffix) }
    if (keys.isEmpty()) return
    prefs.edit().apply { keys.forEach { remove(it) } }.apply()
}

private data class EventGeo(
    val cw: Float? = null,
    val ch: Float? = null,
    val ew: Float? = null,
    val eh: Float? = null,
    val er: Float? = null,
    val cr: Float? = null
)

private fun loadEventGeo(prefs: SharedPreferences, id: String) = EventGeo(
    cw = IslandGeometry.override(prefs, id, IslandGeometry.CW),
    ch = IslandGeometry.override(prefs, id, IslandGeometry.CH),
    ew = IslandGeometry.override(prefs, id, IslandGeometry.EW),
    eh = IslandGeometry.override(prefs, id, IslandGeometry.EH),
    er = IslandGeometry.override(prefs, id, IslandGeometry.ER),
    cr = IslandGeometry.override(prefs, id, IslandGeometry.CR)
)

private fun saveEventGeo(prefs: SharedPreferences, id: String, geo: EventGeo) {
    prefs.edit()
        .putFloat(IslandGeometry.key(id, IslandGeometry.CW), geo.cw ?: 0f)
        .putFloat(IslandGeometry.key(id, IslandGeometry.CH), geo.ch ?: 0f)
        .putFloat(IslandGeometry.key(id, IslandGeometry.EW), geo.ew ?: 0f)
        .putFloat(IslandGeometry.key(id, IslandGeometry.EH), geo.eh ?: 0f)
        .putFloat(IslandGeometry.key(id, IslandGeometry.ER), geo.er ?: 0f)
        .putFloat(IslandGeometry.key(id, IslandGeometry.CR), geo.cr ?: 0f)
        .apply()
}

@Composable
private fun UnifiedIslandSurface(
    widthDp: Float,
    heightDp: Float,
    radiusDp: Float,
    expanded: Boolean,
    moduleSetting: ActivityModuleSettings?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    notchModeEnabled: Boolean = false,
    geo: EventGeo = EventGeo()
) {
    val event = moduleSetting?.module
    val eventId = event?.id ?: IslandEventContract.EVENT_NOTIFICATIONS
    val title = event?.title ?: "Live Activity"
    val symbol = event?.symbol ?: "✦"
    val modSize = (moduleSetting?.size ?: 1.0f).coerceIn(0.75f, 1.5f)
    val accent = moduleAccentFor(eventId)
    // Real shared renderer (same code as the overlay) when the module has one; mock otherwise.
    val live = hasLivePreview(eventId)

    val effectiveWidthDp = if (notchModeEnabled && !expanded) widthDp.coerceIn(30f, 260f) else widthDp
    val effectiveHeightDp = if (notchModeEnabled && !expanded) heightDp.coerceIn(24f, 44f) else heightDp

    // Expanded previews use the SAME geometry as the real overlay (per-module height).
    val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
    val targetWidth = if (expanded) {
        geo.ew?.coerceAtMost(screenWidthDp - 40f)
            ?: IslandGeometry.expandedWidthDp(screenWidthDp - 40f, effectiveWidthDp, false)
    } else geo.cw ?: effectiveWidthDp.coerceIn(30f, 340f)
    val targetHeight = if (expanded) {
        geo.eh ?: IslandGeometry.expandedHeightDp(eventId, false)
    } else geo.ch ?: effectiveHeightDp.coerceIn(30f, 190f)

    val animatedWidth by animateDpAsState(targetValue = targetWidth.dp, animationSpec = spring(0.84f, 380f), label = "w")
    val animatedHeight by animateDpAsState(targetValue = targetHeight.dp, animationSpec = spring(0.86f, 380f), label = "h")
    val animatedRadius by animateDpAsState(
        targetValue = when {
            expanded -> (geo.er ?: IslandGeometry.expandedRadiusDp(radiusDp)).dp
            notchModeEnabled -> radiusDp.coerceIn(8f, 26f).dp
            geo.cr != null -> geo.cr!!.coerceAtMost(targetHeight / 2f).dp
            else -> minOf(radiusDp, targetHeight / 2f).coerceIn(8f, 95f).dp
        },
        animationSpec = spring(0.88f, 420f),
        label = "r"
    )

    val surfaceShape = if (notchModeEnabled) {
        RoundedCornerShape(0.dp, 0.dp, animatedRadius, animatedRadius)
    } else {
        RoundedCornerShape(animatedRadius)
    }

    Column(
        modifier = modifier
            .widthIn(max = 360.dp)
            .width(animatedWidth)
            .height(animatedHeight)
            .clip(surfaceShape)
            .background(Color.Black)
            .border(1.dp, Color(0xFF232533), surfaceShape)
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (live) 0.dp else if (notchModeEnabled && !expanded) 16.dp else 12.dp,
                vertical = if (live) 0.dp else if (notchModeEnabled && !expanded) 4.dp else 10.dp
            ),
        horizontalAlignment = Alignment.Start
    ) {
        if (live) {
            IslandRendererHost(
                type = eventId,
                expanded = expanded,
                scale = modSize,
                notchMode = notchModeEnabled,
                modifier = Modifier.fillMaxSize(),
                compactWidthDp = targetWidth,
                compactHeightDp = targetHeight
            )
        } else if (!expanded) {
            CompactIslandLayout(eventId = eventId, symbol = symbol, accent = accent, modSize = modSize, narrow = targetWidth < 72f)
        } else {
            ExpandedActivityCardLayout(
                eventId = eventId,
                title = title,
                symbol = symbol,
                accent = accent,
                modSize = modSize,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun CompactIslandLayout(
    eventId: String,
    symbol: String,
    accent: Color,
    modSize: Float,
    narrow: Boolean = false
) {
    if (narrow) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier.size(20.dp).clip(CircleShape).background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                EventIcon(eventId, accent, size = 13.dp)
            }
        }
        return
    }
    val trailingBadge = when (eventId) {
        IslandEventContract.EVENT_MEDIA -> "♫"
        IslandEventContract.EVENT_CALLS -> "01:24"
        IslandEventContract.EVENT_TIMER -> "04:32"
        IslandEventContract.EVENT_STOPWATCH -> "00:34"
        IslandEventContract.EVENT_NAVIGATION -> "250m"
        IslandEventContract.EVENT_DOWNLOAD,
        IslandEventContract.EVENT_FILE_TRANSFER -> "68%"
        IslandEventContract.EVENT_DELIVERY -> "12m"
        IslandEventContract.EVENT_RIDE -> "3m"
        IslandEventContract.EVENT_SPORTS -> "2 - 1"
        IslandEventContract.EVENT_SCREEN_RECORDING -> "REC"
        IslandEventContract.EVENT_CHARGING,
        IslandEventContract.EVENT_BATTERY -> "85%"
        IslandEventContract.EVENT_HOTSPOT -> "2"
        IslandEventContract.EVENT_UPDATE -> "v1.4"
        else -> "● ● ●"
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                EventIcon(eventId, accent, size = (13f * modSize).coerceIn(11f, 16f).dp)
            }
            Spacer(Modifier.width(6.dp))
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent))
        }

        Text(
            trailingBadge,
            color = if (eventId == IslandEventContract.EVENT_SCREEN_RECORDING) DangerRed else Color.White,
            fontSize = (10f * modSize).coerceIn(8.5f, 12.5f).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ExpandedActivityCardLayout(
    eventId: String,
    title: String,
    symbol: String,
    accent: Color,
    modSize: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(17.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF171820), accent.copy(alpha = 0.11f))))
            .padding(11.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                EventIcon(eventId, accent, size = 22.dp)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    color = Color.White,
                    fontSize = (13.5f * modSize).coerceIn(11f, 16.5f).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Live module preview ($eventId)",
                    color = Muted,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }
        Text("● LIVE STATE READY", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun IslandPreview(
    width: Float,
    height: Float,
    radius: Float,
    notchModeEnabled: Boolean,
    expanded: Boolean,
    enabledEvents: List<ActivityModuleSettings>,
    onClick: () -> Unit
) {
    UnifiedIslandSurface(
        widthDp = width,
        heightDp = height,
        radiusDp = if (!expanded && !notchModeEnabled) minOf(radius, height / 2f) else radius,
        expanded = expanded,
        moduleSetting = enabledEvents.firstOrNull(),
        onClick = onClick,
        notchModeEnabled = notchModeEnabled
    )
}

@Composable
private fun EventsPage(
    openId: String?,
    onOpenIdChange: (String?) -> Unit,
    eventModules: List<ActivityModuleSettings>,
    islandWidth: Float,
    islandHeight: Float,
    islandRadius: Float,
    notchModeEnabled: Boolean,
    pageScroll: ScrollState,
    onEventChange: (ActivityModuleSettings) -> Unit
) {
    // null = the "All" chip (list), GEOMETRY_PAGE_ID = the global Geometry page, else an activity id.
    androidx.activity.compose.BackHandler(enabled = openId != null) { onOpenIdChange(null) }

    val onGeometryPage = openId == GEOMETRY_PAGE_ID
    val selected = eventModules.firstOrNull { it.module.id == openId }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (!onGeometryPage) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        selected?.module?.title ?: "Activities",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.35).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (selected != null) {
                            selected.module.description
                        } else {
                            "${eventModules.count { it.enabled }} of ${eventModules.size} activities enabled. Tap one to preview and tune it."
                        },
                        color = Muted,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selected != null) {
                    // On / off right where you are, no need to scroll to a card.
                    Spacer(Modifier.width(14.dp))
                    IOSSwitch(
                        checked = selected.enabled,
                        onCheckedChange = { onEventChange(selected.copy(enabled = it)) }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            ActivityChipStrip(
                modules = eventModules,
                selectedId = selected?.module?.id,
                onSelect = onOpenIdChange
            )
            Spacer(Modifier.height(14.dp))
        }

        AnimatedContent(
            targetState = openId,
            transitionSpec = {
                // Slide in the direction of the chip you tapped (All = 0, then left to right).
                val from = eventModules.indexOfFirst { m -> m.module.id == initialState } + 1
                val to = eventModules.indexOfFirst { m -> m.module.id == targetState } + 1
                val dir = if (to >= from) 1 else -1
                (androidx.compose.animation.slideInHorizontally(spring(dampingRatio = 0.82f, stiffness = 420f)) { w -> dir * w / 5 } +
                    fadeIn(tween(220)) +
                    androidx.compose.animation.scaleIn(initialScale = 0.96f, animationSpec = tween(260))) togetherWith
                    (androidx.compose.animation.slideOutHorizontally(tween(160)) { w -> -dir * w / 8 } + fadeOut(tween(120)))
            },
            label = "events-detail"
        ) { id ->
            val open = eventModules.firstOrNull { it.module.id == id }
            if (id == GEOMETRY_PAGE_ID) {
                GeometryPage(
                    eventModules = eventModules,
                    islandWidth = islandWidth,
                    islandHeight = islandHeight,
                    islandRadius = islandRadius,
                    pageScroll = pageScroll,
                    onClose = { onOpenIdChange(null) }
                )
            } else if (open == null) {
                EventsList(
                    eventModules = eventModules,
                    onOpen = { onOpenIdChange(it.module.id) },
                    onOpenGeometry = { onOpenIdChange(GEOMETRY_PAGE_ID) },
                    onToggle = onEventChange
                )
            } else {
                // One fresh detail per activity, so its pinned preview and sliders reset on every chip.
                key(open.module.id) {
                    EventDetail(
                        setting = open,
                        islandWidth = islandWidth,
                        islandHeight = islandHeight,
                        islandRadius = islandRadius,
                        notchModeEnabled = notchModeEnabled,
                        pageScroll = pageScroll,
                        onClose = { onOpenIdChange(null) },
                        onEventChange = onEventChange,
                        embedded = true
                    )
                }
            }
        }

        if (selected != null) {
            // Step to the neighbouring activity without scrolling back up to the chips.
            val index = eventModules.indexOfFirst { it.module.id == selected.module.id }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActivityStepPill(eventModules.getOrNull(index - 1), next = false, onSelect = onOpenIdChange)
                ActivityStepPill(eventModules.getOrNull(index + 1), next = true, onSelect = onOpenIdChange)
            }
        }
    }
}

@Composable
private fun RowScope.ActivityStepPill(
    setting: ActivityModuleSettings?,
    next: Boolean,
    onSelect: (String?) -> Unit
) {
    if (setting == null) {
        Spacer(Modifier.weight(1f))
        return
    }
    val accent = moduleAccentFor(setting.module.id)
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .weight(1f)
            .clip(shape)
            .glassSurface(shape)
            .clickable { onSelect(setting.module.id) }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        horizontalArrangement = if (next) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!next) {
            Text("‹", color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier.weight(1f, fill = false),
            horizontalAlignment = if (next) Alignment.End else Alignment.Start
        ) {
            Text(
                if (next) "NEXT" else "PREVIOUS",
                color = Muted,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            Text(
                setting.module.title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (next) {
            Spacer(Modifier.width(8.dp))
            Text("›", color = accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private const val ACTIVITY_CHIP_W = 78
private const val ACTIVITY_CHIP_GAP = 8

/** "All" plus one chip per activity. The selected chip scrolls to the start of the strip. */
@Composable
private fun ActivityChipStrip(
    modules: List<ActivityModuleSettings>,
    selectedId: String?,
    onSelect: (String?) -> Unit
) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current

    LaunchedEffect(selectedId) {
        val index = if (selectedId == null) 0 else modules.indexOfFirst { it.module.id == selectedId } + 1
        val step = with(density) { (ACTIVITY_CHIP_W + ACTIVITY_CHIP_GAP).dp.toPx() }
        scroll.animateScrollTo((index.coerceAtLeast(0) * step).roundToInt())
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            // Room for the selected chip's pop-scale and outline, which the scroll box would otherwise clip.
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(ACTIVITY_CHIP_GAP.dp)
    ) {
        ActivityChip(
            label = "All",
            accent = Purple,
            selected = selectedId == null,
            dimmed = false,
            onClick = { onSelect(null) }
        ) { tint ->
            Canvas(Modifier.size(20.dp)) {
                val gap = size.width * 0.16f
                val cell = (size.width - gap) / 2f
                for (row in 0..1) {
                    for (col in 0..1) {
                        drawRoundRect(
                            color = tint,
                            topLeft = Offset(col * (cell + gap), row * (cell + gap)),
                            size = androidx.compose.ui.geometry.Size(cell, cell),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(cell * 0.3f)
                        )
                    }
                }
            }
        }
        modules.forEach { setting ->
            ActivityChip(
                label = setting.module.title,
                accent = moduleAccentFor(setting.module.id),
                selected = selectedId == setting.module.id,
                dimmed = !setting.enabled,
                onClick = { onSelect(setting.module.id) }
            ) { tint ->
                EventIcon(setting.module.id, tint, size = 22.dp)
            }
        }
    }
}

@Composable
private fun ActivityChip(
    label: String,
    accent: Color,
    selected: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val tint = if (dimmed && !selected) Muted else accent
    val pop by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "chip-pop"
    )
    Column(
        modifier = Modifier
            .graphicsLayer { scaleX = pop; scaleY = pop }
            .width(ACTIVITY_CHIP_W.dp)
            .clip(shape)
            .glassSurface(shape)
            .then(
                if (selected) Modifier
                    .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.08f))))
                    .border(1.5.dp, accent, shape)
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(top = 10.dp, bottom = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = if (selected) 0.22f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            icon(tint)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            color = if (selected) Color.White else Muted,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun EventsList(
    eventModules: List<ActivityModuleSettings>,
    onOpen: (ActivityModuleSettings) -> Unit,
    onOpenGeometry: () -> Unit,
    onToggle: (ActivityModuleSettings) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        val geoCtx = androidx.compose.ui.platform.LocalContext.current
        val geoPrefs = remember(geoCtx) { geoCtx.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE) }
        ActiveSummaryCard(eventModules.count { it.enabled }, eventModules.size)
        GeometryRow(geometrySummary(geoPrefs, eventModules), onOpenGeometry)

        eventModules.groupBy { it.module.category }.forEach { (category, groupItems) ->
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).height(14.dp).clip(RoundedCornerShape(2.dp)).background(Purple))
                Spacer(Modifier.width(8.dp))
                SectionEyebrow(category.uppercase())
            }
            Spacer(Modifier.height(10.dp))
            val groupShape = RoundedCornerShape(26.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(groupShape)
                    .glassSurface(groupShape)
            ) {
                groupItems.forEachIndexed { index, setting ->
                    if (index > 0) {
                        Box(
                            Modifier
                                .padding(horizontal = 16.dp)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(BorderHairline.copy(alpha = 0.6f))
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(setting) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val accent = if (setting.enabled) moduleAccentFor(setting.module.id) else Muted
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(accent.copy(alpha = if (setting.enabled) 0.16f else 0.08f))
                                .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            EventIcon(setting.module.id, accent, size = 24.dp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                setting.module.title,
                                color = if (setting.enabled) Color.White else Muted,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                setting.module.description,
                                color = Muted,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Canvas(Modifier.size(12.dp)) {
                            val p = Path().apply {
                                moveTo(size.width * 0.3f, size.height * 0.1f)
                                lineTo(size.width * 0.8f, size.height * 0.5f)
                                lineTo(size.width * 0.3f, size.height * 0.9f)
                            }
                            drawPath(p, Muted, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                        Spacer(Modifier.width(10.dp))
                        IOSSwitch(checked = setting.enabled, onCheckedChange = { onToggle(setting.copy(enabled = it)) })
                    }
                }
            }
        }
    }
}

private const val GEOMETRY_PAGE_ID = "__geometry__"

/** Style presets: applied to every activity. Approximate looks, each activity can still be tuned. */
private val STYLE_PRESETS = listOf(
    "iOS" to EventGeo(cw = 126f, ch = 37f, cr = 18.5f, ew = 371f, er = 40f),
    "HyperOS" to EventGeo(cw = 112f, ch = 32f, cr = 16f, ew = 340f, er = 32f),
    "XOS" to EventGeo(cw = 130f, ch = 34f, cr = 14f, ew = 350f, er = 28f),
    "Honor" to EventGeo(cw = 150f, ch = 36f, cr = 18f, ew = 360f, er = 36f),
    "Auto" to EventGeo()
)

private fun sameStyle(a: EventGeo, b: EventGeo) =
    a.cw == b.cw && a.ch == b.ch && a.cr == b.cr && a.ew == b.ew && a.er == b.er

/** Name of the preset every activity currently matches, or null when sizes are mixed (Custom). */
private fun currentStylePreset(prefs: SharedPreferences, modules: List<ActivityModuleSettings>): String? {
    val geos = modules.map { loadEventGeo(prefs, it.module.id) }
    return STYLE_PRESETS.firstOrNull { (_, g) -> geos.all { sameStyle(it, g) } }?.first
}

/** Pill text for the Geometry row: the shared compact size, "Auto", or "Custom" when sizes differ. */
private fun geometrySummary(prefs: SharedPreferences, modules: List<ActivityModuleSettings>): String {
    val geos = modules.map { loadEventGeo(prefs, it.module.id) }
    val first = geos.firstOrNull() ?: return "Auto"
    if (geos.any { !sameStyle(it, first) }) return "Custom"
    val cw = first.cw
    val ch = first.ch
    return if (cw != null && ch != null) "${cw.roundToInt()} × ${ch.roundToInt()}" else "Auto"
}

@Composable
private fun ActiveSummaryCard(active: Int, total: Int) {
    val shape = RoundedCornerShape(22.dp)
    val green = Color(0xFF30D158)
    val frac = if (total > 0) active.toFloat() / total else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .glassSurface(shape)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("ACTIVE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Spacer(Modifier.height(2.dp))
                Text("$active / $total", color = green, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.size(10.dp).clip(CircleShape).background(green))
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.08f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(frac)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(green)
            )
        }
    }
}

@Composable
private fun GeometryRow(pill: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
            .clip(shape)
            .glassSurface(shape)
            .background(Brush.horizontalGradient(listOf(Purple.copy(alpha = 0.18f), Color.Transparent)))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Purple.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(22.dp)) {
                drawRoundRect(
                    color = Purple,
                    topLeft = Offset(0f, size.height * 0.22f),
                    size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.56f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height * 0.28f),
                    style = Stroke(width = 1.8.dp.toPx())
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Geometry", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                "Size, corner radius and presets",
                color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.08f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(pill, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        Canvas(Modifier.size(12.dp)) {
            val p = Path().apply {
                moveTo(size.width * 0.3f, size.height * 0.1f)
                lineTo(size.width * 0.8f, size.height * 0.5f)
                lineTo(size.width * 0.3f, size.height * 0.9f)
            }
            drawPath(p, Muted, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** One island shape drawn to scale (black capsule / card with a faint outline). */
@Composable
private fun ShapePreview(widthDp: Float, heightDp: Float, radiusDp: Float, scale: Float, label: String) {
    val shape = RoundedCornerShape((radiusDp * scale).dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size((widthDp * scale).dp, (heightDp * scale).dp)
                .clip(shape)
                .background(Color.Black)
                .border(1.dp, Color(0x33FFFFFF), shape)
        )
        Spacer(Modifier.height(6.dp))
        Text(label, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun GeometryPage(
    eventModules: List<ActivityModuleSettings>,
    islandWidth: Float,
    islandHeight: Float,
    islandRadius: Float,
    pageScroll: ScrollState,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    LaunchedEffect(Unit) { pageScroll.scrollTo(0) }
    var applied by remember { mutableStateOf(currentStylePreset(prefs, eventModules)) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(40.dp)
                    .clip(CircleShape)
                    .glassSurface(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(14.dp)) {
                    val w = 1.8.dp.toPx()
                    drawLine(Color.White, Offset(0f, 0f), Offset(size.width, size.height), strokeWidth = w, cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = w, cap = StrokeCap.Round)
                }
            }
            Text("Geometry", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(14.dp))

        // To-scale preview of what the chosen preset does to the compact and expanded island.
        val preset = STYLE_PRESETS.firstOrNull { it.first == applied }?.second
        EventCard {
            Text("Preview", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (applied == null) "Activities use different sizes right now."
                else "Drawn to scale. Auto keeps each activity's own size.",
                color = Muted, fontSize = 11.sp, lineHeight = 15.sp
            )
            if (applied != null) {
                Spacer(Modifier.height(14.dp))
                val cw = preset?.cw ?: islandWidth.coerceIn(30f, 340f)
                val ch = preset?.ch ?: islandHeight.coerceIn(30f, 190f)
                val cr = preset?.cr ?: minOf(islandRadius, ch / 2f)
                val ew = preset?.ew ?: 340f
                val er = preset?.er ?: 32f
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val scale = minOf(1f, maxWidth.value / ew)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ShapePreview(cw, ch, cr, scale, "Compact · ${cw.roundToInt()} × ${ch.roundToInt()} dp")
                        Spacer(Modifier.height(16.dp))
                        ShapePreview(ew, 120f, er, scale, "Expanded · ${ew.roundToInt()} dp wide")
                    }
                }
            }
        }

        EventCard {
            Text("Style preset", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Applies size and corner rounding to every activity. Approximate looks, tune each one after.",
                color = Muted, fontSize = 11.sp, lineHeight = 15.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                STYLE_PRESETS.forEach { (name, g) ->
                    val on = applied == name
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) Purple.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.06f))
                            .border(1.dp, if (on) Purple.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable {
                                eventModules.forEach { m ->
                                    val old = loadEventGeo(prefs, m.module.id)
                                    saveEventGeo(prefs, m.module.id, g.copy(eh = old.eh))
                                }
                                applied = name
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(name, color = if (on) Color.White else Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun EventCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .glassSurface(RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        content = content
    )
}

@Composable
private fun EventDetail(
    setting: ActivityModuleSettings,
    islandWidth: Float,
    islandHeight: Float,
    islandRadius: Float,
    notchModeEnabled: Boolean,
    pageScroll: ScrollState,
    onClose: () -> Unit,
    onEventChange: (ActivityModuleSettings) -> Unit,
    // True under the Activities chip strip: the chips and page title replace the close header.
    embedded: Boolean = false
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val module = setting.module
    val accent = moduleAccentFor(module.id)
    val density = LocalDensity.current
    var previewExpanded by remember(module.id) { mutableStateOf(false) }
    var autoCollapse by remember(module.id) {
        mutableIntStateOf(prefs.getInt(KEY_NOTIFICATION_AUTO_COLLAPSE_SECONDS, 3).coerceIn(2, 5))
    }
    val isRecorder = module.id == IslandEventContract.EVENT_SCREEN_RECORDING
    val recordingNow by ScreenRecordService.recording.collectAsState()
    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            ScreenRecordService.start(context, result.resultCode, data)
        }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        prefs.edit()
            .putInt(ScreenRecordService.PREF_AUDIO, if (granted) ScreenRecordService.AUDIO_MIC else ScreenRecordService.AUDIO_OFF)
            .apply()
    }
    var recMode by remember { mutableIntStateOf(prefs.getInt(ScreenRecordService.PREF_MODE, ScreenRecordService.MODE_BUILTIN)) }
    var recRes by remember { mutableIntStateOf(prefs.getInt(ScreenRecordService.PREF_RES, ScreenRecordService.RES_720)) }
    var recFps by remember { mutableIntStateOf(if (prefs.getInt(ScreenRecordService.PREF_FPS, 30) >= 60) 60 else 30) }
    var recQuality by remember { mutableIntStateOf(prefs.getInt(ScreenRecordService.PREF_QUALITY, ScreenRecordService.QUALITY_HIGH)) }
    var recAudio by remember { mutableIntStateOf(prefs.getInt(ScreenRecordService.PREF_AUDIO, ScreenRecordService.AUDIO_OFF)) }
    var notifAntiSpam by remember { mutableStateOf(prefs.getBoolean(IslandEventContract.KEY_NOTIF_ANTISPAM, false)) }
    var notifSuppress by remember { mutableStateOf(prefs.getBoolean(IslandEventContract.KEY_NOTIF_SUPPRESS, false)) }
    var blockedApps by remember { mutableStateOf(prefs.getStringSet(IslandEventContract.KEY_NOTIF_BLOCKED, emptySet()).orEmpty().toSet()) }
    var showBlockedPicker by remember { mutableStateOf(false) }
    var unlockScan by remember { mutableStateOf(prefs.getBoolean(IslandEventContract.KEY_UNLOCK_SCAN, true)) }
    var hotspotCount by remember { mutableStateOf(prefs.getBoolean(IslandEventContract.KEY_HOTSPOT_COUNT_COMPACT, true)) }
    var geo by remember(module.id) { mutableStateOf(loadEventGeo(prefs, module.id)) }
    // Save after the slider settles so the overlay isn't re-laid-out on every drag frame.
    LaunchedEffect(geo) {
        kotlinx.coroutines.delay(120)
        saveEventGeo(prefs, module.id, geo)
    }

    LaunchedEffect(module.id) { pageScroll.scrollTo(0) }

    // Pin the preview: translate it by the scroll offset once it would leave the screen.
    val pinY = WindowInsets.statusBars.getTop(density).toFloat() + with(density) { 8.dp.toPx() }
    var baseTop by remember { mutableFloatStateOf(-1f) }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (!embedded) {
            // Header: close + title
            Box(modifier = Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(40.dp)
                        .clip(CircleShape)
                        .glassSurface(CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.size(14.dp)) {
                        val w = 1.8.dp.toPx()
                        drawLine(Color.White, Offset(0f, 0f), Offset(size.width, size.height), strokeWidth = w, cap = StrokeCap.Round)
                        drawLine(Color.White, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = w, cap = StrokeCap.Round)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(module.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(module.category.uppercase(), color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        // Pinned block: wallpaper preview + Compact/Expanded
        // The solid backdrop is only needed while it is stuck to the top; at rest it showed as black corners.
        val previewPinned = baseTop >= 0f && pageScroll.value + pinY - baseTop > 1f
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(1f)
                .onGloballyPositioned {
                    if (baseTop < 0f) baseTop = it.positionInRoot().y + pageScroll.value
                }
                .graphicsLayer {
                    translationY = if (baseTop < 0f) 0f else maxOf(0f, pageScroll.value + pinY - baseTop)
                }
                .then(if (previewPinned) Modifier.background(Background) else Modifier)
                .padding(bottom = 10.dp)
        ) {
            val stripTarget = if (previewExpanded) (geo.eh ?: IslandGeometry.expandedHeightDp(module.id, false)) + 70f else 118f
            val stripHeight by animateDpAsState(stripTarget.dp, spring(0.86f, 380f), label = "strip")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stripHeight)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                androidx.compose.ui.graphics.lerp(Color(0xFF2B2160), accent, 0.22f),
                                Color(0xFF16204A),
                                androidx.compose.ui.graphics.lerp(Color(0xFF0E1230), accent, 0.10f)
                            )
                        )
                    )
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            ) {
                // status bar context
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("9:41", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("●●●", color = Color.White.copy(alpha = 0.6f), fontSize = 8.sp)
                }
                Box(modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)) {
                    if (setting.enabled) {
                        UnifiedIslandSurface(
                            widthDp = islandWidth,
                            heightDp = islandHeight,
                            radiusDp = islandRadius,
                            expanded = previewExpanded,
                            moduleSetting = setting,
                            onClick = { previewExpanded = !previewExpanded },
                            notchModeEnabled = notchModeEnabled,
                            geo = geo
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .width(islandWidth.coerceIn(116f, 240f).dp)
                                .height(islandHeight.coerceIn(26f, 56f).dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black)
                        )
                    }
                }
                Text(
                    if (!setting.enabled) "Off" else if (hasLivePreview(module.id)) "Live preview · actual size" else "Preview",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .glassSurface(RoundedCornerShape(14.dp))
                    .padding(3.dp)
            ) {
                listOf("Compact" to false, "Expanded" to true).forEach { (label, isExpanded) ->
                    val selected = previewExpanded == isExpanded
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) accent.copy(alpha = 0.30f) else Color.Transparent)
                            .border(1.dp, if (selected) accent.copy(alpha = 0.55f) else Color.Transparent, RoundedCornerShape(11.dp))
                            .clickable { previewExpanded = isExpanded }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            color = if (selected) Color.White else Muted,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Embedded: the on / off switch sits in the page header instead.
        if (!embedded) {
            EventCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) { EventIcon(module.id, accent, size = 22.dp) }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Enable Activity", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(module.category, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    }
                    IOSSwitch(checked = setting.enabled, onCheckedChange = { onEventChange(setting.copy(enabled = it)) })
                }
            }

        }

        EventCard {
            SettingSlider(
                "Size",
                "${(setting.size * 100f).roundToInt()}%",
                setting.size.coerceIn(0.75f, 1.5f),
                0.75f..1.5f
            ) { onEventChange(setting.copy(size = it)) }

            if (module.id == IslandEventContract.EVENT_NOTIFICATIONS) {
                Spacer(Modifier.height(14.dp))
                Text("Notification display time", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                Text("Time before the notification island collapses.", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4, 5).forEach { seconds ->
                        val selected = autoCollapse == seconds
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (selected) Purple.copy(alpha = 0.24f) else Color(0xFF222430))
                                .border(1.dp, if (selected) Purple.copy(alpha = 0.65f) else BorderHairline, RoundedCornerShape(11.dp))
                                .clickable {
                                    autoCollapse = seconds
                                    prefs.edit().putInt(KEY_NOTIFICATION_AUTO_COLLAPSE_SECONDS, seconds).apply()
                                    IslandOverlayService.notifySettingsChanged(context)
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${seconds}s",
                                color = if (selected) Color.White else Muted,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                SettingSwitch(
                    "Anti-spam filter",
                    "Ignore repeated messages and bursts from the same app.",
                    notifAntiSpam
                ) {
                    notifAntiSpam = it
                    prefs.edit().putBoolean(IslandEventContract.KEY_NOTIF_ANTISPAM, it).apply()
                }
                SettingSwitch(
                    "Suppress system notifications",
                    "Remove a notification from the shade once the island has shown it.",
                    notifSuppress
                ) {
                    notifSuppress = it
                    prefs.edit().putBoolean(IslandEventContract.KEY_NOTIF_SUPPRESS, it).apply()
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color(0xFF222430))
                        .clickable { showBlockedPicker = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Blocked apps", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            if (blockedApps.isEmpty()) "None. Tap to choose apps to ignore." else "${blockedApps.size} app(s) blocked",
                            color = Muted, fontSize = 11.sp
                        )
                    }
                    Text("›", color = Muted, fontSize = 20.sp)
                }
            }
        }

        if (showBlockedPicker) {
            BlockedAppsDialog(
                selected = blockedApps,
                onChange = {
                    blockedApps = it
                    prefs.edit().putStringSet(IslandEventContract.KEY_NOTIF_BLOCKED, it).apply()
                },
                onDismiss = { showBlockedPicker = false }
            )
        }

        if (isRecorder) {
            EventCard {
                RecChoice("Recorder", listOf("Dyna-Notch", "Phone's own"), recMode, accent) {
                    recMode = it
                    prefs.edit().putInt(ScreenRecordService.PREF_MODE, it).apply()
                }
                Text(
                    if (recMode == ScreenRecordService.MODE_BUILTIN)
                        "Dyna-Notch records the screen itself and saves to Movies/DynaNotch."
                    else
                        "Use your phone's own screen recorder. The island shows it while it records. Starting and stopping stays on the phone.",
                    color = Muted, fontSize = 11.sp
                )
            }
        }

        if (isRecorder && recMode == ScreenRecordService.MODE_BUILTIN) {
            // Start / stop
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (recordingNow) Color(0xFF2A2A30) else accent.copy(alpha = 0.85f))
                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .clickable {
                        if (recordingNow) {
                            ScreenRecordService.stop(context)
                        } else {
                            val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE)
                                    as android.media.projection.MediaProjectionManager
                            projectionLauncher.launch(manager.createScreenCaptureIntent())
                        }
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (recordingNow) "Stop Recording" else "Start Recording",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            EventCard {
                Text("Video & Audio Quality", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text("Saved to Movies/DynaNotch. Microphone audio only.", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(12.dp))
                RecChoice("Resolution", listOf("720p", "1080p", "Native"), recRes, accent) {
                    recRes = it
                    prefs.edit().putInt(ScreenRecordService.PREF_RES, it).apply()
                }
                RecChoice("Frame rate", listOf("30 FPS", "60 FPS"), if (recFps >= 60) 1 else 0, accent) {
                    recFps = if (it == 1) 60 else 30
                    prefs.edit().putInt(ScreenRecordService.PREF_FPS, recFps).apply()
                }
                RecChoice("Quality", listOf("Standard", "High", "Max"), recQuality, accent) {
                    recQuality = it
                    prefs.edit().putInt(ScreenRecordService.PREF_QUALITY, it).apply()
                }
                RecChoice("Audio", listOf("Off", "Microphone"), recAudio, accent) {
                    if (it == ScreenRecordService.AUDIO_MIC) {
                        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO
                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            recAudio = it
                            prefs.edit().putInt(ScreenRecordService.PREF_AUDIO, it).apply()
                        } else {
                            recAudio = it
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    } else {
                        recAudio = it
                        prefs.edit().putInt(ScreenRecordService.PREF_AUDIO, it).apply()
                    }
                }
            }
        }

        if (module.id == IslandEventContract.EVENT_UNLOCK) {
            EventCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Face scan animation", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "Visual only. Android doesn't tell apps when the face or fingerprint scan happens.",
                            color = Muted,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    IOSSwitch(
                        checked = unlockScan,
                        onCheckedChange = {
                            unlockScan = it
                            prefs.edit().putBoolean(IslandEventContract.KEY_UNLOCK_SCAN, it).apply()
                        }
                    )
                }
            }
        }

        if (module.id == IslandEventContract.EVENT_HOTSPOT) {
            EventCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Device count in compact", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "Shows how many devices are connected next to the icon. Only when your phone's hotspot notification reports it; otherwise the icon shows alone.",
                            color = Muted,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    IOSSwitch(
                        checked = hotspotCount,
                        onCheckedChange = {
                            hotspotCount = it
                            prefs.edit().putBoolean(IslandEventContract.KEY_HOTSPOT_COUNT_COMPACT, it).apply()
                        }
                    )
                }
            }
        }

        // Geometry & Sizes: one row with the current value in a pill; tap to open the presets and sliders.
        // The live preview above stays pinned, so changes are visible while dragging.
        var geoOpen by remember(module.id) { mutableStateOf(false) }
        val autoCw = islandWidth.coerceIn(30f, 340f)
        val autoCh = islandHeight.coerceIn(30f, 190f)
        val autoEh = IslandGeometry.expandedHeightDp(module.id, false)
        val autoEr = IslandGeometry.expandedRadiusDp(islandRadius)
        val autoEw = IslandGeometry.expandedWidthDp(
            androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 40f, islandWidth, false
        )
        val geoPill = if (previewExpanded) {
            if (geo.ew == null && geo.eh == null && geo.er == null) "Auto"
            else "${(geo.ew ?: autoEw).roundToInt()} dp"
        } else {
            if (geo.cw == null && geo.ch == null && geo.cr == null) "Auto"
            else "${(geo.cw ?: autoCw).roundToInt()} × ${(geo.ch ?: autoCh).roundToInt()}"
        }

        EventCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { geoOpen = !geoOpen },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.size(20.dp)) {
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(0f, size.height * 0.22f),
                            size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.56f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height * 0.28f),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Geometry & Sizes", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(
                        "Size, corner radius and presets",
                        color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF1A1B24))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(geoPill, color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Spacer(Modifier.width(8.dp))
                Canvas(Modifier.size(12.dp).graphicsLayer { rotationZ = if (geoOpen) 90f else 0f }) {
                    val chevron = Path().apply {
                        moveTo(size.width * 0.3f, size.height * 0.1f)
                        lineTo(size.width * 0.8f, size.height * 0.5f)
                        lineTo(size.width * 0.3f, size.height * 0.9f)
                    }
                    drawPath(chevron, Muted, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }

            if (geoOpen) {
                Spacer(Modifier.height(14.dp))
                Text(
                    if (previewExpanded) "Expanded island size for this activity." else "Compact island size for this activity.",
                    color = Muted,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(12.dp))

                val presets: List<Pair<String, EventGeo>> = if (previewExpanded) listOf(
                    "Default" to geo.copy(ew = null, eh = null, er = null),
                    "300 dp" to geo.copy(ew = 300f),
                    "340 dp" to geo.copy(ew = 340f),
                    "360 dp" to geo.copy(ew = 360f)
                ) else listOf(
                    "Default" to geo.copy(cw = null, ch = null),
                    "120 dp" to geo.copy(cw = 120f),
                    "150 dp" to geo.copy(cw = 150f),
                    "180 dp" to geo.copy(cw = 180f)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { (label, value) ->
                        val selected = if (previewExpanded) {
                            if (label == "Default") geo.ew == null && geo.eh == null && geo.er == null
                            else geo.ew == value.ew
                        } else {
                            if (label == "Default") geo.cw == null && geo.ch == null && geo.cr == null else geo.cw == value.cw
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) accent.copy(alpha = 0.28f) else Color(0xFF222430))
                                .border(1.dp, if (selected) accent.copy(alpha = 0.65f) else BorderHairline, RoundedCornerShape(50))
                                .clickable { geo = value }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                color = if (selected) Color.White else Muted,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))

                if (previewExpanded) {
                    GeoSlider("Expanded Width", geo.ew, autoEw, 200f..400f) { geo = geo.copy(ew = it) }
                    GeoSlider("Expanded Height", geo.eh, autoEh, 80f..260f) { geo = geo.copy(eh = it) }
                    GeoSlider("Expanded Rounding", geo.er, autoEr, 16f..60f) { geo = geo.copy(er = it) }
                } else {
                    GeoSlider("Compact Width", geo.cw, autoCw, 30f..260f) { geo = geo.copy(cw = it) }
                    GeoSlider("Compact Height", geo.ch, autoCh, 30f..60f) { geo = geo.copy(ch = it) }
                    GeoSlider("Compact Rounding", geo.cr, minOf(islandRadius, autoCh * 0.42f), 6f..40f) { geo = geo.copy(cr = it) }
                }
            }
        }

        InfoCard("About", module.description)
        Spacer(Modifier.height(12.dp))
        InfoCard("Requirements", module.requirement)

        // Reset this activity's size and geometry back to the defaults (tinted with its accent).
        Spacer(Modifier.height(12.dp))
        val atDefault = geo == EventGeo() && kotlin.math.abs(setting.size - module.defaultSize) < 0.005f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (atDefault) 0.45f else 1f)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                .clickable(enabled = !atDefault) {
                    geo = EventGeo()
                    onEventChange(setting.copy(size = module.defaultSize))
                }
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Reset ${module.title}", color = accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Puts this activity's size and geometry back to default.",
            color = Muted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun RecChoice(
    title: String,
    options: List<String>,
    selected: Int,
    accent: Color,
    onSelect: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { index, label ->
                val on = index == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (on) accent.copy(alpha = 0.28f) else Color(0xFF222430))
                        .border(1.dp, if (on) accent.copy(alpha = 0.65f) else BorderHairline, RoundedCornerShape(50))
                        .clickable { onSelect(index) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (on) Color.White else Muted,
                        fontSize = 11.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

/** Slider whose value is "Auto" (null) until the user drags it; shows the auto size as the start point. */
@Composable
private fun GeoSlider(
    title: String,
    value: Float?,
    autoValue: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    val shown = (value ?: autoValue).coerceIn(range.start, range.endInclusive)
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        SettingSlider(
            title,
            if (value == null) "Auto · ${shown.roundToInt()} dp" else "${shown.roundToInt()} dp",
            shown,
            range
        ) { onChange(it.roundToInt().toFloat()) }
    }
}

@Composable
private fun MultitaskPreview(style: String) {
    Box(
        modifier = Modifier
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF2B2160), Color(0xFF16204A), Color(0xFF0E1230)))),
        contentAlignment = Alignment.TopCenter
    ) {
        Canvas(Modifier.fillMaxWidth().height(92.dp)) {
            val dp = density
            val pillW = 116f * dp
            val pillH = 32f * dp
            val top = 14f * dp
            val pillX = (size.width - pillW) / 2f
            val accent = Color(0xFFFF9F0A)
            val round = androidx.compose.ui.geometry.CornerRadius(pillH / 2f)
            val pillSize = androidx.compose.ui.geometry.Size(pillW, pillH)

            if (style == MultitaskStyle.CARDS) {
                drawRoundRect(Color(0xFF2C2C2E), Offset(pillX + 14f * dp, top + pillH + 8f * dp), androidx.compose.ui.geometry.Size(pillW - 28f * dp, 9f * dp), androidx.compose.ui.geometry.CornerRadius(5f * dp))
                drawRoundRect(Color(0xFF1C1C1E), Offset(pillX, top + pillH + 2f * dp), androidx.compose.ui.geometry.Size(pillW, 9f * dp), androidx.compose.ui.geometry.CornerRadius(5f * dp))
            }

            drawRoundRect(Color.Black, Offset(pillX, top), pillSize, round)
            drawCircle(accent.copy(alpha = 0.9f), 6f * dp, Offset(pillX + 16f * dp, top + pillH / 2f))

            if (style != MultitaskStyle.OFF && style != MultitaskStyle.CARDS) {
                val d = pillH
                val gap = when (style) {
                    MultitaskStyle.APPLE -> 8f * dp
                    MultitaskStyle.CIRCLE -> 10f * dp
                    MultitaskStyle.FLUID -> -5f * dp
                    else -> -(d + 2f * dp)
                }
                val cx = pillX + pillW + gap + d / 2f
                val cy = top + pillH / 2f
                drawCircle(Color.Black, d / 2f, Offset(cx, cy))
                if (style == MultitaskStyle.CIRCLE) {
                    drawCircle(Color(0xFF34C759).copy(alpha = 0.7f), d / 2f - 1f * dp, Offset(cx, cy), style = Stroke(width = 2f * dp))
                } else {
                    drawCircle(Color.White.copy(alpha = 0.2f), d / 2f - 0.5f * dp, Offset(cx, cy), style = Stroke(width = 1f * dp))
                }
                drawCircle(Color(0xFF34C759), 5f * dp, Offset(cx, cy))
            }
        }
    }
}

@Composable
private fun SettingsPage(
    navStyle: String,
    onNavStyleChange: (String) -> Unit,
    useSideRail: Boolean,
    onUseSideRailChange: (Boolean) -> Unit,
    notchModeEnabled: Boolean,
    islandWidth: Float,
    islandHeight: Float,
    islandRadius: Float,
    hideWhenIdle: Boolean,
    hideInLandscape: Boolean,
    onOpenCustomize: () -> Unit,
    onRunSetup: () -> Unit,
    onReset: () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    var selectedLanguage by remember { mutableStateOf(preferences.getString(KEY_APP_LANGUAGE, "English") ?: "English") }
    var refreshRate by remember { mutableStateOf(IslandRefreshRate.read(preferences)) }
    var ignoreFpsLimit by remember { mutableStateOf(IslandRefreshRate.readIgnoreLimit(preferences)) }
    var settingsTab by remember { mutableIntStateOf(0) }

    // Highest refresh rate the display reports; faster options are shown but disabled.
    val maxDisplayHz = remember {
        try {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager
            dm.getDisplay(android.view.Display.DEFAULT_DISPLAY).supportedModes.maxOf { it.refreshRate }
        } catch (_: Exception) {
            60f
        }
    }

    val versionName = remember {
        try {
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            pkgInfo.versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Settings", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.35).sp)
        Spacer(Modifier.height(4.dp))
        Text("Island, performance, navigation and app preferences.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(20.dp))

        SettingsTabs(settingsTab) { settingsTab = it }
        Spacer(Modifier.height(18.dp))
        AnimatedContent(
            targetState = settingsTab,
            transitionSpec = {
                val dir = if (targetState >= initialState) 1 else -1
                (androidx.compose.animation.slideInHorizontally(spring(dampingRatio = 0.85f, stiffness = 400f)) { w -> dir * w / 6 } +
                    fadeIn(tween(220))) togetherWith
                    (androidx.compose.animation.slideOutHorizontally(tween(150)) { w -> -dir * w / 8 } + fadeOut(tween(110)))
            },
            label = "settings-tab"
        ) { tab ->
        Column(modifier = Modifier.fillMaxWidth()) {
        if (tab == 0) {
        // ---------------- ISLAND ----------------
        SectionEyebrow("ISLAND")
        Spacer(Modifier.height(9.dp))
        SettingsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsIconTile("◐", Purple)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Appearance", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${if (notchModeEnabled) "Notch mode" else "Island mode"} • ${islandWidth.roundToInt()}×${islandHeight.roundToInt()} dp • R${islandRadius.roundToInt()}",
                        color = Muted,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Purple.copy(alpha = 0.18f))
                        .clickable(onClick = onOpenCustomize)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text("Edit", color = Purple, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            SettingsDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsIconTile("☾", HyperCyan)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Visibility", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Hide when idle: ${if (hideWhenIdle) "On" else "Off"} • Hide in landscape: ${if (hideInLandscape) "On" else "Off"}",
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // ---------------- CONTROLS STYLE ----------------
        Spacer(Modifier.height(22.dp))
        SectionEyebrow("CONTROLS")
        Spacer(Modifier.height(9.dp))
        SettingsCard {
            Text("Sliders & switches", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(
                "Normal is lighter and smoother. Liquid Glass uses the glass thumb effect.",
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChoiceChip(
                    label = "Normal",
                    sub = "CLASSIC",
                    selected = !liquidControlsState.value,
                    enabled = true,
                    modifier = Modifier.weight(1f)
                ) {
                    liquidControlsState.value = false
                    preferences.edit().putBoolean(KEY_LIQUID_CONTROLS, false).apply()
                }
                ChoiceChip(
                    label = "Liquid Glass",
                    sub = "GLASS",
                    selected = liquidControlsState.value,
                    enabled = true,
                    modifier = Modifier.weight(1f)
                ) {
                    liquidControlsState.value = true
                    preferences.edit().putBoolean(KEY_LIQUID_CONTROLS, true).apply()
                }
            }
            Spacer(Modifier.height(14.dp))
            var demoOn by remember { mutableStateOf(true) }
            var demoValue by remember { mutableFloatStateOf(0.6f) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Preview", color = Muted, fontSize = 12.sp)
                IOSSwitch(checked = demoOn, onCheckedChange = { demoOn = it })
            }
            Spacer(Modifier.height(6.dp))
            IOSSlider(value = demoValue, onValueChange = { demoValue = it }, valueRange = 0f..1f)
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onRunSetup,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Purple.copy(alpha = 0.16f), contentColor = Purple)
        ) {
            Text("Run setup again (re-tune for this phone)", fontWeight = FontWeight.SemiBold)
        }

        // ---------------- NAVIGATION ----------------
        Spacer(Modifier.height(22.dp))
        SectionEyebrow("NAVIGATION")
        Spacer(Modifier.height(9.dp))
        SettingsCard {
            SettingSwitch(
                "Left pill navigation rail",
                "Switch between the bottom dock and the vertical pill rail.",
                useSideRail,
                onUseSideRailChange
            )
            SettingsDivider()
            Text("Bottom dock style", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(10.dp))
            val styles = listOf(
                NAV_STYLE_LIQUID_GLASS to "Liquid glass",
                NAV_STYLE_FROSTED_GLASS to "Frosted glass",
                NAV_STYLE_KYANT0_DOCK to "Kyant0 dock",
                NAV_STYLE_FULL_SOLID to "Full solid"
            )
            styles.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { (styleKey, label) ->
                        ChoiceChip(
                            label = label,
                            sub = null,
                            selected = navStyle == styleKey,
                            enabled = true,
                            modifier = Modifier.weight(1f)
                        ) {
                            onNavStyleChange(styleKey)
                            preferences.edit().putString(KEY_NAV_STYLE, styleKey).apply()
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        }
        if (tab == 1) {
        // ---------------- REFRESH RATE ----------------
        Spacer(Modifier.height(22.dp))
        SectionEyebrow("INTERFACE & REFRESH RATE")
        Spacer(Modifier.height(9.dp))
        SettingsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsIconTile("⚡", Purple)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Island Refresh Rate", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Limit island animations and physics to a target frame rate.",
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IslandRefreshRate.options.forEach { rate ->
                    val supported = rate == IslandRefreshRate.AUTO || rate <= maxDisplayHz + 1f
                    ChoiceChip(
                        label = if (rate == IslandRefreshRate.AUTO) "Auto" else rate.toString(),
                        sub = "FPS",
                        selected = refreshRate == rate,
                        enabled = supported && !ignoreFpsLimit,
                        modifier = Modifier.weight(1f)
                    ) {
                        refreshRate = rate
                        preferences.edit().putInt(IslandRefreshRate.KEY, rate).apply()
                        IslandOverlayService.notifySettingsChanged(context)
                    }
                }
            }
            SettingsDivider()
            SettingSwitch(
                "Ignore FPS limit",
                "No cap: run the island at your display's maximum refresh rate (${maxDisplayHz.roundToInt()} Hz here).",
                ignoreFpsLimit
            ) { enabled ->
                ignoreFpsLimit = enabled
                preferences.edit().putBoolean(IslandRefreshRate.KEY_IGNORE_LIMIT, enabled).apply()
                IslandOverlayService.notifySettingsChanged(context)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Auto follows your display (up to ${maxDisplayHz.roundToInt()} Hz here). Faster options your screen can't reach are disabled.",
                color = Muted,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }

        }
        if (tab == 2) {
        // ---------------- PREFERENCES ----------------
        Spacer(Modifier.height(14.dp))
        SectionEyebrow("PREFERENCES")
        Spacer(Modifier.height(9.dp))
        SettingsCard {
            Text("App language", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("English", "Filipino").forEach { lang ->
                    ChoiceChip(
                        label = lang,
                        sub = null,
                        selected = selectedLanguage == lang,
                        enabled = true,
                        modifier = Modifier.weight(1f)
                    ) {
                        selectedLanguage = lang
                        preferences.edit().putString(KEY_APP_LANGUAGE, lang).apply()
                    }
                }
            }
        }

        // ---------------- UPDATES ----------------
        Spacer(Modifier.height(22.dp))
        SectionEyebrow("UPDATES")
        Spacer(Modifier.height(9.dp))
        var updateCheckEnabled by remember { mutableStateOf(UpdateManager.isEnabled(context)) }
        val updateScope = rememberCoroutineScope()
        SettingsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Check for updates", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Looks for a new GitHub release while Dyna-Notch or the island is running, and shows it on the island. Nothing is installed without your OK.",
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                IOSSwitch(
                    checked = updateCheckEnabled,
                    onCheckedChange = {
                        updateCheckEnabled = it
                        UpdateManager.setEnabled(context, it)
                    }
                )
            }
            SettingsDivider()
            var cardStyle by remember { mutableStateOf(UpdateManager.cardStyle) }
            Text("Update card look", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UpdateManager.CARD_STYLE_NAMES.forEachIndexed { index, name ->
                    ChoiceChip(
                        label = name,
                        sub = null,
                        selected = cardStyle == index,
                        enabled = true,
                        modifier = Modifier.weight(1f)
                    ) {
                        cardStyle = index
                        UpdateManager.setCardStyle(context, index)
                        DemoActivities.trigger(context, IslandEventContract.EVENT_UPDATE)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Tap a look to preview it on the island.",
                color = Muted,
                fontSize = 12.sp
            )
            SettingsDivider()
            var intervalMin by remember { mutableStateOf(UpdateManager.intervalMinutes(context)) }
            Text("Check every", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(10.dp))
            UpdateManager.INTERVAL_OPTIONS_MIN.chunked(3).forEachIndexed { rowIndex, row ->
                if (rowIndex > 0) Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { m ->
                        ChoiceChip(
                            label = UpdateManager.intervalLabel(m),
                            sub = null,
                            selected = intervalMin == m,
                            enabled = updateCheckEnabled,
                            modifier = Modifier.weight(1f)
                        ) {
                            intervalMin = m
                            UpdateManager.setIntervalMinutes(context, m)
                        }
                    }
                }
            }
            SettingsDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    UpdateManager.status.ifBlank { "Installed: v$versionName" },
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                )
                Button(
                    onClick = {
                        if (UpdateManager.info != null && !UpdateManager.checking) {
                            UpdateManager.showDialog()
                        } else {
                            updateScope.launch { UpdateManager.check(context.applicationContext, manual = true) }
                        }
                    },
                    enabled = !UpdateManager.checking,
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Purple,
                        contentColor = Color.White,
                        disabledContainerColor = Purple.copy(alpha = 0.35f),
                        disabledContentColor = Color.White.copy(alpha = 0.7f)
                    )
                ) {
                    Text(
                        when {
                            UpdateManager.checking -> "Checking…"
                            UpdateManager.info != null -> "View update"
                            else -> "Check now"
                        },
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        }
        if (tab == 3) {
        // ---------------- COMMUNITY ----------------
        Spacer(Modifier.height(22.dp))
        SectionEyebrow("COMMUNITY")
        Spacer(Modifier.height(9.dp))
        SettingsCard {
            CommunityRow(
                title = "Telegram",
                subtitle = "Join the chat, get updates and send feedback.",
                accent = Color(0xFF2AABEE),
                kind = "telegram"
            ) { openCommunityLink(context, TELEGRAM_URL) }
            SettingsDivider()
            CommunityRow(
                title = "Discord",
                subtitle = "Hang out with the community and testers.",
                accent = Color(0xFF5865F2),
                kind = "discord"
            ) { openCommunityLink(context, DISCORD_URL) }
        }

        // ---------------- SUPPORT ----------------
        Spacer(Modifier.height(22.dp))
        SectionEyebrow("SUPPORT")
        Spacer(Modifier.height(9.dp))
        SettingsCard {
            CommunityRow(
                title = "Support the developer",
                subtitle = "Dyna-Notch is free. Donations keep it growing.",
                accent = Color(0xFFFF6FA8),
                kind = "heart"
            ) { openCommunityLink(context, SUPPORT_URL) }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Thank you @erythingss for helping improve Dyna-Notch!",
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 6.dp)
        )

        // ---------------- ABOUT ----------------
        Spacer(Modifier.height(22.dp))
        SectionEyebrow("ABOUT")
        Spacer(Modifier.height(9.dp))
        SettingsCard {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AnimatedDynaLogo(boxSize = 150.dp)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dyna Notch", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text("v$versionName", color = Purple, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(3.dp))
            Text(context.packageName, color = Muted, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                "Live activity overlay with Dynamic Island pill and Notch modes, media controls, turn-by-turn navigation and notification queueing.",
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            SettingsDivider()
            Text("Credits", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text("Designed and developed by KuysBen (Diamantes Studios) • Tested with Eryn", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(4.dp))
            Text("Backdrop shader & glass effects powered by Kyant0's Backdrop library.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        }

        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(KYANT_BACKDROP_URL)))
            },
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Purple, contentColor = Color.White)
        ) {
            Text("View Kyant0's Backdrop source", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                onReset()
                refreshRate = IslandRefreshRate.AUTO
                ignoreFpsLimit = false
                liquidControlsState.value = false
                preferences.edit().remove(KEY_LIQUID_CONTROLS).apply()
                preferences.edit().remove(MultitaskStyle.KEY).apply()
            },
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = DangerRed.copy(alpha = 0.14f),
                contentColor = DangerRed
            )
        ) {
            Text("Reset island settings", fontWeight = FontWeight.SemiBold)
        }
        }
        if (tab == 4) {
            TeamTab(versionName)
            Spacer(Modifier.height(22.dp))
            SectionEyebrow("JOIN US")
            Spacer(Modifier.height(9.dp))
            SettingsCard {
                CommunityRow(
                    title = "Telegram",
                    subtitle = "Join the chat, get updates and send feedback.",
                    accent = Color(0xFF2AABEE),
                    kind = "telegram"
                ) { openCommunityLink(context, TELEGRAM_URL) }
                SettingsDivider()
                CommunityRow(
                    title = "Discord",
                    subtitle = "Hang out with the community and testers.",
                    accent = Color(0xFF5865F2),
                    kind = "discord"
                ) { openCommunityLink(context, DISCORD_URL) }
            }
        }
        }
        }
    }
}

private data class TeamMember(
    val name: String,
    val note: String,
    val chips: List<String>,
    val avatar: Int? = null // e.g. R.drawable.avatar_kuysben
)

@Composable
private fun TeamAvatar(name: String, size: Dp, tint: Color, avatar: Int? = null, solid: Boolean = false) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (solid) tint else tint.copy(alpha = 0.30f))
            .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (avatar != null) {
            Image(
                painter = painterResource(avatar),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
        }
    }
}

@Composable
private fun TeamRow(m: TeamMember, tint: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TeamAvatar(m.name, 46.dp, tint, m.avatar)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(m.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(m.note, color = Muted, fontSize = 12.sp)
            if (m.chips.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    m.chips.forEach { chip ->
                        Text(
                            chip,
                            color = tint,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(tint.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamTab(versionName: String) {
    // Edit these lists to add people.
    val core = listOf(
        TeamMember("KuysBen", "Diamantes Studios", listOf("Founder", "Developer", "Designer"), avatar = R.drawable.avatar_kuysben)
    )
    val testers = listOf(
        TeamMember("Eryn", "Finds bugs and sends feedback", listOf("Beta"), avatar = R.drawable.avatar_eryn)
    )
    val all = core + testers

    Text("Team", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    Text("The people behind Dyna-Notch", color = Muted, fontSize = 13.sp)
    Spacer(Modifier.height(14.dp))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF5B3FD6), Purple, Color(0xFFB45CE0))))
            .padding(20.dp)
    ) {
        Text("SMALL TEAM \u00B7 BIG LOVE", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(6.dp))
        Text("Built with love by a tiny team", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp)
        Spacer(Modifier.height(4.dp))
        Text("Every pixel and animation comes from these people.", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            all.forEachIndexed { i, m ->
                Box(modifier = Modifier.offset(x = (-10 * i).dp)) { TeamAvatar(m.name, 40.dp, Color(0xFF4B2FB8), m.avatar, solid = true) }
            }
            Spacer(Modifier.width((10 * (all.size - 1).coerceAtLeast(0) + 6).dp))
            Text(
                "${all.size} members",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.22f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }

    Spacer(Modifier.height(22.dp))
    SectionEyebrow("CORE TEAM")
    Spacer(Modifier.height(9.dp))
    SettingsCard { core.forEach { TeamRow(it, Purple) } }

    Spacer(Modifier.height(22.dp))
    SectionEyebrow("BETA TESTERS")
    Spacer(Modifier.height(9.dp))
    SettingsCard { testers.forEach { TeamRow(it, ActionBlue) } }

    Spacer(Modifier.height(18.dp))
    Text(
        "Made with \u2665 by Diamantes Studios\nVersion v$versionName",
        color = Muted,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun GestureSegment(options: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (label, value) ->
            val on = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (on) Purple.copy(alpha = 0.35f) else Color.Transparent)
                    .clickable { onPick(value) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = if (on) Color.White else Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SettingsTabs(selected: Int, onPick: (Int) -> Unit) {
    val labels = listOf("Look", "Speed", "App", "About", "Team")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(RoundedCornerShape(18.dp))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) Purple.copy(alpha = 0.30f) else Color.Transparent)
                    .clickable { onPick(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = if (on) Color.White else Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .glassSurface(RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        content = content
    )
}

private fun openCommunityLink(context: Context, url: String) {
    if (url.contains("REPLACE_ME")) {
        android.widget.Toast.makeText(context, "Link not set yet", android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, "Couldn't open the link", android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun CommunityRow(
    title: String,
    subtitle: String,
    accent: Color,
    kind: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(22.dp)) {
                val s = size.minDimension / 24f
                fun Path.m(x: Float, y: Float) = moveTo(x * s, y * s)
                fun Path.l(x: Float, y: Float) = lineTo(x * s, y * s)
                if (kind == "telegram") {
                    // paper plane
                    drawPath(
                        Path().apply {
                            m(21.2f, 3.4f); l(2.8f, 10.6f); l(8.2f, 12.8f); l(10.4f, 19.6f)
                            l(13.4f, 15.4f); l(18.2f, 19.2f); close()
                        },
                        accent
                    )
                    drawLine(Color.Black.copy(alpha = 0.35f), Offset(8.2f * s, 12.8f * s), Offset(21.2f * s, 3.4f * s), strokeWidth = 1.2f * s)
                } else if (kind == "heart") {
                    drawPath(
                        Path().apply {
                            m(12f, 21f)
                            cubicTo(7f * s, 14f * s, 2f * s, 12f * s, 2f * s, 8f * s)
                            cubicTo(2f * s, 4.5f * s, 6.5f * s, 3f * s, 9f * s, 5f * s)
                            cubicTo(10.5f * s, 6.2f * s, 11.5f * s, 7.2f * s, 12f * s, 8.2f * s)
                            cubicTo(12.5f * s, 7.2f * s, 13.5f * s, 6.2f * s, 15f * s, 5f * s)
                            cubicTo(17.5f * s, 3f * s, 22f * s, 4.5f * s, 22f * s, 8f * s)
                            cubicTo(22f * s, 12f * s, 17f * s, 14f * s, 12f * s, 21f * s)
                            close()
                        },
                        accent
                    )
                } else {
                    // game controller (Discord-style)
                    drawRoundRect(
                        accent,
                        topLeft = Offset(2.6f * s, 5.6f * s),
                        size = androidx.compose.ui.geometry.Size(18.8f * s, 13.4f * s),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.5f * s)
                    )
                    drawCircle(Color.Black.copy(alpha = 0.55f), 1.9f * s, Offset(8.6f * s, 12.4f * s))
                    drawCircle(Color.Black.copy(alpha = 0.55f), 1.9f * s, Offset(15.4f * s, 12.4f * s))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(8.dp))
        Canvas(Modifier.size(12.dp)) {
            val p = Path().apply {
                moveTo(size.width * 0.3f, size.height * 0.1f)
                lineTo(size.width * 0.8f, size.height * 0.5f)
                lineTo(size.width * 0.3f, size.height * 0.9f)
            }
            drawPath(p, Muted, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun SettingsIconTile(symbol: String, tint: Color) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = tint, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingsDivider() {
    Spacer(Modifier.height(12.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(BorderHairline.copy(alpha = 0.7f))
    )
    Spacer(Modifier.height(12.dp))
}

/** Selectable tile used for refresh rate, dock style and language. */
@Composable
private fun ChoiceChip(
    label: String,
    sub: String?,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.38f)
            .clip(shape)
            .background(if (selected) Purple.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Purple else BorderHairline,
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            label,
            color = if (selected) Purple else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        if (sub != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                sub,
                color = if (selected) Purple.copy(alpha = 0.8f) else Muted,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun LanguageOption(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(if (selected) Purple.copy(alpha = 0.16f) else Color(0xFF20222D))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, modifier = Modifier.weight(1f), color = Color.White, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
        if (selected) Text("✓", color = Purple, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InfoCard(title: String, description: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .glassSurface(RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        if (description.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            Text(description, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun SectionEyebrow(text: String) {
    Text(text = text, modifier = Modifier.fillMaxWidth(), color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
}

@Composable
private fun FloatingGlassNavigation(
    selectedPage: String,
    onPageSelected: (String) -> Unit,
    backdrop: Backdrop,
    navStyle: String,
    modifier: Modifier = Modifier
) {
    val useFrostedGlass = navStyle == NAV_STYLE_FROSTED_GLASS
    val useKyant0Dock = navStyle == NAV_STYLE_KYANT0_DOCK
    val useFullSolid = navStyle == NAV_STYLE_FULL_SOLID
    val selectedIndex = NavigationPages.indexOf(selectedPage).coerceAtLeast(0)
    val tabsBackdrop = rememberLayerBackdrop()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    if (useKyant0Dock) {
        LiquidBottomTabs(
            selectedTabIndex = { selectedIndex },
            onTabSelected = { index -> NavigationPages.getOrNull(index)?.let(onPageSelected) },
            backdrop = backdrop,
            tabsCount = NavigationPages.size,
            modifier = modifier.height(64.dp)
        ) {
            NavigationPages.forEach { page ->
                val selected = selectedPage == page
                val iconColor by animateColorAsState(if (selected) Purple else Color.White.copy(alpha = 0.75f), label = "c")
                val iconScale by animateFloatAsState(if (selected) 1.08f else 1f, spring(0.72f, 450f), label = "s")
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(CircleShape)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPageSelected(page) },
                    contentAlignment = Alignment.Center
                ) {
                    NavPageIcon(page = page, tint = iconColor, modifier = Modifier.size(23.dp).scale(iconScale))
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier = modifier.height(62.dp)) {
        val horizontalPadding = 4.dp
        val verticalPadding = 4.dp
        val innerWidth = (maxWidth - horizontalPadding * 2).coerceAtLeast(0.dp)
        val tabWidth = innerWidth / NavigationPages.size
        val tabWidthPx = with(density) { tabWidth.toPx().coerceAtLeast(1f) }
        val horizontalInsetPx = with(density) { horizontalPadding.toPx() }
        val animatedIndex = remember { Animatable(selectedIndex.toFloat()) }

        LaunchedEffect(selectedIndex) {
            if (animatedIndex.value != selectedIndex.toFloat()) {
                animatedIndex.animateTo(selectedIndex.toFloat(), spring(0.78f, 460f))
            }
        }

        val combinedBackdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(20.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    when {
                        useFullSolid -> Color(0xFF141620)
                        useFrostedGlass -> Color(0xFF1A1C27).copy(alpha = 0.84f)
                        else -> Color(0xFF14151D).copy(alpha = 0.72f)
                    }
                )
                .pointerInput(tabWidthPx, selectedPage) {
                    detectDragGestures(
                        onDrag = { change, _ ->
                            change.consume()
                            val pos = ((change.position.x - horizontalInsetPx - tabWidthPx / 2f) / tabWidthPx)
                                .coerceIn(0f, NavigationPages.lastIndex.toFloat())
                            scope.launch { animatedIndex.snapTo(pos) }
                        },
                        onDragEnd = {
                            scope.launch {
                                val target = animatedIndex.value.roundToInt().coerceIn(0, NavigationPages.lastIndex)
                                animatedIndex.animateTo(target.toFloat(), spring(0.74f, 500f))
                                onPageSelected(NavigationPages[target])
                            }
                        }
                    )
                }
        ) {
            if (!useFullSolid) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { CircleShape },
                            effects = {
                                if (!useFrostedGlass) vibrancy()
                                blur(if (useFrostedGlass) 18.dp.toPx() else 14.dp.toPx())
                                if (!useFrostedGlass) lens(7.dp.toPx(), 9.dp.toPx(), chromaticAberration = false)
                            },
                            highlight = { Highlight.Default },
                            onDrawSurface = { drawRect(Color(0xFF181922).copy(alpha = 0.50f)) }
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                        .alpha(0f)
                        .layerBackdrop(tabsBackdrop)
                ) {
                    NavigationPages.forEach { Box(Modifier.weight(1f).fillMaxHeight()) }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding)
                    .offset(x = tabWidth * animatedIndex.value)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (useFullSolid) Color(0xFF252838) else Color.White.copy(alpha = 0.14f))
                    .then(
                        if (!useFullSolid && !useFrostedGlass) {
                            Modifier.drawBackdrop(
                                backdrop = combinedBackdrop,
                                shape = { CircleShape },
                                effects = { lens(5.dp.toPx(), 7.dp.toPx(), chromaticAberration = false) },
                                highlight = { Highlight.Default },
                                onDrawSurface = { drawRect(Color.White.copy(alpha = 0.12f)) }
                            )
                        } else Modifier
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavigationPages.forEach { page ->
                    val selected = selectedPage == page
                    val iconColor by animateColorAsState(if (selected) Purple else Color.White.copy(alpha = 0.72f), label = "ic")
                    val tabSrc = remember { MutableInteractionSource() }
                    val tabPressed by tabSrc.collectIsPressedAsState()
                    val iconScale by animateFloatAsState(
                        if (tabPressed) 0.86f else if (selected) 1.1f else 1f,
                        spring(0.6f, 520f),
                        label = "is"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(interactionSource = tabSrc, indication = null) { onPageSelected(page) },
                        contentAlignment = Alignment.Center
                    ) {
                        NavPageIcon(page = page, tint = iconColor, modifier = Modifier.size(23.dp).scale(iconScale))
                    }
                }
            }
        }
    }
}

@Composable
private fun NavPageIcon(
    page: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.105f

        when (page) {
            "Home" -> {
                val path = Path().apply {
                    moveTo(w * 0.50f, h * 0.13f)
                    lineTo(w * 0.88f, h * 0.44f)
                    lineTo(w * 0.82f, h * 0.44f)
                    lineTo(w * 0.82f, h * 0.85f)
                    lineTo(w * 0.59f, h * 0.85f)
                    lineTo(w * 0.59f, h * 0.58f)
                    lineTo(w * 0.41f, h * 0.58f)
                    lineTo(w * 0.41f, h * 0.85f)
                    lineTo(w * 0.18f, h * 0.85f)
                    lineTo(w * 0.18f, h * 0.44f)
                    lineTo(w * 0.12f, h * 0.44f)
                    close()
                }
                drawPath(path = path, color = tint)
            }

            "Customize" -> {
                val lineYs = listOf(h * 0.25f, h * 0.50f, h * 0.75f)
                val thumbXs = listOf(w * 0.66f, w * 0.34f, w * 0.62f)
                lineYs.forEachIndexed { idx, y ->
                    drawLine(
                        color = tint.copy(alpha = 0.65f),
                        start = Offset(w * 0.16f, y),
                        end = Offset(w * 0.84f, y),
                        strokeWidth = strokeWidth * 0.85f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = tint, radius = w * 0.115f, center = Offset(thumbXs[idx], y))
                }
            }

            "Events" -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.15f, h * 0.18f),
                    size = Size(w * 0.70f, h * 0.27f),
                    cornerRadius = CornerRadius(w * 0.11f, w * 0.11f)
                )
                drawRoundRect(
                    color = tint.copy(alpha = 0.78f),
                    topLeft = Offset(w * 0.15f, h * 0.53f),
                    size = Size(w * 0.46f, h * 0.29f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                )
                drawCircle(color = tint.copy(alpha = 0.9f), radius = w * 0.145f, center = Offset(w * 0.745f, h * 0.675f))
            }

            else -> {
                val cx = w * 0.50f
                val cy = h * 0.50f
                val outerR = w * 0.34f
                val innerR = w * 0.24f
                val teeth = 8
                for (i in 0 until teeth) {
                    val angle = (i * (2.0 * PI / teeth)).toFloat()
                    drawLine(
                        color = tint,
                        start = Offset(cx + cos(angle) * innerR, cy + sin(angle) * innerR),
                        end = Offset(cx + cos(angle) * (outerR + w * 0.04f), cy + sin(angle) * (outerR + w * 0.04f)),
                        strokeWidth = strokeWidth * 1.45f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(color = tint, radius = outerR * 0.76f, center = Offset(cx, cy), style = Stroke(width = strokeWidth * 1.15f, join = StrokeJoin.Round))
                drawCircle(color = tint, radius = w * 0.10f, center = Offset(cx, cy))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DynaNotchPreview() {
    DynaNotchTheme {
        DynaNotchApp()
    }
}

@Composable
private fun Modifier.androidx_hscroll(): Modifier =
    this.then(Modifier.horizontalScroll(rememberScrollState()))
