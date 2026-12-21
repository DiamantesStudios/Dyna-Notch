package com.diamantes_lab.dyna_notch

import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class DynaTab(val label: String) {
    HOME("Home"),
    CUSTOMIZE("Customize"),
    EVENTS("Events"),
    SETTINGS("Settings")
}

private val BgCanvas = Color(0xFF0A0A0F)
private val CardSurface = Color(0xFF14151E)
private val RailSurface = Color(0xFF12131B)
private val BorderHairline = Color(0xFF242636)
private val AccentViolet = Color(0xFF6C5CE7)
private val AccentLavender = Color(0xFF9B7BFF)
private val AccentBlue = Color(0xFF2B7FFF)
private val AccentGreen = Color(0xFF30D158)
private val TextMuted = Color(0xFF8E8E99)

@Composable
fun DynaNotchRedesignScreen(
    preferences: SharedPreferences,
    serviceConnected: Boolean,
    onToggleService: () -> Unit,
    onGrantPermissions: () -> Unit,
    onPreviewActivity: () -> Unit,
    onSettingChanged: () -> Unit = {}
) {
    var selectedTab by remember { mutableStateOf(DynaTab.HOME) }
    var revealed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        revealed = true
    }

    val logoScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.76f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 500f),
        label = "mochy_logo_scale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "mochy_alpha"
    )
    val contentOffsetY by animateDpAsState(
        targetValue = if (revealed) 0.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 460f),
        label = "mochy_offset_y"
    )

    var notchEnabled by remember {
        mutableStateOf(preferences.getBoolean(IslandEventContract.KEY_NOTCH_MODE_ENABLED, false))
    }
    var islandWidth by remember {
        mutableFloatStateOf(preferences.getFloat("island_width", 132f).coerceIn(30f, 340f))
    }
    var islandHeight by remember {
        mutableFloatStateOf(preferences.getFloat("island_height", 36f).coerceIn(30f, 190f))
    }
    var islandRadius by remember {
        mutableFloatStateOf(preferences.getFloat("island_radius", 32f).coerceIn(10f, 80f))
    }
    var hideWhenIdle by remember {
        mutableStateOf(preferences.getBoolean(IslandEventContract.KEY_HIDE_IDLE, false))
    }
    var hideInLandscape by remember {
        mutableStateOf(preferences.getBoolean("hide_in_landscape", false))
    }

    fun syncPrefsAndNotify() {
        notchEnabled = preferences.getBoolean(IslandEventContract.KEY_NOTCH_MODE_ENABLED, false)
        onSettingChanged()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCanvas)
            .alpha(contentAlpha)
            .offset(y = contentOffsetY)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .width(52.dp)
                    .align(Alignment.CenterVertically)
                    .clip(RoundedCornerShape(28.dp))
                    .background(RailSurface)
                    .border(1.dp, BorderHairline, RoundedCornerShape(28.dp))
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DynaTab.entries.forEach { tab ->
                    val active = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) AccentViolet else Color.Transparent)
                            .clickable { selectedTab = tab },
                        contentAlignment = Alignment.Center
                    ) {
                        DynaTabIcon(
                            tab = tab,
                            tint = if (active) Color.White else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dyna notch",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Your island, Your experience",
                            color = TextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .scale(logoScale)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(AccentViolet, AccentLavender)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✦",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(180)) togetherWith
                                fadeOut(animationSpec = tween(140))
                    },
                    modifier = Modifier.weight(1f),
                    label = "tab_content"
                ) { currentTab ->
                    when (currentTab) {
                        DynaTab.HOME -> HomeTabContent(
                            serviceConnected = serviceConnected,
                            notchEnabled = notchEnabled,
                            onPreviewActivity = onPreviewActivity,
                            onToggleService = onToggleService,
                            onGrantPermissions = onGrantPermissions,
                            onOpenCustomize = { selectedTab = DynaTab.CUSTOMIZE }
                        )

                        DynaTab.CUSTOMIZE -> CustomizeTabContent(
                            preferences = preferences,
                            islandWidth = islandWidth,
                            onWidthChange = {
                                islandWidth = it
                                preferences.edit().putFloat("island_width", it).apply()
                                syncPrefsAndNotify()
                            },
                            islandHeight = islandHeight,
                            onHeightChange = {
                                islandHeight = it
                                preferences.edit().putFloat("island_height", it).apply()
                                syncPrefsAndNotify()
                            },
                            islandRadius = islandRadius,
                            onRadiusChange = {
                                islandRadius = it
                                preferences.edit().putFloat("island_radius", it).apply()
                                syncPrefsAndNotify()
                            },
                            onSettingChanged = { syncPrefsAndNotify() }
                        )

                        DynaTab.EVENTS -> EventsTabContent(
                            preferences = preferences,
                            onSettingChanged = { syncPrefsAndNotify() }
                        )

                        DynaTab.SETTINGS -> SettingsTabContent(
                            hideWhenIdle = hideWhenIdle,
                            onHideWhenIdleChange = {
                                hideWhenIdle = it
                                preferences.edit().putBoolean(IslandEventContract.KEY_HIDE_IDLE, it).apply()
                                syncPrefsAndNotify()
                            },
                            hideInLandscape = hideInLandscape,
                            onHideInLandscapeChange = {
                                hideInLandscape = it
                                preferences.edit().putBoolean("hide_in_landscape", it).apply()
                                syncPrefsAndNotify()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DynaTabIcon(
    tab: DynaTab,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.105f

        when (tab) {
            DynaTab.HOME -> {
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

            DynaTab.CUSTOMIZE -> {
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

            DynaTab.EVENTS -> {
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

            DynaTab.SETTINGS -> {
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
                drawCircle(
                    color = tint,
                    radius = outerR * 0.76f,
                    center = Offset(cx, cy),
                    style = Stroke(width = strokeWidth * 1.15f, join = StrokeJoin.Round)
                )
                drawCircle(color = tint, radius = w * 0.10f, center = Offset(cx, cy))
            }
        }
    }
}

@Composable
private fun HomeTabContent(
    serviceConnected: Boolean,
    notchEnabled: Boolean,
    onPreviewActivity: () -> Unit,
    onToggleService: () -> Unit,
    onGrantPermissions: () -> Unit,
    onOpenCustomize: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        item {
            SurfaceCard {
                Text(
                    text = "Island Preview",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black)
                        .border(1.dp, BorderHairline, RoundedCornerShape(24.dp))
                        .clickable(onClick = onPreviewActivity),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tap island to test random activities",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }

        item {
            SurfaceCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                if (serviceConnected) AccentGreen.copy(alpha = 0.16f)
                                else Color(0xFF28181D)
                            )
                            .clickable(onClick = onToggleService),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⏻",
                            color = if (serviceConnected) AccentGreen else Color(0xFFFF453A),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ISLAND STATUS",
                            color = TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (serviceConnected) "Island service connected" else "Island service disconnected",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Makes island draw over apps. Never steals information",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        item {
            SurfaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Permissions",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(AccentBlue)
                            .clickable(onClick = onGrantPermissions)
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Grant",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                listOf("Accessibility", "Notifications", "Battery", "Overlay Perm...").forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item, color = Color(0xFFD8D9E2), fontSize = 11.sp)
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (serviceConnected) AccentGreen else TextMuted)
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SurfaceCard(
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "16/16",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Active Events",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                SurfaceCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenCustomize)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (notchEnabled) "Notch ON" else "Island Mode",
                            color = if (notchEnabled) AccentGreen else AccentLavender,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap to customize",
                            color = TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomizeTabContent(
    preferences: SharedPreferences,
    islandWidth: Float,
    onWidthChange: (Float) -> Unit,
    islandHeight: Float,
    onHeightChange: (Float) -> Unit,
    islandRadius: Float,
    onRadiusChange: (Float) -> Unit,
    onSettingChanged: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        item {
            NotchModeCustomizeCard(
                preferences = preferences,
                onSettingChanged = onSettingChanged
            )
        }

        item {
            SurfaceCard {
                Text("Island Dimensions", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Width: ${islandWidth.toInt()} dp", color = TextMuted, fontSize = 12.sp)
                Slider(value = islandWidth, onValueChange = onWidthChange, valueRange = 30f..340f)

                Text("Height: ${islandHeight.toInt()} dp", color = TextMuted, fontSize = 12.sp)
                Slider(value = islandHeight, onValueChange = onHeightChange, valueRange = 30f..190f)

                Text("Corner Radius: ${islandRadius.toInt()} dp", color = TextMuted, fontSize = 12.sp)
                Slider(value = islandRadius, onValueChange = onRadiusChange, valueRange = 10f..80f)
            }
        }
    }
}

@Composable
private fun EventsTabContent(
    preferences: SharedPreferences,
    onSettingChanged: () -> Unit
) {
    val modules = remember { ActivityModuleRegistry.getAll() }
    var tick by remember { mutableIntStateOf(0) }

    key(tick) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(modules, key = { it.id }) { module ->
                val enabled = ActivityModuleRegistry.isEnabled(preferences, module.id)
                SurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(module.symbol, color = AccentLavender, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(module.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { checked ->
                                preferences.edit()
                                    .putBoolean(
                                        "${IslandEventContract.PREF_ACTIVITY_PREFIX}${module.id}${IslandEventContract.PREF_ACTIVITY_ENABLED_SUFFIX}",
                                        checked
                                    )
                                    .apply()
                                tick++
                                onSettingChanged()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTabContent(
    hideWhenIdle: Boolean,
    onHideWhenIdleChange: (Boolean) -> Unit,
    hideInLandscape: Boolean,
    onHideInLandscapeChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hide When Idle", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Conceal overlay when no live activity is active", color = TextMuted, fontSize = 11.sp)
                }
                Switch(checked = hideWhenIdle, onCheckedChange = onHideWhenIdleChange)
            }
        }

        SurfaceCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hide in Landscape", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Hide island during games and landscape video", color = TextMuted, fontSize = 11.sp)
                }
                Switch(checked = hideInLandscape, onCheckedChange = onHideInLandscapeChange)
            }
        }
    }
}

@Composable
private fun SurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CardSurface)
            .border(1.dp, BorderHairline, RoundedCornerShape(18.dp))
            .padding(12.dp),
        content = content
    )
}