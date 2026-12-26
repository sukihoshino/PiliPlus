package dev.sukihoshino.piliplus.miuix.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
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
import top.yukonga.miuix.kmp.material.sensor.rememberDeviceTilt
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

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
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val surfaceColor = MiuixTheme.colorScheme.surfaceContainer
    val selectedColor = MiuixTheme.colorScheme.primary
    val unselectedColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val capsule = CircleShape
    val selected = selectedIndex.coerceIn(0, items.lastIndex)
    val onSelectLatest by rememberUpdatedState(onSelect)
    val dockInteraction = remember { MutableInteractionSource() }
    val itemPressed by dockInteraction.collectIsPressedAsState()

    var dragPosition by remember { mutableFloatStateOf(selected.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var touchPosition by remember { mutableStateOf(Offset.Zero) }
    val pressProgress by animateFloatAsState(
        targetValue = if (isDragging || itemPressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 520f),
        label = "nova-dock-press-progress",
    )
    val dragStretch by animateFloatAsState(
        targetValue = if (isDragging) 0.055f else 0f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 460f),
        label = "nova-dock-drag-stretch",
    )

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

    val tilt by rememberDeviceTilt(smoothing = 0.18f)
    val tiltAngle = if (abs(tilt.gravityX) + abs(tilt.gravityY) > 0.03f) {
        atan2(tilt.gravityY, tilt.gravityX)
    } else {
        -1.5707963f
    }
    val lightX = (0.5f + cos(tiltAngle) * 0.58f).coerceIn(0.02f, 0.98f)
    val lightY = (0.70f + sin(tiltAngle) * 0.66f).coerceIn(0.02f, 0.98f)
    val oppositeX = (0.5f - cos(tiltAngle) * 0.52f).coerceIn(0.02f, 0.98f)
    val oppositeY = (0.70f - sin(tiltAngle) * 0.58f).coerceIn(0.02f, 0.98f)
    val rimStroke = remember(isDark, lightX, lightY, oppositeX, oppositeY) {
        EdgeStroke(
            width = 1.dp,
            bevel = 2.8.dp,
            color = Color.White.copy(alpha = if (isDark) 0.20f else 0.27f),
            primary = EdgeLightSource(lightX, lightY, -0.16f, intensity = 0.88f),
            secondary = EdgeLightSource(oppositeX, oppositeY, -0.42f, intensity = 0.52f),
            peak = EdgePeak.Dual,
        )
    }
    val lensStroke = remember(isDark, lightX, lightY, oppositeX, oppositeY) {
        EdgeStroke(
            width = 1.25.dp,
            bevel = 3.8.dp,
            color = Color.White.copy(alpha = if (isDark) 0.25f else 0.32f),
            primary = EdgeLightSource(lightX, lightY, -0.08f, intensity = 1.05f),
            secondary = EdgeLightSource(oppositeX, oppositeY, -0.48f, intensity = 0.66f),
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
            .height(64.dp)
            .pointerInput(items.size) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    touchPosition = down.position
                    waitForUpOrCancellation(pass = PointerEventPass.Initial)
                }
            }
            .pointerInput(items.size, selected, layoutDirection) {
                val slotWidthPx = (size.width.toFloat() / items.size).coerceAtLeast(1f)
                detectHorizontalDragGestures(
                    onDragStart = { position ->
                        isDragging = true
                        touchPosition = position
                        dragPosition = (position.x / slotWidthPx)
                            .coerceIn(0f, items.lastIndex.toFloat())
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        touchPosition = change.position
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
            },
    ) {
        val slotWidth = maxWidth / items.size
        val slotWidthPx = with(density) { slotWidth.toPx() }.coerceAtLeast(1f)
        val activeIndex = indicatorPosition.roundToInt().coerceIn(0, items.lastIndex)
        val indicatorX = slotWidth * indicatorPosition + 4.dp
        val horizontalInsetPx = with(density) { 4.dp.toPx() }
        val lensWidthPx = (slotWidthPx - with(density) { 8.dp.toPx() }).coerceAtLeast(1f)
        val localLensTouch = Offset(
            x = (touchPosition.x - slotWidthPx * indicatorPosition - horizontalInsetPx).coerceIn(0f, lensWidthPx),
            y = touchPosition.y.coerceIn(0f, with(density) { 56.dp.toPx() }),
        )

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
                        padding = maxOf(padding, 44.dp.toPx())
                        colorControls(brightness = 0.005f, contrast = 1.08f, saturation = 1.72f)
                        blur(3.dp.toPx(), 3.dp.toPx())
                        liquidLens(
                            refractionHeight = 28.dp.toPx() + 8.dp.toPx() * pressProgress,
                            refractionAmount = 32.dp.toPx() + 10.dp.toPx() * pressProgress,
                            depthEffect = true,
                        )
                    },
                    onDrawFront = {
                        drawEdgeStroke(capsule, rimStroke, 0.78f + 0.30f * pressProgress)
                        if (pressProgress > 0.01f) {
                            drawSpecularSpot(
                                center = touchPosition,
                                progress = pressProgress,
                                radius = size.minDimension * 1.75f,
                            )
                        }
                    },
                    onDrawSurface = {
                        drawRect(surfaceColor.copy(alpha = if (isDark) 0.13f else 0.10f))
                    },
                    layerBlock = {
                        val elastic = 1f + (16.dp.toPx() / size.width.coerceAtLeast(1f)) * pressProgress
                        scaleX = elastic + dragStretch * 0.20f
                        scaleY = 1f + pressProgress * 0.012f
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
                        colorControls(brightness = 0.02f, contrast = 1.12f, saturation = 1.92f)
                        blur(2.dp.toPx(), 2.dp.toPx())
                        liquidLens(
                            refractionHeight = 12.dp.toPx() + 18.dp.toPx() * pressProgress,
                            refractionAmount = 18.dp.toPx() + 30.dp.toPx() * pressProgress,
                            depthEffect = true,
                            chromaticAberration = 0.45f + 0.55f * pressProgress,
                        )
                    },
                    onDrawFront = {
                        drawEdgeStroke(capsule, lensStroke, 0.72f + 0.50f * pressProgress)
                        if (pressProgress > 0.01f) {
                            drawSpecularSpot(
                                center = localLensTouch,
                                progress = pressProgress,
                                radius = size.minDimension * 1.8f,
                            )
                        }
                    },
                    onDrawSurface = {
                        drawRect(
                            if (isDark) Color.White.copy(alpha = 0.035f)
                            else Color.White.copy(alpha = 0.025f),
                        )
                        drawRect(Color.Black.copy(alpha = 0.018f * pressProgress))
                    },
                    layerBlock = {
                        val squeeze = dragStretch * 0.12f
                        scaleX = 1f + 0.055f * pressProgress + squeeze
                        scaleY = 1f + 0.045f * pressProgress - squeeze * 0.25f
                    },
                )
                .graphicsLayer {
                    scaleX = indicatorScale
                    scaleY = indicatorScale
                },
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
                            interactionSource = dockInteraction,
                            indication = null,
                        ) {
                            touchPosition = Offset(
                                x = slotWidthPx * (index + 0.5f),
                                y = with(density) { 32.dp.toPx() },
                            )
                            onSelectLatest(index)
                        }
                        .graphicsLayer {
                            scaleX = 1f + pressProgress * 0.20f
                            scaleY = 1f + pressProgress * 0.20f
                        }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    DockTabContent(item = item, tint = tint)
                }
            }
        }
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
        setFloatUniform("refractionAmount", -refractionAmount / scale)
        setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
        setFloatUniform("chromaticAberration", chromaticAberration)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSpecularSpot(
    center: Offset,
    progress: Float,
    radius: Float,
) {
    if (progress <= 0f) return
    val intensity = progress.coerceIn(0f, 1f)
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color.White.copy(alpha = 0.26f * intensity),
                0.22f to Color.White.copy(alpha = 0.13f * intensity),
                0.58f to Color.White.copy(alpha = 0.035f * intensity),
                1f to Color.Transparent,
            ),
            center = center,
            radius = radius.coerceAtLeast(1f),
        ),
        blendMode = BlendMode.Plus,
    )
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
        float edgeStrength = clamp(1.0 - (-sd / refractionHeight), 0.0, 1.0);
        float2 split = displacement * gradient * chromaticAberration * edgeStrength * 0.16;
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
