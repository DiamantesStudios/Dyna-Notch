package com.diamantes_lab.dyna_notch

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diamantes_lab.dyna_notch.overlay.IslandRefreshRate
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.roundToInt

private val WBackground = Color(0xFF090A10)
private val WCard = Color(0xFF141621)
private val WBorder = Color(0xFF292C3B)
private val WPurple = Color(0xFF9B7BFF)
private val WMuted = Color(0xFF8E8E99)
private val WGreen = Color(0xFF34C759)
private val WAmber = Color(0xFFFFB454)

/** What the tuning step decided. Applied by MainActivity (prefs + app-wide control style). */
internal data class TuneResult(
    val tier: String,
    val liquidControls: Boolean,
    val refreshRate: Int,
    val avgFps: Int,
    val jankPercent: Int
)

internal data class DeviceInfo(
    val name: String,
    val chip: String?,
    val ramMb: Int,
    val lowRam: Boolean,
    val displayHz: Float,
    val sdk: Int
)

internal fun readDeviceInfo(context: Context): DeviceInfo {
    val maker = Build.MANUFACTURER.orEmpty().trim()
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    val model = Build.MODEL.orEmpty().trim()
    val name = if (model.startsWith(maker, ignoreCase = true) || maker.isBlank()) model else "$maker $model"

    var chip: String? = null
    if (Build.VERSION.SDK_INT >= 31) {
        val socModel = Build.SOC_MODEL.orEmpty().trim()
        val socMaker = Build.SOC_MANUFACTURER.orEmpty().trim()
        if (socModel.isNotBlank() && !socModel.equals("unknown", ignoreCase = true)) {
            chip = if (socMaker.isBlank() || socMaker.equals("unknown", ignoreCase = true)) socModel
            else "$socMaker $socModel"
        }
    }

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val info = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }

    return DeviceInfo(
        name = name,
        chip = chip,
        ramMb = (info.totalMem / (1024L * 1024L)).toInt(),
        lowRam = am.isLowRamDevice,
        displayHz = IslandRefreshRate.maxDisplayHz(context),
        sdk = Build.VERSION.SDK_INT
    )
}

/**
 * Picks a tier from the device class plus the measured frame pacing.
 * The thresholds are first guesses; the result is shown to the user and can be changed in Settings.
 */
internal fun decideTune(device: DeviceInfo, avgFrameMs: Float, jankRatio: Float): TuneResult {
    val budgetMs = 1000f / device.displayHz.coerceAtLeast(30f)
    val strongHardware = !device.lowRam && device.ramMb >= 6000 && device.sdk >= 31
    val weakHardware = device.lowRam || device.ramMb < 3500 || device.sdk < 29

    val tier = when {
        weakHardware || jankRatio > 0.15f -> "Light"
        strongHardware && jankRatio < 0.05f && avgFrameMs <= budgetMs * 1.15f -> "Max"
        else -> "Balanced"
    }

    val supported = IslandRefreshRate.options.filter {
        it != IslandRefreshRate.AUTO && it <= device.displayHz + 1f
    }
    val rate = when (tier) {
        "Max" -> supported.maxOrNull() ?: 60
        "Balanced" -> supported.filter { it <= 120 }.maxOrNull() ?: 60
        else -> 60
    }

    return TuneResult(
        tier = tier,
        liquidControls = tier == "Max",
        refreshRate = rate,
        avgFps = if (avgFrameMs > 0f) (1000f / avgFrameMs).roundToInt() else 0,
        jankPercent = (jankRatio * 100f).roundToInt()
    )
}

@Composable
internal fun WelcomeFlow(
    permissionRefresh: Int,
    onApplyTune: (TuneResult) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var tune by remember { mutableStateOf<TuneResult?>(null) }
    val totalSteps = 4

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp)) {
            // progress dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(totalSteps) { i ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(6.dp)
                            .width(if (i == step) 22.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (i <= step) WPurple else WBorder)
                    )
                }
            }
            Spacer(Modifier.height(18.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                    label = "welcome-step"
                ) { s ->
                    when (s) {
                        0 -> WelcomeIntro()
                        1 -> WelcomePermissions(context, permissionRefresh)
                        2 -> WelcomeTuning(
                            context = context,
                            onResult = { result ->
                                tune = result
                                onApplyTune(result)
                            },
                            existing = tune
                        )
                        else -> WelcomeDone(tune)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            val tuningRunning = step == 2 && tune == null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (tuningRunning) WCard else WPurple)
                    .clickable(enabled = !tuningRunning) {
                        if (step >= totalSteps - 1) onFinish() else step++
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    when {
                        tuningRunning -> "Optimizing..."
                        step == 0 -> "Get started"
                        step >= totalSteps - 1 -> "Open Dyna-Notch"
                        else -> "Continue"
                    },
                    color = if (tuningRunning) WMuted else Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (step in 1..2 && !tuningRunning) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "Skip",
                    color = WMuted,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clickable { if (step >= totalSteps - 1) onFinish() else step++ }
                        .padding(8.dp)
                )
            }
        }
    }
}

