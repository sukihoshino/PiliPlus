package dev.sukihoshino.piliplus.miuix.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.colorControls
import top.yukonga.miuix.kmp.blur.drawBackdrop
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

@Composable
fun LiquidGlassDock(
    items: List<LiquidGlassDockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val surfaceColor = MiuixTheme.colorScheme.surfaceContainer
    val selectedColor = MiuixTheme.colorScheme.primary
    val unselectedColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val shape = CircleShape

    val rimStroke = remember(isDark) {
        EdgeStroke(
            width = 1.dp,
            bevel = 2.dp,
            color = Color.White.copy(alpha = if (isDark) 0.14f else 0.22f),
            primary = EdgeLightSource(0.5f, -0.3f, -0.05f),
            secondary = EdgeLightSource(0.5f, 0.8f, -0.5f, intensity = 0.4f),
            peak = EdgePeak.Dual,
        )
    }
    val indicatorStroke = remember(isDark) {
        EdgeStroke(
            width = 1.1.dp,
            bevel = 2.8.dp,
            color = Color.White.copy(alpha = if (isDark) 0.18f else 0.25f),
            primary = EdgeLightSource(0.5f, -0.3f, -0.05f, intensity = 0.65f),
            secondary = EdgeLightSource(0.5f, 0.8f, -0.5f, intensity = 0.48f),
            peak = EdgePeak.Dual,
        )
    }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (navInset != 0.dp) 8.dp + navInset else 28.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .padding(bottom = bottomPadding)
            .height(64.dp),
    ) {
        val slotWidth = maxWidth / items.size
        val activeIndex = selectedIndex.coerceIn(0, items.lastIndex)
        val indicatorOffset by animateDpAsState(
            targetValue = slotWidth * activeIndex + 4.dp,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
            label = "nova-liquid-dock-indicator",
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .dropShadow(
                    shape = shape,
                    shadow = Shadow(
                        radius = 10.dp,
                        color = Color.Black,
                        alpha = if (isDark) 0.22f else 0.12f,
                    ),
                )
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        padding = maxOf(padding, 40.dp.toPx())
                        colorControls(brightness = 0f, contrast = 1.02f, saturation = 1.45f)
                        blur(4.dp.toPx(), 4.dp.toPx())
                        liquidLens(24.dp.toPx(), 24.dp.toPx())
                    },
                    onDrawFront = { drawEdgeStroke(shape, rimStroke, 0.82f) },
                    onDrawSurface = { drawRect(surfaceColor.copy(alpha = 0.40f)) },
                ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = indicatorOffset)
                .width((slotWidth - 8.dp).coerceAtLeast(0.dp))
                .height(56.dp)
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        padding = maxOf(padding, 24.dp.toPx())
                        colorControls(brightness = 0.01f, contrast = 1.05f, saturation = 1.55f)
                        blur(3.dp.toPx(), 3.dp.toPx())
                        liquidLens(10.dp.toPx(), 14.dp.toPx(), depthEffect = true, chromaticAberration = 0.5f)
                    },
                    onDrawFront = { drawEdgeStroke(shape, indicatorStroke, 0.95f) },
                    onDrawSurface = {
                        drawRect(if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.075f))
                        drawRect(Color.Black.copy(alpha = 0.025f))
                    },
                ),
        )

        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val tint by animateColorAsState(
                    targetValue = if (index == activeIndex) selectedColor else unselectedColor,
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                    label = "nova-liquid-dock-tint",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelect(index) }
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
                    MiuixText(item.label, fontSize = 11.sp, color = tint, maxLines = 1)
                }
            }
        }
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
        key = if (chromaticAberration > 0f) "PiliPlusLiquidLensDispersion" else "PiliPlusLiquidLens",
        shaderString = LIQUID_LENS_SHADER,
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

private const val LIQUID_LENS_SHADER = """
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
    float2 gradient;
    if (q.x >= 0.0 || q.y >= 0.0) {
        gradient = sign(p) * normalize(max(q, 0.0));
    } else {
        float gx = step(q.y, q.x);
        gradient = sign(p) * float2(gx, 1.0 - gx);
    }
    return gradient;
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centered = (coord + offset) - halfSize;
    float radius = min(halfSize.x, halfSize.y);
    float sd = roundedRectDistance(centered, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);
    float t = clamp(1.0 - (-sd / refractionHeight), 0.0, 1.0);
    float distance = (1.0 - sqrt(max(1.0 - t * t, 0.0))) * refractionAmount;
    float2 gradient = roundedRectGradient(centered, halfSize, radius);
    if (depthEffect > 0.0) {
        gradient += depthEffect * normalize(centered + float2(0.001, 0.001));
    }
    gradient = normalize(gradient);
    float2 refracted = coord + distance * gradient;
    if (chromaticAberration > 0.0) {
        float2 split = distance * gradient * chromaticAberration * 0.045;
        half4 centerColor = content.eval(refracted);
        half4 redColor = content.eval(refracted + split);
        half4 blueColor = content.eval(refracted - split);
        centerColor.r = redColor.r;
        centerColor.b = blueColor.b;
        return centerColor;
    }
    return content.eval(refracted);
}
"""
