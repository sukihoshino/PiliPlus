package dev.sukihoshino.piliplus.miuix.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.colorControls
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.runtimeShaderEffect
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.drawEdgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class LiquidGlassDockItem(
    val icon: ImageVector,
    val label: String,
    val contentDescription: String = label,
)

/**
 * SukiSU Nova-style floating dock:
 * - horizontal drag moves the selected lens with the finger;
 * - the lens spring-settles to the nearest destination on release;
 * - both the outer capsule and active lens sample the page backdrop;
 * - the active lens adds stronger refraction, subtle chromatic split and a specular rim.
 */
@Composable
fun LiquidGlassDock(
    items: List<LiquidGlassDockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val surfaceColor = MiuixTheme.colorScheme.surfaceContainer
    val selectedColor = MiuixTheme.colorScheme.primary
    val unselectedColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val capsule = CircleShape
    val selected = selectedIndex.coerceIn(0, items.lastIndex)
    val onSelectLatest by rememberUpdatedState(onSelect)

    var dragPosition by remember { mutableFloatStateOf(selected.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(selected, items.size) {
        if (!isDragging) dragPosition = selected.toFloat()
    }

    val indicatorPosition by animateFloatAsState(
        targetValue = dragPosition,
        animationSpec = if (isDragging) {
            spring(dampingRatio = 0.92f, stiffness = 900f)
        } else {
            spring(dampingRatio = 0.72f, stiffness = 520f)
        },
        label = "nova-liquid-dock-drag-position",
    )
    val indicatorScale by animateFloatAsState(
        targetValue = if (isDragging) 1.075f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 560f),
        label = "nova-liquid-dock-lens-scale",
    )

    val rimStroke = remember(isDark) {
        EdgeStroke(
            width = 1.dp,
            bevel = 2.2.dp,
            color = Color.White.copy(alpha = if (isDark) 0.17f else 0.24f),
            primary = EdgeLightSource(0.5f, -0.3f, -0.05f),
            secondary = EdgeLightSource(0.5f, 0.8f, -0.5f, intensity = 0.42f),
            peak = EdgePeak.Dual,
        )
    }
    val lensStroke = remember(isDark) {
        EdgeStroke(
            width = 1.15.dp,
            bevel = 3.dp,
            color = Color.White.copy(alpha = if (isDark) 0.22f else 0.28f),
            primary = EdgeLightSource(0.5f, -0.3f, -0.05f, intensity = 0.72f),
            secondary = EdgeLightSource(0.5f, 0.8f, -0.5f, intensity = 0.52f),
            peak = EdgePeak.Dual,
        )
    }

    val tabsBackdrop = rememberLayerBackdrop()
    val combinedBackdrop = rememberCombinedDockBackdrop(backdrop, tabsBackdrop)
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (bottomInset != 0.dp) 8.dp + bottomInset else 28.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .padding(bottom = bottomPadding)
            .height(64.dp),
    ) {
        val slotWidth = maxWidth / items.size
        val slotWidthPx = with(density) { slotWidth.toPx() }.coerceAtLeast(1f)
        val activeIndex = indicatorPosition.roundToInt().coerceIn(0, items.lastIndex)
        val indicatorX = slotWidth * indicatorPosition + 4.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .dropShadow(
                    shape = capsule,
                    shadow = Shadow(
                        radius = 10.dp,
                        color = Color.Black,
                        alpha = if (isDark) 0.22f else 0.12f,
                    ),
                )
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { capsule },
                    effects = {
                        padding = maxOf(padding, 40.dp.toPx())
                        colorControls(brightness = 0f, contrast = 1.06f, saturation = 1.62f)
                        blur(3.5.dp.toPx(), 3.5.dp.toPx())
                        liquidLens(
                            refractionHeight = 30.dp.toPx(),
                            refractionAmount = 34.dp.toPx(),
                            depthEffect = true,
                        )
                    },
                    onDrawFront = { drawEdgeStroke(capsule, rimStroke, 0.92f) },
                    onDrawSurface = {
                        drawRect(surfaceColor.copy(alpha = if (isDark) 0.24f else 0.19f))
                    },
                ),
        )

        // Invisible tab-content capture: the selected lens refracts both the page and the
        // tab layer, rather than just drawing another translucent grey pill.
        Row(
            modifier = Modifier
                .fillMaxSize()
                .alpha(0f)
                .layerBackdrop(tabsBackdrop)
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { capsule },
                    effects = {
                        colorControls(brightness = 0f, contrast = 1.03f, saturation = 1.5f)
                        blur(3.dp.toPx(), 3.dp.toPx())
                    },
                    onDrawSurface = {
                        drawRect(surfaceColor.copy(alpha = 0.18f))
                    },
                )
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                DockTabContent(
                    item = item,
                    tint = if (index == activeIndex) selectedColor else unselectedColor,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = indicatorX)
                .width((slotWidth - 8.dp).coerceAtLeast(0.dp))
                .height(56.dp)
                .drawBackdrop(
                    backdrop = combinedBackdrop,
                    shape = { capsule },
                    effects = {
                        padding = maxOf(padding, 28.dp.toPx())
                        colorControls(brightness = 0.015f, contrast = 1.08f, saturation = 1.75f)
                        blur(2.5.dp.toPx(), 2.5.dp.toPx())
                        liquidLens(
                            refractionHeight = 18.dp.toPx(),
                            refractionAmount = 28.dp.toPx(),
                            depthEffect = true,
                            chromaticAberration = 0.9f,
                        )
                    },
                    onDrawFront = {
                        drawEdgeStroke(capsule, lensStroke, 0.98f)
                    },
                    onDrawSurface = {
                        drawRect(
                            if (isDark) Color.White.copy(alpha = 0.065f)
                            else Color.Black.copy(alpha = 0.045f),
                        )
                    },
                )
                .drawBackdrop(
                    backdrop = combinedBackdrop,
                    shape = { capsule },
                    effects = {},
                    onDrawSurface = {},
                    layerBlock = {
                        scaleX = indicatorScale
                        scaleY = indicatorScale
                    },
                ),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val tint by animateColorAsState(
                    targetValue = if (index == activeIndex) selectedColor else unselectedColor,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 720f),
                    label = "nova-liquid-dock-tint",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelectLatest(index) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    DockTabContent(item = item, tint = tint)
                }
            }
        }
    }.pointerInput(items.size, slotWidthPxKey(maxWidth = maxWidth, density = density)) {
        detectHorizontalDragGestures(
            onDragStart = { position ->
                isDragging = true
                dragPosition = ((position.x / slotWidthPx).coerceIn(0f, items.lastIndex.toFloat()))
            },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                val logicalDelta = if (layoutDirection == LayoutDirection.Ltr) dragAmount else -dragAmount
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
    }
}

