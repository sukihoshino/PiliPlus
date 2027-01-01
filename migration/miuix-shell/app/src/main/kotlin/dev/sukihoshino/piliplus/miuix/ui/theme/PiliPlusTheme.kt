package dev.sukihoshino.piliplus.miuix.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

private val Android17ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun PiliPlusTheme(
    uiMode: AppUiMode,
    themeMode: AppThemeMode = AppThemeMode.System,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = when (themeMode) {
        AppThemeMode.System -> isSystemInDarkTheme()
        AppThemeMode.Light -> false
        AppThemeMode.Dark -> true
    }
    val colorSchemeMode = when (themeMode) {
        AppThemeMode.System -> ColorSchemeMode.System
        AppThemeMode.Light -> ColorSchemeMode.Light
        AppThemeMode.Dark -> ColorSchemeMode.Dark
    }
    val materialColors = if (darkTheme) {
        dynamicDarkColorScheme(context)
    } else {
        dynamicLightColorScheme(context)
    }
    val miuixController = remember(themeMode) { ThemeController(colorSchemeMode) }

    CompositionLocalProvider(
        LocalAppThemeMode provides themeMode,
        LocalAppThemeModeChange provides onThemeModeChange,
    ) {
        when (uiMode) {
            AppUiMode.Miuix -> {
                MiuixTheme(controller = miuixController) {
                    val miuix = MiuixTheme.colorScheme
                    val alignedMaterialColors = materialColors.copy(
                        primary = miuix.primary,
                        onPrimary = miuix.onPrimary,
                        primaryContainer = miuix.primaryContainer,
                        onPrimaryContainer = miuix.onPrimaryContainer,
                        secondaryContainer = miuix.secondaryContainerVariant,
                        onSecondaryContainer = miuix.onSecondaryContainer,
                        background = miuix.surface,
                        onBackground = miuix.onBackground,
                        surface = miuix.surface,
                        onSurface = miuix.onSurface,
                        surfaceVariant = miuix.surfaceContainerHigh,
                        onSurfaceVariant = miuix.onSurfaceVariantSummary,
                        surfaceContainer = miuix.surfaceContainer,
                        surfaceContainerHigh = miuix.surfaceContainerHigh,
                        outline = miuix.outline,
                    )
                    MaterialTheme(
                        colorScheme = alignedMaterialColors,
                        shapes = Android17ExpressiveShapes,
                    ) {
                        CompositionLocalProvider(
                            LocalContentColor provides miuix.onSurface,
                            content = content,
                        )
                    }
                }
            }
            AppUiMode.Material -> {
                MaterialTheme(
                    colorScheme = materialColors,
                    shapes = Android17ExpressiveShapes,
                    content = content,
                )
            }
        }
    }
}
