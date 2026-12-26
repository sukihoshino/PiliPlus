package dev.sukihoshino.piliplus.miuix.ui.theme

import android.content.Context

enum class AppUiMode(val storageValue: String) {
    Miuix("miuix"),
    Material("material");

    companion object {
        fun fromStorage(value: String?): AppUiMode =
            if (value == Material.storageValue) Material else Miuix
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
