package dev.sukihoshino.piliplus.miuix.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

@Composable
fun PiliPlusTheme(
    uiMode: AppUiMode,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()
    val materialColors = if (darkTheme) {
        dynamicDarkColorScheme(context)
    } else {
        dynamicLightColorScheme(context)
    }

    // Material components are also used for dialogs and native preference controls
    // inside the Miuix page, so keep a Material color provider around both shells.
    MaterialTheme(colorScheme = materialColors) {
        when (uiMode) {
            AppUiMode.Miuix -> {
                val controller = remember { ThemeController(ColorSchemeMode.MonetSystem) }
                MiuixTheme(controller = controller, content = content)
            }
            AppUiMode.Material -> content()
        }
    }
}
