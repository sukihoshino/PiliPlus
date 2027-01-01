package dev.sukihoshino.piliplus.miuix.ui.theme

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

enum class AppUiMode(val storageValue: String) {
    Miuix("miuix"),
    Material("material");

    companion object {
        fun fromStorage(value: String?): AppUiMode =
            if (value == Material.storageValue) Material else Miuix
    }
}

enum class AppThemeMode(val storageValue: String, val label: String) {
    System("system", "跟随系统"),
    Light("light", "浅色"),
    Dark("dark", "深色");

    companion object {
        fun fromStorage(value: String?): AppThemeMode = when (value?.lowercase()) {
            "light", "浅色" -> Light
            "dark", "深色" -> Dark
            else -> System
        }
    }
}

object AppUiModeStore {
    private const val PREFERENCES = "piliplus_native_settings"
    private const val KEY_UI_MODE = "app_ui_mode"

    fun read(context: Context): AppUiMode {
        val value = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getString(KEY_UI_MODE, AppUiMode.Miuix.storageValue)
        return AppUiMode.fromStorage(value)
    }

    fun write(context: Context, mode: AppUiMode) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_UI_MODE, mode.storageValue)
            .apply()
    }
}

object AppThemeModeStore {
    private const val PREFERENCES = "piliplus_native_settings"
    private const val KEY_THEME_MODE = "app_theme_mode"
    private const val LEGACY_THEME_MODE = "theme_mode"

    fun read(context: Context): AppThemeMode {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val stored = preferences.getString(KEY_THEME_MODE, null)
            ?: preferences.getString(LEGACY_THEME_MODE, null)
        return AppThemeMode.fromStorage(stored)
    }

    fun write(context: Context, mode: AppThemeMode) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, mode.storageValue)
            .putString(LEGACY_THEME_MODE, mode.label)
            .apply()
    }
}

val LocalAppThemeMode = staticCompositionLocalOf { AppThemeMode.System }
val LocalAppThemeModeChange = staticCompositionLocalOf<(AppThemeMode) -> Unit> { {} }
