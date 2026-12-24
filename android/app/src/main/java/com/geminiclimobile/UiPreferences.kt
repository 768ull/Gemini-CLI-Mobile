package com.geminiclimobile

import android.app.Activity
import android.content.Context
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowCompat

object UiPreferences {
    private const val PREFS = "gemini_ui_preferences"
    private const val KEY_IMMERSIVE = "immersive_fullscreen"
    private const val KEY_BUTTON_SCALE = "button_scale"
    private const val KEY_ACCENT_NAME = "accent_name"
    private const val KEY_THEME = "app_theme"

    fun isImmersiveEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_IMMERSIVE, true)
    }

    fun setImmersiveEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IMMERSIVE, enabled)
            .apply()
    }

    fun getButtonScale(context: Context): Float {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getFloat(KEY_BUTTON_SCALE, 1.0f)
            .coerceIn(0.8f, 1.3f)
    }

    fun setButtonScale(context: Context, scale: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_BUTTON_SCALE, scale.coerceIn(0.8f, 1.3f))
            .apply()
    }

    fun getTheme(context: Context): String {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_THEME, "dark") ?: "dark"
        return saved.takeIf { it in setOf("light", "dark", "oled") } ?: "dark"
    }

    fun setTheme(context: Context, theme: String) {
        val safeTheme = theme.takeIf { it in setOf("light", "dark", "oled") } ?: "dark"
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, safeTheme)
            .apply()
    }

    fun getAccentName(context: Context): String {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ACCENT_NAME, "purple") ?: "purple"
    }

    fun setAccentName(context: Context, name: String) {
        val allowed = setOf("purple", "blue", "green", "pink")
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCENT_NAME, name.takeIf { it in allowed } ?: "purple")
            .apply()
    }

    fun getAccentColor(context: Context): Int {
        return when (getAccentName(context)) {
            "purple" -> 0xFF8B5CF6.toInt()
            "green" -> 0xFF10B981.toInt()
            "pink" -> 0xFFEC4899.toInt()
            else -> 0xFF3B82F6.toInt()
        }
    }

    fun applyTo(activity: Activity) {
        val enabled = isImmersiveEnabled(activity)
        WindowCompat.setDecorFitsSystemWindows(activity.window, !enabled)
        val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (enabled) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