@Composable
private fun WelcomeIntro() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AnimatedDynaLogo()
        Spacer(Modifier.height(24.dp))
        Text("Welcome to Dyna-Notch", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            "A live island for calls, music, timers, navigation and more. Setup takes about a minute.",
            color = WMuted,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun WelcomePermissions(context: Context, permissionRefresh: Int) {
    // permissionRefresh changes when the user comes back from system settings.
    val overlay = remember(permissionRefresh) { Settings.canDrawOverlays(context) }
    val accessibility = remember(permissionRefresh) { isDynaNotchAccessibilityEnabled(context) }
    val notifications = remember(permissionRefresh) { isNotificationAccessEnabled(context) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Permissions", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "Android needs your OK for each of these. You can skip and do it later from Home.",
            color = WMuted, fontSize = 14.sp, lineHeight = 20.sp
        )
        Spacer(Modifier.height(18.dp))

        PermissionCard(
            eventId = IslandEventContract.EVENT_NOTIFICATIONS,
            title = "Display over other apps",
            description = "Lets the island appear on top of your screen.",
            granted = overlay
        ) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        PermissionCard(
            eventId = IslandEventContract.EVENT_SCREEN_CAST,
            title = "Accessibility service",
            description = "Anchors the island and keeps it on screen.",
            granted = accessibility
        ) {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        PermissionCard(
            eventId = IslandEventContract.EVENT_CALLS,
            title = "Notification access",
            description = "Reads media, calls, maps and other live notifications.",
            granted = notifications
        ) {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

@Composable
private fun PermissionCard(
    eventId: String,
    title: String,
    description: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(shape)
            .background(WCard)
            .border(1.dp, WBorder, shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                .background((if (granted) WGreen else WPurple).copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) { EventIcon(eventId, if (granted) WGreen else WPurple, size = 24.dp) }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(description, color = WMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        if (granted) {
            Text("Granted", color = WGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        } else {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(WPurple)
                    .clickable(onClick = onGrant)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) { Text("Grant", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun WelcomeTuning(
    context: Context,
    onResult: (TuneResult) -> Unit,
    existing: TuneResult?
) {
    val device = remember { readDeviceInfo(context) }
    val onResultState = rememberUpdatedState(onResult)
    var progress by remember { mutableFloatStateOf(if (existing != null) 1f else 0f) }

    // Frame-pacing test: three animated glass sliders for ~1.6 s, measuring frame times.
    LaunchedEffect(Unit) {
        if (existing != null) return@LaunchedEffect
        val deltas = ArrayList<Float>()
        var last = 0L
        val startNs = withFrameNanosCompat()
        val durationNs = 1_600_000_000L
        while (true) {
            val now = withFrameNanosCompat()
            if (last != 0L) deltas.add((now - last) / 1_000_000f)
            last = now
            progress = ((now - startNs).toFloat() / durationNs).coerceIn(0f, 1f)
            if (now - startNs >= durationNs) break
        }
        val usable = if (deltas.size > 12) deltas.drop(8) else deltas
        val budget = 1000f / device.displayHz.coerceAtLeast(30f)
        val avg = if (usable.isEmpty()) budget else usable.average().toFloat()
        val jank = if (usable.isEmpty()) 0f else usable.count { it > budget * 1.6f }.toFloat() / usable.size
        onResultState.value(decideTune(device, avg, jank))
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Optimizing for your phone", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))

        val shape = RoundedCornerShape(22.dp)
        Column(
            modifier = Modifier.fillMaxWidth().clip(shape).background(WCard).border(1.dp, WBorder, shape).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(device.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (device.chip != null) {
                Spacer(Modifier.height(2.dp))
                Text(device.chip, color = WPurple, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "${(device.ramMb / 1024f * 10f).roundToInt() / 10f} GB RAM  ·  ${device.displayHz.roundToInt()} Hz display  ·  Android ${androidName(device.sdk)}",
                color = WMuted, fontSize = 12.sp, textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(18.dp))

        if (existing == null) {
            // load generator: animated glass sliders
            val cardBackdrop = rememberLayerBackdrop()
            Box(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                Box(Modifier.matchParentSizeCompat().layerBackdrop(cardBackdrop).background(WBackground))
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { i ->
                        LiquidSlider(
                            value = { ((progress + i * 0.23f) % 1f) },
                            onValueChange = {},
                            valueRange = 0f..1f,
                            visibilityThreshold = 0.001f,
                            backdrop = cardBackdrop,
                            modifier = Modifier.fillMaxWidth(),
                            accentColor = WPurple
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            val phases = listOf("Reading your device", "Testing frame pacing", "Picking the best settings")
            val phase = (progress * phases.size).toInt().coerceIn(0, phases.size - 1)
            val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "scan")
            val spin by inf.animateFloat(
                0f, 360f,
                androidx.compose.animation.core.infiniteRepeatable(
                    androidx.compose.animation.core.tween(1400, easing = androidx.compose.animation.core.LinearEasing)
                ),
                label = "spin"
            )
            val pulse by inf.animateFloat(
                0.35f, 1f,
                androidx.compose.animation.core.infiniteRepeatable(
                    androidx.compose.animation.core.tween(900),
                    androidx.compose.animation.core.RepeatMode.Reverse
                ),
                label = "pulse"
            )
            Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 7.dp.toPx()
                    val inset = stroke * 1.5f
                    val arcSize = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
                    val tl = Offset(inset, inset)
                    // soft glow
                    drawCircle(WPurple.copy(alpha = 0.10f + 0.12f * pulse), radius = size.minDimension / 2f)
                    // track
                    drawArc(WBorder, 0f, 360f, false, tl, arcSize, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                    // progress
                    drawArc(
                        WPurple, -90f, 360f * progress, false, tl, arcSize,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                    // scanning comet
                    drawArc(
                        Color.White.copy(alpha = 0.55f), spin, 28f, false,
                        Offset(inset - stroke * 1.2f, inset - stroke * 1.2f),
                        androidx.compose.ui.geometry.Size(arcSize.width + stroke * 2.4f, arcSize.height + stroke * 2.4f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                }
                Text("${(progress * 100f).roundToInt()}%", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            phases.forEachIndexed { i, label ->
                val done = i < phase || progress >= 1f
                val active = i == phase && progress < 1f
                Row(
                    modifier = Modifier.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    done -> Color(0xFF34D399)
                                    active -> WPurple.copy(alpha = pulse)
                                    else -> WBorder
                                }
                            )
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        label + if (active) "..." else "",
                        color = if (done || active) Color.White else WMuted,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        } else {
            TuneSummary(existing)
        }
    }
}

@Composable
private fun TuneSummary(result: TuneResult) {
    val shape = RoundedCornerShape(22.dp)
    val tierColor = when (result.tier) {
        "Max" -> WGreen
        "Balanced" -> WPurple
        else -> WAmber
    }
    Column(
        modifier = Modifier.fillMaxWidth().clip(shape).background(WCard).border(1.dp, WBorder, shape).padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(tierColor))
            Spacer(Modifier.width(8.dp))
            Text("${result.tier} profile", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        SummaryRow("Controls", if (result.liquidControls) "Liquid Glass" else "Normal")
        SummaryRow("Island refresh rate", "${result.refreshRate} Hz")
        SummaryRow("Test result", "${result.avgFps} fps, ${result.jankPercent}% dropped frames")
        Spacer(Modifier.height(8.dp))
        Text(
            "Applied. You can change any of this later in Settings.",
            color = WMuted, fontSize = 12.sp, lineHeight = 16.sp
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = WMuted, fontSize = 13.sp)
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun WelcomeDone(tune: TuneResult?) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(84.dp).clip(CircleShape).background(WGreen.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) { EventIcon(IslandEventContract.EVENT_CHARGING, WGreen, size = 44.dp) }
        Spacer(Modifier.height(26.dp))
        Text("You're all set", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            if (tune != null) "Tuned with the ${tune.tier} profile. Turn the island on from Home, and pick which activities to show in Events."
            else "Turn the island on from Home, and pick which activities to show in Events.",
            color = WMuted, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center
        )
    }
}

private fun androidName(sdk: Int): String = when {
    sdk >= 36 -> "16"
    sdk == 35 -> "15"
    sdk == 34 -> "14"
    sdk == 33 -> "13"
    sdk == 32 || sdk == 31 -> "12"
    sdk == 30 -> "11"
    sdk == 29 -> "10"
    else -> "(API $sdk)"
}

private suspend fun withFrameNanosCompat(): Long = androidx.compose.runtime.withFrameNanos { it }

private fun Modifier.matchParentSizeCompat(): Modifier = this.fillMaxSize()

private fun Modifier.androidx_graphicsLayer(enter: Float, pulse: Float): Modifier =
    this.graphicsLayer {
        alpha = (enter * pulse).coerceIn(0f, 1f)
        scaleX = 0.8f + 0.2f * pulse
        scaleY = 0.8f + 0.2f * pulse
    }

private fun Modifier.androidx_logoLayer(enter: Float, float: Float): Modifier =
    this.graphicsLayer {
        val s = 0.55f + 0.45f * enter
        scaleX = s
        scaleY = s
        alpha = enter.coerceIn(0f, 1f)
        translationY = float * 7.dp.toPx()
    }

private fun parsePoints(data: String): List<Pair<Float, Float>> =
    data.split(" ").mapNotNull {
        val p = it.split(",")
        if (p.size == 2) p[0].toFloat() to p[1].toFloat() else null
    }

/** The logo is drawn on: the D traces itself, fills in, the sparkle pops and the pill outline draws. */
@Composable
internal fun AnimatedDynaLogo(boxSize: androidx.compose.ui.unit.Dp = 240.dp) {
    val dDraw = remember { androidx.compose.animation.core.Animatable(0f) }
    val dFill = remember { androidx.compose.animation.core.Animatable(0f) }
    val spark = remember { androidx.compose.animation.core.Animatable(0f) }
    val pill = remember { androidx.compose.animation.core.Animatable(0f) }

    LaunchedEffect(Unit) {
        dDraw.animateTo(1f, tween(1100, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        kotlinx.coroutines.coroutineScope {
            launch { dFill.animateTo(1f, tween(500)) }
            launch {
                kotlinx.coroutines.delay(120)
                spark.animateTo(1f, spring(0.45f, 140f))
            }
            launch {
                kotlinx.coroutines.delay(380)
                pill.animateTo(1f, tween(700, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            }
        }
    }

    val infinite = androidx.compose.animation.core.rememberInfiniteTransition(label = "welcome-logo")
    val float by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(2600, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "float"
    )
    val glow by infinite.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(1800, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "glow"
    )
    val twinkle by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "twinkle"
    )

    val dPoints = remember { parsePoints(DynaLogoShapes.D) }
    val sparkPoints = remember { parsePoints(DynaLogoShapes.SPARKLE) }

    Box(modifier = Modifier.size(boxSize), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(boxSize)
                .graphicsLayer {
                    alpha = (dDraw.value * glow).coerceIn(0f, 1f)
                    scaleX = 0.8f + 0.2f * glow
                    scaleY = 0.8f + 0.2f * glow
                }
                .background(Brush.radialGradient(listOf(WPurple.copy(alpha = 0.32f), Color.Transparent)))
        )
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .size(width = boxSize * 0.875f, height = boxSize * (0.875f * DynaLogoShapes.ASPECT))
                .graphicsLayer { translationY = float * 6.dp.toPx() }
        ) {
            val w = size.width
            val purple = Color(0xFF9B22FF)

            fun buildPath(points: List<Pair<Float, Float>>) = androidx.compose.ui.graphics.Path().apply {
                points.forEachIndexed { i, (x, y) ->
                    if (i == 0) moveTo(x * w, y * w) else lineTo(x * w, y * w)
                }
                close()
            }

            // D: outline traces itself, then fills.
            val dPath = buildPath(dPoints)
            if (dFill.value > 0f) drawPath(dPath, purple.copy(alpha = dFill.value))
            val measure = androidx.compose.ui.graphics.PathMeasure()
            measure.setPath(dPath, false)
            val traced = androidx.compose.ui.graphics.Path()
            measure.getSegment(0f, measure.length * dDraw.value, traced, true)
            drawPath(
                traced,
                purple,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 3.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )

            // Sparkle: pops in with a little spin, then twinkles.
            if (spark.value > 0.01f) {
                val sp = buildPath(sparkPoints)
                val cx = sparkPoints.map { it.first }.average().toFloat() * w
                val cy = sparkPoints.map { it.second }.average().toFloat() * w
                val pivot = androidx.compose.ui.geometry.Offset(cx, cy)
                val sc = spark.value * (if (spark.value >= 0.99f) twinkle else 1f)
                withTransform({
                    scale(sc, sc, pivot)
                    rotate((1f - spark.value) * -120f, pivot)
                }) {
                    drawPath(sp, purple)
                }
            }

            // Pill: outline draws around itself.
            if (pill.value > 0f) {
                val rx = DynaLogoShapes.PILL_X * w
                val ry = DynaLogoShapes.PILL_Y * w
                val rw = DynaLogoShapes.PILL_W * w
                val rh = DynaLogoShapes.PILL_H * w
                val pillPath = androidx.compose.ui.graphics.Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            rx, ry, rx + rw, ry + rh,
                            androidx.compose.ui.geometry.CornerRadius(rh / 2f, rh / 2f)
                        )
                    )
                }
                val pm = androidx.compose.ui.graphics.PathMeasure()
                pm.setPath(pillPath, false)
                val seg = androidx.compose.ui.graphics.Path()
                pm.getSegment(0f, pm.length * pill.value, seg, true)
                drawPath(
                    seg,
                    Color.White,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = DynaLogoShapes.PILL_STROKE * w,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                )
            }
        }
    }
}
