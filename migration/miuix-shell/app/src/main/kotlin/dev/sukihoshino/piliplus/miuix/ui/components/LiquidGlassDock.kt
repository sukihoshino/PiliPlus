package dev.sukihoshino.piliplus.miuix.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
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
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import dev.sukihoshino.piliplus.miuix.ui.components.rememberCombinedDockBackdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.colorControls
import top.yukonga.miuix.kmp.blur.drawBackdrop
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
    var pressedIndex by remember { mutableIntStateOf(-1) }
    // Keep a local selected index so the lens responds immediately to taps, while
    // still accepting navigation changes coming from the parent shell.
    var currentSelectedIndex by remember { mutableIntStateOf(selected) }
    // One position source owns both the release animation and external tab changes.
    // This prevents switching from the live drag coordinate to a stale animation value.
    val lensPosition = remember { Animatable(selected.toFloat()) }
    val animationScope = rememberCoroutineScope()

    var dragPosition by remember { mutableFloatStateOf(selected.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var dragDirection by remember { mutableFloatStateOf(0f) }
    var dragSpeed by remember { mutableFloatStateOf(0f) }
    var dragVelocity by remember { mutableFloatStateOf(0f) }
    var dragTouchX by remember { mutableFloatStateOf(0f) }
    val pressProgress by animateFloatAsState(
        targetValue = if (isDragging || pressedIndex >= 0) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 520f),
        label = "nova-dock-press-progress",
    )
    val dragFlowStrength by animateFloatAsState(
        targetValue = if (isDragging) dragSpeed else 0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "nova-dock-flow-strength",
    )
    val velocityDeformation by animateFloatAsState(
        targetValue = if (isDragging) dragVelocity.coerceIn(-7f, 7f) else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 300f),
        label = "nova-dock-velocity-deformation",
    )
    val dragStretch by animateFloatAsState(
        targetValue = if (isDragging) 0.035f + dragFlowStrength * 0.10f else 0f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 460f),
        label = "nova-dock-drag-stretch",
    )

    LaunchedEffect(selected, items.size) {
        // Parent navigation is authoritative for external tab changes. Local drag/tap
        // selection is already synchronized, so its callback cannot restart the lens.
        if (selected != currentSelectedIndex) {
            currentSelectedIndex = selected
            if (!isDragging) {
                lensPosition.animateTo(
                    targetValue = selected.toFloat(),
                    animationSpec = spring(dampingRatio = 0.90f, stiffness = 620f),
                )
            }
        }
    }

    // The drag coordinate is shown directly. As soon as a gesture ends, lensPosition
    // has first been snapped to that exact coordinate and then animates to the target.
    val indicatorPosition = if (isDragging) dragPosition else lensPosition.value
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

    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (bottomInset != 0.dp) 8.dp + bottomInset else 28.dp
    val tabsBackdrop = rememberLayerBackdrop()
    val indicatorBackdrop = rememberCombinedDockBackdrop(backdrop, tabsBackdrop)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .padding(bottom = bottomPadding)
            .height(64.dp)
            .pointerInput(items.size, layoutDirection) {
                val horizontalInsetPx = 4.dp.toPx()
                val slotWidthPx = ((size.width.toFloat() - horizontalInsetPx * 2f) / items.size).coerceAtLeast(1f)
                val velocityTracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = { position ->
                        velocityTracker.resetTracking()
                        velocityTracker.addPosition(0L, position)
                        isDragging = true
                        dragDirection = 0f
                        dragSpeed = 0f
                        dragVelocity = 0f
                        dragTouchX = position.x
                        val logicalX = if (layoutDirection == LayoutDirection.Ltr) {
                            position.x
                        } else {
                            size.width - position.x
                        }
                        // The lens translation represents its left edge. Subtract half
                        // a slot so the center of the glass stays under the fingertip.
                        dragPosition = ((logicalX - horizontalInsetPx - slotWidthPx * 0.5f) / slotWidthPx)
                            .coerceIn(0f, items.lastIndex.toFloat())
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val logicalDelta = if (layoutDirection == LayoutDirection.Ltr) dragAmount else -dragAmount
                        dragDirection = if (logicalDelta >= 0f) 1f else -1f
                        dragVelocity = velocityTracker.calculateVelocity().x * (if (layoutDirection == LayoutDirection.Ltr) 1f else -1f) / slotWidthPx
                        dragTouchX = change.position.x
                        // Derive the lens coordinate from the current pointer position,
                        // not accumulated deltas, so dropped/coalesced frames cannot desync it.
                        val logicalX = if (layoutDirection == LayoutDirection.Ltr) {
                            change.position.x
                        } else {
                            size.width - change.position.x
                        }
                        dragPosition = ((logicalX - horizontalInsetPx - slotWidthPx * 0.5f) / slotWidthPx)
                            .coerceIn(0f, items.lastIndex.toFloat())
                        // Keep slow swipes optically alive while faster movement gains a longer glass wake.
                        dragSpeed = (0.18f + abs(logicalDelta) / slotWidthPx * 7.0f).coerceIn(0.18f, 1f)
                    },
                    onDragEnd = {
                        val releasePosition = dragPosition
                        val target = releasePosition.roundToInt().coerceIn(0, items.lastIndex)
                        currentSelectedIndex = target
                        dragSpeed = 0f
                        dragVelocity = 0f
                        dragDirection = 0f
                        animationScope.launch {
                            // Keep the lens at the finger's release point when switching
                            // away from drag mode; never resume from the previous tab.
                            lensPosition.snapTo(releasePosition)
                            isDragging = false
                            lensPosition.animateTo(
                                targetValue = target.toFloat(),
                                animationSpec = spring(dampingRatio = 0.90f, stiffness = 620f),
                            )
                        }
                        onSelectLatest(target)
                    },
                    onDragCancel = {
                        val releasePosition = dragPosition
                        val returnTarget = currentSelectedIndex.toFloat()
                        dragSpeed = 0f
                        dragVelocity = 0f
                        dragDirection = 0f
                        animationScope.launch {
                            lensPosition.snapTo(releasePosition)
                            isDragging = false
                            lensPosition.animateTo(
                                targetValue = returnTarget,
                                animationSpec = spring(dampingRatio = 0.90f, stiffness = 620f),
                            )
                        }
                    },
                )
            },
    ) {
        // The icon Row and moving lens share the same 4.dp horizontal inset.
        val indicatorSlotWidth = (maxWidth - 8.dp) / items.size
        val slotWidth = indicatorSlotWidth
        val slotWidthPx = with(density) { slotWidth.toPx() }.coerceAtLeast(1f)
        val activeIndex = indicatorPosition.roundToInt().coerceIn(0, items.lastIndex)
        val indicatorSlotWidthPx = with(density) { indicatorSlotWidth.toPx() }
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
                        colorControls(brightness = 0f, contrast = 1f, saturation = 1.5f)
                        blur(4.dp.toPx(), 4.dp.toPx())
                        liquidLens(
                            refractionHeight = 24.dp.toPx(),
                            refractionAmount = 24.dp.toPx(),
                            depthEffect = false,
                            pressProgress = pressProgress,
                        )
                    },
                    onDrawFront = {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.14f * pressProgress),
                                    Color.White.copy(alpha = 0.055f * pressProgress),
                                    Color.Transparent,
                                ),
                                center = Offset(
                                    dragTouchX.coerceIn(0f, size.width),
                                    size.height * 0.5f,
                                ),
                                radius = size.minDimension * 1.15f,
                            ),
                            blendMode = BlendMode.Plus,
                        )
                        drawEdgeStroke(capsule, rimStroke, 0.78f + 0.16f * pressProgress)
                        val glintAlpha = 0.09f + 0.045f * pressProgress
                        drawLine(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = glintAlpha * 0.35f),
                                    Color.White.copy(alpha = glintAlpha),
                                    Color.White.copy(alpha = glintAlpha * 0.25f),
                                    Color.Transparent,
                                ),
                            ),
                            start = Offset(size.width * 0.22f, 2.2.dp.toPx()),
                            end = Offset(size.width * 0.78f, 2.2.dp.toPx()),
                            strokeWidth = 0.9.dp.toPx(),
                        )
                    },
                    onDrawSurface = {
                        drawRect(surfaceColor.copy(alpha = if (isDark) 0.30f else 0.24f))
                    },
                    layerBlock = {
                        // The capsule stays optically stable; only the active lens deforms.
                        scaleX = 1f + dragStretch * 0.20f
                        scaleY = 1f - pressProgress * 0.006f
                    },
                ),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp)
                .layerBackdrop(tabsBackdrop),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val itemInteraction = remember(index) { MutableInteractionSource() }
                val isItemPressed by itemInteraction.collectIsPressedAsState()
                LaunchedEffect(isItemPressed, index) {
                    if (isItemPressed) {
                        pressedIndex = index
                        // The parent drag detector exclusively owns dragPosition.
                        // Writing it here can race with onDragStart/onHorizontalDrag
                        // and pull the lens back to the original pressed tab.
                        dragTouchX = (index + 0.5f) * slotWidthPx
                    } else if (pressedIndex == index) {
                        pressedIndex = -1
                    }
                }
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
                            interactionSource = itemInteraction,
                            indication = null,
                        ) {
                            // Continue from the currently visible lens position on taps,
                            // then settle to the newly selected item.
                            val startPosition = if (isDragging) dragPosition else lensPosition.value
                            currentSelectedIndex = index
                            isDragging = false
                            dragSpeed = 0f
                            dragVelocity = 0f
                            dragDirection = 0f
                            animationScope.launch {
                                lensPosition.snapTo(startPosition)
                                lensPosition.animateTo(
                                    targetValue = index.toFloat(),
                                    animationSpec = spring(dampingRatio = 0.90f, stiffness = 620f),
                                )
                            }
                            onSelectLatest(index)
                        }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    DockTabContent(item = item, tint = tint)
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 4.dp)
                // Translate the actual indicator layer before drawBackdrop. The backdrop
                // therefore receives the lens's new global coordinates on every frame.
                .graphicsLayer {
                    // Read snapshot state inside the layer block. This updates only the
                    // graphics layer each pointer frame instead of recomposing the full
                    // shader/backdrop subtree, keeping the glass synchronized to touch.
                    val livePosition = if (isDragging) dragPosition else lensPosition.value
                    translationX = (if (layoutDirection == LayoutDirection.Ltr) 1f else -1f) *
                        indicatorSlotWidthPx * livePosition
                }
                .width(indicatorSlotWidth.coerceAtLeast(0.dp))
                .height(56.dp)
                .drawBackdrop(
                    backdrop = indicatorBackdrop,
                    shape = { capsule },
                    effects = {
                        padding = maxOf(padding, 28.dp.toPx())
                        colorControls(brightness = 0.008f, contrast = 1.055f, saturation = 1.36f)
                        blur(1.4.dp.toPx(), 1.4.dp.toPx())
                        liquidLens(
                            refractionHeight = 10.dp.toPx() + 3.dp.toPx() * pressProgress,
                            refractionAmount = 14.dp.toPx() + 2.dp.toPx() * pressProgress,
                            depthEffect = true,
                            chromaticAberration = 0.5f,
                            pressProgress = pressProgress,
                            dragDirection = dragDirection,
                            dragStrength = dragFlowStrength,
                        )
                    },
                    onDrawFront = {
                        drawEdgeStroke(capsule, lensStroke, 0.76f + 0.20f * pressProgress)
                        val glintAlpha = 0.12f + 0.075f * pressProgress
                        drawLine(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = glintAlpha * 0.30f),
                                    Color.White.copy(alpha = glintAlpha),
                                    Color.White.copy(alpha = glintAlpha * 0.30f),
                                    Color.Transparent,
                                ),
                            ),
                            start = Offset(size.width * 0.24f, 2.4.dp.toPx()),
                            end = Offset(size.width * 0.76f, 2.4.dp.toPx()),
                            strokeWidth = 1.dp.toPx(),
                        )
                    },
                    onDrawSurface = {
                        drawRect(
                            if (isDark) Color.White.copy(alpha = 0.028f)
                            else Color.White.copy(alpha = 0.020f),
                        )
                    },
                    layerBlock = {
                        val squeeze = dragStretch * 0.12f
                        val velocity = velocityDeformation * 0.018f
                        // Pressure flattens the glass; measured drag velocity gives it a directional elastic response.
                        scaleX = 1f + 0.018f * pressProgress + squeeze + velocity
                        scaleY = 1f - 0.052f * pressProgress - squeeze * 0.25f - velocity * 0.28f
                    },
                )
                .graphicsLayer {
                    scaleX = indicatorScale
                    scaleY = indicatorScale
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


internal fun BackdropEffectScope.liquidLens(
    refractionHeight: Float,
    refractionAmount: Float,
    depthEffect: Boolean = false,
    chromaticAberration: Float = 0f,
    pressProgress: Float = 0f,
    dragDirection: Float = 0f,
    dragStrength: Float = 0f,
) {
    if (!isRuntimeShaderSupported() || refractionHeight <= 0f || refractionAmount <= 0f) return
    if (padding < refractionAmount) padding = refractionAmount
    val scale = downscaleFactor.coerceAtLeast(1f)

    runtimeShaderEffect(
        key = if (chromaticAberration > 0f) "PiliPlusPhysicalLensDispersionV2" else "PiliPlusPhysicalLensV2",
        shaderString = NOVA_LENS_SHADER,
        uniformShaderName = "content",
    ) {
        setFloatUniform("size", size.width / scale, size.height / scale)
        setFloatUniform("offset", -padding / scale, -padding / scale)
        setFloatUniform("refractionHeight", refractionHeight / scale)
        setFloatUniform("refractionAmount", refractionAmount / scale)
        setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
        setFloatUniform("chromaticAberration", chromaticAberration)
        setFloatUniform("pressProgress", pressProgress)
        setFloatUniform("dragDirection", dragDirection)
        setFloatUniform("dragStrength", dragStrength)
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
uniform float pressProgress;
uniform float dragDirection;
uniform float dragStrength;

float roundedRectDistance(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - (halfSize - float2(radius));
    float outside = length(max(q, 0.0)) - radius;
    float inside = min(max(q.x, q.y), 0.0);
    return outside + inside;
}

float2 roundedRectNormal(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - (halfSize - float2(radius));
    if (q.x > 0.0 || q.y > 0.0) {
        return normalize(max(q, 0.0)) * sign(p);
    }
    if (q.x > q.y) return float2(sign(p.x), 0.0);
    return float2(0.0, sign(p.y));
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centered = (coord + offset) - halfSize;
    float radius = min(halfSize.x, halfSize.y);
    float sd = roundedRectDistance(centered, halfSize, radius);
    float depth = max(-sd, 0.0);

    // Refraction fades smoothly from the rim into a stable, undistorted centre.
    float edge = 1.0 - smoothstep(0.0, max(refractionHeight, 0.001), depth);
    float fresnel = edge * edge * (3.0 - 2.0 * edge);
    if (fresnel <= 0.001) return content.eval(coord);

    float2 normal = roundedRectNormal(centered, halfSize, radius);
    float radial = clamp(length(centered / max(halfSize, float2(1.0))), 0.0, 1.0);
    float2 opticalNormal = normalize(
        normal + depthEffect * 0.12 * radial * normalize(centered + float2(0.001, 0.001))
    );

    // Negative displacement bends scenery inward at the convex edge of the glass.
    float displacement = -refractionAmount * fresnel;
    // A fingertip pressure field pushes the sampled scenery radially outward,
    // creating a shallow concave-glass impression instead of scaling a plastic pill.
    float pressureRadius = length(centered / max(halfSize, float2(1.0)));
    float pressureMask = (1.0 - smoothstep(0.02, 0.88, pressureRadius)) * pressProgress;
    float2 pressureDirection = normalize(centered + float2(0.001, 0.001));
    float2 pressureOffset = pressureDirection * refractionAmount * 0.34 * pressureMask;
    // Directional shear makes scenery flow through the moving lens.
    // Flow spans the lens interior and rim; the directional wake is stronger
    // on the trailing half, so the background appears to shear through thick glass.
    float alongDrag = centered.x * dragDirection / max(halfSize.x, 1.0);
    float trailingWake = 0.35 + 0.65 * (1.0 - smoothstep(-0.35, 0.95, alongDrag));
    float flowMask = (1.0 - smoothstep(0.08, 1.18, pressureRadius)) * trailingWake;
    float flowAmount = dragDirection * dragStrength * refractionAmount * 1.55 * flowMask;
    float verticalCurl = -dragDirection * dragStrength * refractionAmount * 0.20
        * (centered.y / max(halfSize.y, 1.0)) * flowMask;
    float2 flowOffset = float2(-flowAmount, verticalCurl);
    float2 refractedCoord = coord + opticalNormal * displacement + pressureOffset + flowOffset;
    half4 result = content.eval(refractedCoord);

    // Sub-pixel red/blue separation gives a restrained glass fringe without an RGB glitch.
    float spectrum = chromaticAberration * fresnel * 0.65;
    if (spectrum > 0.001) {
        float2 spectralOffset = opticalNormal * spectrum;
        half4 redSample = content.eval(refractedCoord - spectralOffset);
        half4 blueSample = content.eval(refractedCoord + spectralOffset);
        result.r = mix(result.r, redSample.r, 0.72);
        result.b = mix(result.b, blueSample.b, 0.72);
    }
    return result;
}
"""
