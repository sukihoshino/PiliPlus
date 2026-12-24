package dev.sukihoshino.piliplus.miuix

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.sukihoshino.piliplus.miuix.ui.PiliPlusApp
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            PiliPlusTheme {
                PiliPlusApp()
            }
        }
    }
}
