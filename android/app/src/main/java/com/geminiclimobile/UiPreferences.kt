package com.geminiclimobile

import android.app.Activity
import android.content.Context
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowCompat

object UiPreferences {
    private const val PREFS = "gemini_ui_preferences"
    private const val KEY_IMMERSIVE = "immersive_fullscreen"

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
