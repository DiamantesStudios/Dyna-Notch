package com.diamantes_lab.dyna_notch

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs

/*
 * Neutral charcoal glass colors for the dock:
 * - Translucent charcoal dock surface so blur & lens refraction stay visible
 * - Subtle charcoal-slate active capsule without washing out into bright white
 * - Blue accent preserved for the backdrop sampling layer tint
 */
private val DockAccent = Color(0xFF1687F8)
private val DockGlassSurface = Color(0xFF11121B).copy(alpha = 0.62f)
private val DockSelectedPill = Color(0xFF232533)

val LocalLiquidBottomTabScale = compositionLocalOf<() -> Float> { { 1f } }

class DampedDragAnimation(
    private val animationScope: CoroutineScope,
    initialValue: Float,
    private val valueRange: ClosedRange<Float>,
    private val visibilityThreshold: Float = 0.001f,
    private val initialScale: Float = 1f,
    private val pressedScale: Float = 1f,
    private val onDragStarted: () -> Unit = {},
    private val onDragStopped: (Float) -> Unit = {},
    private val onDrag: (Offset, Offset) -> Unit = { _, _ -> }
) {
    private val valueAnimatable = Animatable(
        initialValue.coerceIn(valueRange.start, valueRange.endInclusive),
        visibilityThreshold = visibilityThreshold
    )
    private val pressAnimatable = Animatable(0f)
    private var animationJob: Job? = null

    var value by mutableFloatStateOf(valueAnimatable.value)
        private set
    var targetValue by mutableFloatStateOf(valueAnimatable.targetValue)
        private set
    var pressProgress by mutableFloatStateOf(0f)
        private set
    var scaleX by mutableFloatStateOf(initialScale)
        private set
    var scaleY by mutableFloatStateOf(initialScale)
        private set
    var velocity by mutableFloatStateOf(0f)
        private set

    private var lastDragTimeNs = 0L

    val modifier: Modifier = Modifier.pointerInput(this) {
        detectTapGestures(
            onPress = {
                setPressed(true)
                tryAwaitRelease()
                setPressed(false)
            }
        )
    }

    private fun setPressed(pressed: Boolean) {
        if (pressed) onDragStarted()

        animationScope.launch {
            val targetPress = if (pressed) 1f else 0f
            pressAnimatable.animateTo(
                targetValue = targetPress,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) {
                pressProgress = value
                val scale = lerp(initialScale, pressedScale, value)
                scaleX = scale
                scaleY = scale
            }

            if (!pressed) {
                onDragStopped(targetValue)
                animateToValue(targetValue)
            }
        }
    }

    fun updateValue(newValue: Float) {
        val clamped = newValue.coerceIn(valueRange.start, valueRange.endInclusive)
        targetValue = clamped
        animationJob?.cancel()
        animationJob = animationScope.launch {
            valueAnimatable.snapTo(clamped)
            value = valueAnimatable.value
        }
    }

    fun animateToValue(target: Float) {
        val clamped = target.coerceIn(valueRange.start, valueRange.endInclusive)
        targetValue = clamped
        animationJob?.cancel()
        animationJob = animationScope.launch {
            valueAnimatable.animateTo(
                targetValue = clamped,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 460f,
                    visibilityThreshold = visibilityThreshold
                )
            ) {
                this@DampedDragAnimation.value = valueAnimatable.value
                this@DampedDragAnimation.velocity = valueAnimatable.velocity
            }
            this@DampedDragAnimation.velocity = 0f
        }
    }

    internal fun handleDragStart() {
        lastDragTimeNs = System.nanoTime()
        setPressed(true)
    }

    internal fun handleDrag(changeOffset: Offset, dragAmount: Offset) {
        val now = System.nanoTime()
        val deltaTime = ((now - lastDragTimeNs).coerceAtLeast(1L)) / 1_000_000_000f
        lastDragTimeNs = now

        val instantVelocity = (dragAmount.x / deltaTime) / 1000f
        velocity = instantVelocity.coerceIn(-20f, 20f)
        onDrag(changeOffset, dragAmount)
    }

    internal fun handleDragEndOrCancel() {
        velocity = 0f
        setPressed(false)
    }
}

class InteractiveHighlight(
    private val animationScope: CoroutineScope,
    private val position: (size: Size, offset: Offset) -> Offset
) {
    var highlightOffset by mutableStateOf(Offset.Zero)
        private set
    var active by mutableStateOf(false)
        private set

    val modifier: Modifier = Modifier

    val gestureModifier: Modifier = Modifier.pointerInput(this) {
        detectTapGestures(
            onPress = { offset ->
                active = true
                highlightOffset = position(
                    Size(size.width.toFloat(), size.height.toFloat()),
                    offset
                )
                tryAwaitRelease()
                active = false
            }
        )
    }
}

