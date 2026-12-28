package dev.sukihoshino.piliplus.miuix.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt

data class LiquidGlassDockItem(
    val icon: ImageVector,
    val label: String,
    val contentDescription: String = label,
)

/**
 * Floating Miuix glass dock.
 *
 * The page is sampled once by the outer glassPanel. The selected capsule is intentionally
 * kept as a single indicator surface: a second backdrop capture for its icons caused ghosted
 * glyphs and doubled refraction near the bottom edge.
 *
 * The indicator follows SukiSU Nova's elastic-edge interaction model: while dragging, its
 * trailing edge stretches behind the finger and both edges spring into the next destination.
 */
@Composable
fun LiquidGlassDock(
    items: List<LiquidGlassDockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val surfaceColor = MiuixTheme.colorScheme.surfaceContainer
    val selectedColor = MiuixTheme.colorScheme.primary
    val unselectedColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val glassShape = remember {
        GlassShape(CornerSize(50), CornerSize(50), CornerSize(50), CornerSize(50))
    }
    val capsuleShape = remember { RoundedCornerShape(percent = 50) }
    val selected = selectedIndex.coerceIn(0, items.lastIndex)
    val onSelectLatest by rememberUpdatedState(onSelect)
    val animationScope = rememberCoroutineScope()

    var isDragging by remember { mutableStateOf(false) }
    var pressedIndex by remember { mutableIntStateOf(-1) }
    var previewIndex by remember { mutableIntStateOf(selected) }
    var dragBaseLeft by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableIntStateOf(0) }

    val indicatorLeft = remember { Animatable(0f) }
    val indicatorRight = remember { Animatable(0f) }

    val horizontalInsetPx = with(density) { 4.dp.toPx() }
    val indicatorSideGapPx = with(density) { 8.dp.toPx() }
    val availableWidthPx = barWidthPx.toFloat()
    val slotWidthPx = (availableWidthPx / items.size).coerceAtLeast(1f)
    val indicatorBaseWidthPx = (slotWidthPx - indicatorSideGapPx).coerceAtLeast(0f)
    val minIndicatorLeft = horizontalInsetPx
    val maxIndicatorLeft =
        (availableWidthPx - horizontalInsetPx - indicatorBaseWidthPx).coerceAtLeast(minIndicatorLeft)
    val maxIndicatorRight = (availableWidthPx - horizontalInsetPx).coerceAtLeast(minIndicatorLeft)

    fun animateIndicator(
        targetLeft: Float,
        targetRight: Float,
        stiffness: Float = 720f,
        dampingRatio: Float = 0.86f,
    ) {
        val leftTarget = targetLeft.coerceIn(minIndicatorLeft, maxIndicatorLeft)
        val rightTarget = targetRight.coerceIn(leftTarget, maxIndicatorRight)
        animationScope.launch {
            indicatorLeft.animateTo(
                leftTarget,
                spring(dampingRatio = dampingRatio, stiffness = stiffness),
            )
        }
        animationScope.launch {
            indicatorRight.animateTo(
                rightTarget,
                spring(dampingRatio = dampingRatio, stiffness = stiffness),
            )
        }
    }

    LaunchedEffect(selected, items.size, barWidthPx, isDragging, pressedIndex) {
        if (isDragging || pressedIndex >= 0) return@LaunchedEffect

        val targetLeft = minIndicatorLeft + selected * slotWidthPx
        val targetRight = targetLeft + indicatorBaseWidthPx
        previewIndex = selected
        dragBaseLeft = targetLeft

        if (indicatorRight.value <= indicatorLeft.value) {
            indicatorLeft.snapTo(targetLeft)
            indicatorRight.snapTo(targetRight)
        } else {
            launch {
                indicatorLeft.animateTo(
                    targetLeft,
                    spring(dampingRatio = 0.78f, stiffness = 520f),
                )
            }
            indicatorRight.animateTo(
                targetRight,
                spring(dampingRatio = 0.78f, stiffness = 520f),
            )
        }
    }

    val activeIndex = if (isDragging || pressedIndex >= 0) previewIndex else selected
    val indicatorRest = GlassNavigationBarDefaults.indicatorColor()
    val indicatorPressed = GlassNavigationBarDefaults.indicatorPressedColor()
    val indicatorFill by animateColorAsState(
        targetValue = if (pressedIndex >= 0) indicatorPressed else indicatorRest,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 700f),
        label = "miuix-glass-dock-indicator",
    )
    val indicatorScale by animateFloatAsState(
        targetValue = if (pressedIndex >= 0) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
        label = "miuix-glass-dock-press-scale",
    )

    val indicatorLeftDp = with(density) { indicatorLeft.value.toDp() }
    val indicatorWidthDp = with(density) {
        (indicatorRight.value - indicatorLeft.value).coerceAtLeast(0f).toDp()
    }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (bottomInset != 0.dp) 8.dp + bottomInset else 28.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .padding(bottom = bottomPadding)
            .height(64.dp)
            .glassPanel(
                backdrop = backdrop,
                shape = glassShape,
                style = GlassDefaults.Style,
                material = GlassNavigationBarDefaults.material(),
                stroke = GlassNavigationBarDefaults.stroke(),
                shadow = GlassShadows.Float,
                shading = false,
                fallback = if (backdrop == null || !isRuntimeShaderSupported()) {
                    Modifier
                        .clip(glassShape)
                        .background(surfaceColor)
                } else {
                    null
                },
            )
            .onSizeChanged { barWidthPx = it.width }
            .pointerInput(items.size, layoutDirection, availableWidthPx, slotWidthPx) {
                detectHorizontalDragGestures(
                    onDragStart = { position ->
                        val logicalX = if (layoutDirection == LayoutDirection.Ltr) {
                            position.x
                        } else {
                            size.width - position.x
                        }
                        val index = ((logicalX / slotWidthPx).toInt())
                            .coerceIn(0, items.lastIndex)
                        dragBaseLeft = minIndicatorLeft + index * slotWidthPx
                        previewIndex = index
                        pressedIndex = index
                        isDragging = true
                        animateIndicator(
                            dragBaseLeft,
                            dragBaseLeft + indicatorBaseWidthPx,
                            stiffness = 980f,
                            dampingRatio = 0.78f,
                        )
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val logicalDelta = if (layoutDirection == LayoutDirection.Ltr) {
                            dragAmount
                        } else {
                            -dragAmount
                        }

                        dragBaseLeft = (dragBaseLeft + logicalDelta)
                            .coerceIn(minIndicatorLeft, maxIndicatorLeft)

                        val nextIndex = ((dragBaseLeft - minIndicatorLeft) / slotWidthPx)
                            .roundToInt()
                            .coerceIn(0, items.lastIndex)
                        val changedItem = nextIndex != previewIndex
                        previewIndex = nextIndex
                        pressedIndex = nextIndex

                        // Stretch only the trailing edge. When the finger crosses into a new
                        // destination, release the stretch and spring the capsule into that slot.
                        val trail = if (changedItem) {
                            0f
                        } else {
                            (abs(logicalDelta) * 4f).coerceAtMost(60f)
                        }
                        val targetLeft = if (logicalDelta > 0f) {
                            dragBaseLeft - trail
                        } else {
                            dragBaseLeft
                        }
                        val targetRight = if (logicalDelta < 0f) {
                            dragBaseLeft + indicatorBaseWidthPx + trail
                        } else {
                            dragBaseLeft + indicatorBaseWidthPx
                        }
                        animateIndicator(
                            targetLeft.coerceAtLeast(minIndicatorLeft),
                            targetRight.coerceAtMost(maxIndicatorRight),
                            stiffness = if (changedItem) 900f else 1400f,
                            dampingRatio = if (changedItem) 0.80f else 0.94f,
                        )
                    },
                    onDragEnd = {
                        val target = previewIndex.coerceIn(0, items.lastIndex)
                        isDragging = false
                        pressedIndex = -1
                        onSelectLatest(target)
                    },
                    onDragCancel = {
                        isDragging = false
                        pressedIndex = -1
                        previewIndex = selected
                    },
                )
            },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = indicatorLeftDp)
                .width(indicatorWidthDp)
                .height(56.dp)
                .graphicsLayer {
                    scaleX = indicatorScale
                    scaleY = indicatorScale
                }
                .clip(capsuleShape)
                .drawBehind { drawRect(indicatorFill) },
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val interaction = remember(index) { MutableInteractionSource() }
                val isPressed by interaction.collectIsPressedAsState()

                LaunchedEffect(isPressed, index, isDragging) {
                    if (isPressed && !isDragging) {
                        pressedIndex = index
                        previewIndex = index
                        val targetLeft = minIndicatorLeft + index * slotWidthPx
                        animateIndicator(
                            targetLeft,
                            targetLeft + indicatorBaseWidthPx,
                            stiffness = 900f,
                            dampingRatio = 0.78f,
                        )
                    } else if (!isPressed && pressedIndex == index && !isDragging) {
                        pressedIndex = -1
                    }
                }

                val tint by animateColorAsState(
                    targetValue = if (index == activeIndex) selectedColor else unselectedColor,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 720f),
                    label = "miuix-glass-dock-tint",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                        ) {
                            onSelectLatest(index)
                        }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    MiuixIcon(
                        imageVector = item.icon,
                        contentDescription = item.contentDescription,
                        tint = tint,
                        modifier = Modifier.height(24.dp).width(24.dp),
                    )
                    MiuixText(
                        text = item.label,
                        fontSize = 11.sp,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
