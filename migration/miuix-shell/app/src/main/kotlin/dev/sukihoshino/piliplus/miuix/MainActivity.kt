package dev.sukihoshino.piliplus.miuix

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.sukihoshino.piliplus.miuix.ui.PiliPlusApp
import dev.sukihoshino.piliplus.miuix.ui.theme.AppUiMode
import dev.sukihoshino.piliplus.miuix.ui.theme.AppUiModeStore
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            var uiMode by remember { mutableStateOf(AppUiModeStore.read(this@MainActivity)) }
            PiliPlusTheme(uiMode = uiMode) {
                PiliPlusApp(
                    uiMode = uiMode,
                    onUiModeChange = { newMode ->
                        AppUiModeStore.write(this@MainActivity, newMode)
                        uiMode = newMode
                    },
                )
            }
        }
    }
}
