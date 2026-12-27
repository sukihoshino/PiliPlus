package dev.sukihoshino.piliplus.miuix.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * @deprecated Use [PiliPlusCard]. This alias now delegates to Miuix's native Card component.
 */
@Deprecated("Use PiliPlusCard for the native Miuix surface.")
@Composable
fun HyperOsGlassCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 16.dp,
    cornerRadius: Dp = 26.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    PiliPlusCard(
        modifier = modifier,
        contentPadding = contentPadding,
        cornerRadius = cornerRadius,
        content = content,
    )
}