@Composable
private fun DockTabContent(
    item: LiquidGlassDockItem,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MiuixIcon(
            imageVector = item.icon,
            contentDescription = item.contentDescription,
            tint = tint,
            modifier = Modifier.height(24.dp).width(24.dp),
        )
        MiuixText(item.label, fontSize = 11.sp, color = tint, maxLines = 1)
    }
}

private fun slotWidthPxKey(maxWidth: androidx.compose.ui.unit.Dp, density: androidx.compose.ui.unit.Density): Int =
    with(density) { (maxWidth.toPx()).roundToInt() }

private fun BackdropEffectScope.liquidLens(
    refractionHeight: Float,
    refractionAmount: Float,
    depthEffect: Boolean = false,
    chromaticAberration: Float = 0f,
) {
    if (!isRuntimeShaderSupported() || refractionHeight <= 0f || refractionAmount <= 0f) return
    if (padding < refractionAmount) padding = refractionAmount
    val scale = downscaleFactor.coerceAtLeast(1f)

    runtimeShaderEffect(
        key = if (chromaticAberration > 0f) "PiliPlusNovaLiquidLensDispersion" else "PiliPlusNovaLiquidLens",
        shaderString = NOVA_LENS_SHADER,
        uniformShaderName = "content",
    ) {
        setFloatUniform("size", size.width / scale, size.height / scale)
        setFloatUniform("offset", -padding / scale, -padding / scale)
        setFloatUniform("refractionHeight", refractionHeight / scale)
        setFloatUniform("refractionAmount", refractionAmount / scale)
        setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
        setFloatUniform("chromaticAberration", chromaticAberration)
    }
}

private const val NOVA_LENS_SHADER = """
uniform shader content;
uniform float2 size;
uniform float2 offset;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;

float roundedRectDistance(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - (halfSize - float2(radius));
    float outside = length(max(q, 0.0)) - radius;
    float inside = min(max(q.x, q.y), 0.0);
    return outside + inside;
}

float2 roundedRectGradient(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - (halfSize - float2(radius));
    if (q.x >= 0.0 || q.y >= 0.0) {
        return sign(p) * normalize(max(q, 0.0));
    }
    float gx = step(q.y, q.x);
    return sign(p) * float2(gx, 1.0 - gx);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centered = (coord + offset) - halfSize;
    float radius = min(halfSize.x, halfSize.y);
    float sd = roundedRectDistance(centered, halfSize, radius);

    if (-sd >= refractionHeight) return content.eval(coord);

    sd = min(sd, 0.0);
    float t = clamp(1.0 - (-sd / refractionHeight), 0.0, 1.0);
    float displacement = (1.0 - sqrt(max(1.0 - t * t, 0.0))) * refractionAmount;
    float2 gradient = roundedRectGradient(centered, halfSize, radius);
    if (depthEffect > 0.0) {
        gradient += depthEffect * normalize(centered + float2(0.001, 0.001));
    }
    gradient = normalize(gradient);
    float2 refracted = coord + displacement * gradient;

    if (chromaticAberration > 0.0) {
        float2 split = displacement * gradient * chromaticAberration * 0.055;
        half4 center = content.eval(refracted);
        half4 red = content.eval(refracted + split);
        half4 blue = content.eval(refracted - split);
        center.r = red.r;
        center.b = blue.b;
        return center;
    }
    return content.eval(refracted);
}
"""
