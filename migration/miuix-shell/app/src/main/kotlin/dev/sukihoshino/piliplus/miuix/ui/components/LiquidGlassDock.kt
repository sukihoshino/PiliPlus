package dev.sukihoshino.piliplus.miuix.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.math.roundToInt

data class LiquidGlassDockItem(
    val icon: ImageVector,
    val label: String,
    val contentDescription: String = label,
)

/**
 * Floating Miuix glass dock, following SukiSU Nova's current GlassDockMiuix:
 * one native glassPanel samples the page backdrop; the moving selection is a separate
 * translucent indicator. Tab glyphs are drawn only once, above the glass, so the lens
 * cannot refract a second copy of the selected label into a ghost image.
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

    var dragPosition by remember { mutableFloatStateOf(selected.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var pressedIndex by remember { mutableIntStateOf(-1) }

    LaunchedEffect(selected, items.size) {
        if (!isDragging) dragPosition = selected.toFloat()
    }

    val settledPosition by animateFloatAsState(
        targetValue = dragPosition,
        animationSpec = if (isDragging) {
            spring(dampingRatio = 0.92f, stiffness = 900f)
        } else {
            spring(dampingRatio = 0.72f, stiffness = 520f)
        },
        label = "miuix-glass-dock-position",
    )
    val indicatorPosition = if (isDragging) dragPosition else settledPosition
    val activeIndex = indicatorPosition.roundToInt().coerceIn(0, items.lastIndex)

    val indicatorRest = GlassNavigationBarDefaults.indicatorColor()
    val indicatorPressed = GlassNavigationBarDefaults.indicatorPressedColor()
    val indicatorFill by animateColorAsState(
        targetValue = if (pressedIndex >= 0) indicatorPressed else indicatorRest,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 700f),
        label = "miuix-glass-dock-indicator",
    )
    val indicatorScale by animateFloatAsState(
        targetValue = if (pressedIndex >= 0 || isDragging) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
        label = "miuix-glass-dock-press-scale",
    )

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
            .pointerInput(items.size, layoutDirection) {
                val slotWidthPx = (size.width.toFloat() / items.size).coerceAtLeast(1f)
                detectHorizontalDragGestures(
                    onDragStart = { position ->
                        val logicalX = if (layoutDirection == LayoutDirection.Ltr) {
                            position.x
                        } else {
                            size.width - position.x
                        }
                        isDragging = true
                        dragPosition = (logicalX / slotWidthPx)
                            .coerceIn(0f, items.lastIndex.toFloat())
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val logicalDelta = if (layoutDirection == LayoutDirection.Ltr) {
                            dragAmount
                        } else {
                            -dragAmount
                        }
                        dragPosition = (dragPosition + logicalDelta / slotWidthPx)
                            .coerceIn(0f, items.lastIndex.toFloat())
                    },
                    onDragEnd = {
                        val target = dragPosition.roundToInt().coerceIn(0, items.lastIndex)
                        isDragging = false
                        dragPosition = target.toFloat()
                        onSelectLatest(target)
                    },
                    onDragCancel = {
                        isDragging = false
                        dragPosition = selected.toFloat()
                    },
                )
            },
    ) {
        val slotWidth = maxWidth / items.size
        val indicatorX = slotWidth * indicatorPosition + 4.dp
        val indicatorWidth = (slotWidth - 8.dp).coerceAtLeast(0.dp)

        // This indicator is deliberately not another backdrop layer. The outer glassPanel
        // already provides the page refraction; a second icon/text capture produced duplicate
        // glyphs at the bottom edge of the moving lens.
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = indicatorX)
                .width(indicatorWidth)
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
                LaunchedEffect(isPressed, index) {
                    if (isPressed) {
                        pressedIndex = index
                        dragPosition = index.toFloat()
                    } else if (pressedIndex == index) {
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
