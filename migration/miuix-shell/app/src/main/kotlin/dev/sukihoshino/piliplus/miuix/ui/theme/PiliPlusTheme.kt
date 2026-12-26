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
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()
    val systemMaterialColors = if (darkTheme) {
        dynamicDarkColorScheme(context)
    } else {
        dynamicLightColorScheme(context)
    }

    when (uiMode) {
        AppUiMode.Miuix -> {
            val controller = remember { ThemeController(ColorSchemeMode.MonetSystem) }
            MiuixTheme(controller = controller) {
                // Miuix owns the palette in this mode. Native preference rows,
                // dialogs and buttons still use Material3 components, so map
                // their color roles to Miuix to keep dark-mode text readable.
                val miuix = MiuixTheme.colorScheme
                val alignedMaterialColors = systemMaterialColors.copy(
                    primary = miuix.primary,
                    onPrimary = miuix.onPrimaryContainer,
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
                    // Material3 Text defaults to black when no Surface provides a
                    // content color. The Miuix glass pages are backdrop-based, so
                    // explicitly provide the active Miuix foreground color.
                    CompositionLocalProvider(
                        LocalContentColor provides miuix.onSurface,
                        content = content,
                    )
                }
            }
        }
        AppUiMode.Material -> {
            MaterialTheme(
                colorScheme = systemMaterialColors,
                shapes = Android17ExpressiveShapes,
                content = content,
            )
        }
    }
}
