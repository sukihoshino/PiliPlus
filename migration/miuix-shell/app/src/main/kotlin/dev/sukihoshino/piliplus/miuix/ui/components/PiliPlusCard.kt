package dev.sukihoshino.piliplus.miuix.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusUiTokens
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults

@Composable
fun PiliPlusCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = PiliPlusUiTokens.CardContentPadding,
    cornerRadius: Dp = PiliPlusUiTokens.CardCornerRadius,
    colors: CardColors = CardDefaults.defaultColors(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = PaddingValues(contentPadding),
        colors = colors,
        content = content,
    )
}
