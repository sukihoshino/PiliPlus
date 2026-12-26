package dev.sukihoshino.piliplus.miuix.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * A soft-light glass surface for the HyperOS 4-inspired Miuix mode.
 *
 * It uses adaptive theme tones and a translucent highlight rim instead of
 * a fixed brand color, keeping text readable in both light and dark themes.
 * The app bars and dock provide the actual backdrop blur layer.
 */
@Composable
fun HyperOsGlassCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 16.dp,
    cornerRadius: Dp = 26.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = MiuixTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(cornerRadius)
    val glassStops = if (dark) {
        listOf(
            palette.surfaceContainerHigh.copy(alpha = 0.88f),
            palette.surface.copy(alpha = 0.78f),
            palette.primaryContainer.copy(alpha = 0.16f),
            palette.surfaceContainer.copy(alpha = 0.84f),
        )
    } else {
        listOf(
            Color.White.copy(alpha = 0.76f),
            palette.surfaceContainerHigh.copy(alpha = 0.72f),
            palette.primaryContainer.copy(alpha = 0.22f),
            palette.surface.copy(alpha = 0.80f),
        )
    }
    val rim = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.22f else 0.82f),
            palette.outline.copy(alpha = if (dark) 0.26f else 0.14f),
            palette.primary.copy(alpha = if (dark) 0.24f else 0.18f),
        ),
    )

    Column(
        modifier = modifier
            .shadow(elevation = 14.dp, shape = shape, clip = false)
            .clip(shape)
            .background(Brush.linearGradient(glassStops))
            .border(width = 1.dp, brush = rim, shape = shape)
            .padding(contentPadding),
        content = content,
    )
}