@Composable
fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    if (tabsCount <= 0) return

    val accentColor = DockAccent
    val containerColor = DockGlassSurface

    val tabsBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val tabWidth = with(density) {
            (
                    constraints.maxWidth.toFloat() -
                            8f.dp.toPx()
                    ) / tabsCount
        }.coerceAtLeast(1f)

        val offsetAnimation = remember { Animatable(0f) }

        val panelOffset by remember(density) {
            derivedStateOf {
                val fraction = (
                        offsetAnimation.value /
                                constraints.maxWidth.coerceAtLeast(1)
                        ).fastCoerceIn(-1f, 1f)

                with(density) {
                    4f.dp.toPx() *
                            (if (fraction < 0f) -1f else 1f) *
                            FastOutSlowInEasing.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()

        var currentIndex by remember {
            mutableIntStateOf(selectedTabIndex().coerceIn(0, tabsCount - 1))
        }

        val dampedDragAnimation = remember(animationScope, tabsCount, isLtr) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex().toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = {},
                onDragStopped = { target ->
                    val targetIndex = target.fastRoundToInt()
                        .fastCoerceIn(0, tabsCount - 1)

                    currentIndex = targetIndex

                    animationScope.launch {
                        offsetAnimation.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 1f,
                                stiffness = 300f
                            )
                        )
                    }
                }
            )
        }

        LaunchedEffect(selectedTabIndex, tabsCount) {
            snapshotFlow {
                selectedTabIndex().coerceIn(0, tabsCount - 1)
            }.collectLatest { index ->
                currentIndex = index
                dampedDragAnimation.animateToValue(index.toFloat())
            }
        }

        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { currentIndex }
                .drop(1)
                .collectLatest { index ->
                    dampedDragAnimation.animateToValue(index.toFloat())
                    onTabSelected(index)
                }
        }

        val interactiveHighlight = remember(
            animationScope,
            dampedDragAnimation,
            tabWidth
        ) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        if (isLtr) {
                            (dampedDragAnimation.value + 0.5f) *
                                    tabWidth + panelOffset
                        } else {
                            size.width -
                                    (dampedDragAnimation.value + 0.5f) *
                                    tabWidth + panelOffset
                        },
                        size.height / 2f
                    )
                }
            )
        }

        // Main glass dock surface.
        Row(
            modifier = Modifier
                .graphicsLayer { translationX = panelOffset }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { RoundedCornerShape(50) },
                    effects = {
                        vibrancy()
                        blur(8f.dp.toPx())
                        lens(24f.dp.toPx(), 24f.dp.toPx())
                    },
                    layerBlock = {
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerp(
                            1f,
                            1f + 16f.dp.toPx() / size.width.coerceAtLeast(1f),
                            progress
                        )
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = {
                        drawRect(containerColor)
                    }
                )
                .then(interactiveHighlight.modifier)
                .height(64.dp)
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )

        // Backdrop sampling layer for the tab content.
        CompositionLocalProvider(
            LocalLiquidBottomTabScale provides {
                lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
            }
        ) {
            Row(
                modifier = Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer { translationX = panelOffset }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { RoundedCornerShape(50) },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            vibrancy()
                            blur(8f.dp.toPx())
                            lens(
                                24f.dp.toPx() * progress,
                                24f.dp.toPx() * progress
                            )
                        },
                        highlight = {
                            Highlight.Default.copy(
                                alpha = dampedDragAnimation.pressProgress
                            )
                        },
                        onDrawSurface = {
                            drawRect(containerColor)
                        }
                    )
                    .then(interactiveHighlight.modifier)
                    .height(56.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .graphicsLayer {
                        colorFilter = ColorFilter.tint(accentColor)
                    },
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }

        // Moving subtle charcoal selection capsule.
        Box(
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .graphicsLayer {
                    translationX = if (isLtr) {
                        dampedDragAnimation.value * tabWidth + panelOffset
                    } else {
                        size.width -
                                (dampedDragAnimation.value + 1f) *
                                tabWidth + panelOffset
                    }
                }
                .pointerInput(dampedDragAnimation) {
                    detectDragGestures(
                        onDragStart = {
                            dampedDragAnimation.handleDragStart()
                        },
                        onDragEnd = {
                            dampedDragAnimation.handleDragEndOrCancel()
                        },
                        onDragCancel = {
                            dampedDragAnimation.handleDragEndOrCancel()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dampedDragAnimation.handleDrag(
                                change.position,
                                dragAmount
                            )

                            val direction = if (isLtr) 1f else -1f
                            val newValue = dampedDragAnimation.targetValue +
                                    dragAmount.x / tabWidth * direction

                            dampedDragAnimation.updateValue(
                                newValue.fastCoerceIn(
                                    0f,
                                    (tabsCount - 1).toFloat()
                                )
                            )

                            animationScope.launch {
                                offsetAnimation.snapTo(
                                    offsetAnimation.value + dragAmount.x
                                )
                            }
                        }
                    )
                }
                .then(interactiveHighlight.gestureModifier)
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                    shape = { RoundedCornerShape(50) },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        lens(
                            10f.dp.toPx() * progress,
                            14f.dp.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        Highlight.Default.copy(
                            alpha = dampedDragAnimation.pressProgress
                        )
                    },
                    shadow = {
                        Shadow(alpha = dampedDragAnimation.pressProgress)
                    },
                    innerShadow = {
                        InnerShadow(
                            radius = 8f.dp * dampedDragAnimation.pressProgress,
                            alpha = dampedDragAnimation.pressProgress
                        )
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY

                        val dragVelocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (dragVelocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (dragVelocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress

                        // Keep the active pill subtle and translucent so glass refraction stays visible.
                        drawRect(
                            DockSelectedPill.copy(alpha = 0.34f * (1f - progress * 0.5f))
                        )
                    }
                )
                .height(56.dp)
                .fillMaxWidth(1f / tabsCount)
        )
    }
}