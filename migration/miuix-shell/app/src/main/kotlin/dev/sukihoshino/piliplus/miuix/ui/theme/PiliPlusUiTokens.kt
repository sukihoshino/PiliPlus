package dev.sukihoshino.piliplus.miuix.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Shared layout rhythm for the Miuix UI.
 *
 * Keep page gutters and component spacing consistent as screens are migrated.
 */
object PiliPlusUiTokens {
    val PageHorizontalPadding = 12.dp
    val PageVerticalPadding = 12.dp
    val SectionSpacing = 12.dp
    val CardSpacing = 10.dp
    val CardCornerRadius = 16.dp
    val HeroCornerRadius = 20.dp
    val CardContentPadding = 16.dp
    val HeroContentPadding = 20.dp

    // The Miuix GlassNavigationBar adds its own floating bottom margin and system insets.
    val DockHorizontalPadding = 28.dp
}
