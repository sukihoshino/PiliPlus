package dev.sukihoshino.piliplus.miuix.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sukihoshino.piliplus.miuix.ui.components.rememberCombinedDockBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.colorControls
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.drawEdgeStroke
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class LiquidGlassModeItem(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@Composable
fun LiquidGlassModeTabs(
    items: List<LiquidGlassModeItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val capsule = RoundedCornerShape(20.dp)
    val tabsBackdrop = rememberLayerBackdrop()
    val activeBackdrop = rememberCombinedDockBackdrop(backdrop, tabsBackdrop)
    val selected = selectedIndex.coerceIn(0, items.lastIndex)
    val animationScope = rememberCoroutineScope()
    val lens = remember { Animatable(selected.toFloat()) }
    var pressedIndex by remember { mutableIntStateOf(-1) }
    val pressProgress by animateFloatAsState(
        targetValue = if (pressedIndex >= 0) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "login-glass-press",
    )
    LaunchedEffect(selected, items.size) {
        lens.animateTo(
            selected.toFloat(),
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 560f),
        )
    }
    val rim = remember(isDark) {
        EdgeStroke(
            width = 1.dp,
            bevel = 3.dp,
            color = Color.White.copy(alpha = if (isDark) 0.23f else 0.30f),
            primary = EdgeLightSource(0.22f, 0.10f, -0.12f, intensity = 0.92f),
            secondary = EdgeLightSource(0.82f, 0.88f, -0.40f, intensity = 0.48f),
            peak = EdgePeak.Dual,
        )
    }
    val lensRim = remember(isDark) {
        EdgeStroke(
            width = 1.15.dp,
            bevel = 3.8.dp,
            color = Color.White.copy(alpha = if (isDark) 0.30f else 0.38f),
            primary = EdgeLightSource(0.20f, 0.08f, -0.08f, intensity = 1.02f),
            secondary = EdgeLightSource(0.84f, 0.92f, -0.45f, intensity = 0.62f),
            peak = EdgePeak.Dual,
        )
    }
    BoxWithConstraints(
        modifier = modifier.height(62.dp),
    ) {
        val slotWidth = maxWidth / items.size
        val slotWidthPx = slotWidth.value * 4f // only used for layout-relative lens travel
        val active = lens.value.coerceIn(0f, items.lastIndex.toFloat())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .dropShadow(
                    shape = capsule,
                    shadow = Shadow(radius = 10.dp, color = Color.Black, alpha = if (isDark) 0.20f else 0.10f),
                )
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { capsule },
                    effects = {
                        padding = maxOf(padding, 32.dp.toPx())
                        colorControls(brightness = 0.004f, contrast = 1.045f, saturation = 1.35f)
                        blur(3.dp.toPx(), 3.dp.toPx())
                    },
                    onDrawSurface = {
                        drawRect(if (isDark) Color.White.copy(alpha = 0.045f) else Color.White.copy(alpha = 0.20f))
                    },
                    onDrawFront = { drawEdgeStroke(capsule, rim, 0.80f + pressProgress * 0.12f) },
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
                val interaction = remember(index) { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                LaunchedEffect(pressed) {
                    if (pressed) pressedIndex = index else if (pressedIndex == index) pressedIndex = -1
                }
                val tint by animateColorAsState(
                    targetValue = if (index == selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 680f),
                    label = "login-glass-tab-tint",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                        ) { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(item.icon, contentDescription = item.title, tint = tint, modifier = Modifier.height(20.dp).width(20.dp))
                    Text(item.title, fontSize = 11.sp, color = tint, maxLines = 1)
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 4.dp)
                .graphicsLayer {
                    translationX = with(this) { maxWidth.toPx() / items.size * active }
                }
                .width(slotWidth - 8.dp)
                .height(54.dp)
                .drawBackdrop(
                    backdrop = activeBackdrop,
                    shape = { RoundedCornerShape(17.dp) },
                    effects = {
                        padding = maxOf(padding, 26.dp.toPx())
                        colorControls(brightness = 0.01f, contrast = 1.06f, saturation = 1.4f)
                        blur(1.5.dp.toPx(), 1.5.dp.toPx())
                        liquidLens(
                            refractionHeight = 11.dp.toPx() + pressProgress * 2.dp.toPx(),
                            refractionAmount = 13.dp.toPx() + pressProgress * 2.dp.toPx(),
                            depthEffect = true,
                            chromaticAberration = 0.42f,
                            pressProgress = pressProgress,
                        )
                    },
                    onDrawSurface = {
                        drawRect(if (isDark) Color.White.copy(alpha = 0.035f) else Color.White.copy(alpha = 0.08f))
                    },
                    onDrawFront = {
                        drawEdgeStroke(RoundedCornerShape(17.dp), lensRim, 0.82f + pressProgress * 0.14f)
                        val alpha = 0.10f + 0.07f * pressProgress
                        drawLine(
                            brush = Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = alpha * 0.35f), Color.White.copy(alpha = alpha), Color.Transparent),
                            ),
                            start = Offset(size.width * 0.20f, 2.dp.toPx()),
                            end = Offset(size.width * 0.80f, 2.dp.toPx()),
                            strokeWidth = 0.9.dp.toPx(),
                        )
                    },
                    layerBlock = {
                        scaleX = 1f + 0.012f * pressProgress
                        scaleY = 1f - 0.025f * pressProgress
                    },
                ),
        )
    }
}
