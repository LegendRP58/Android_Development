package com.example.lab_5

import android.content.Context

object ThemePreferences {
    private const val PREFS_NAME = "app_theme_prefs"
    private const val KEY_DARK_THEME = "is_dark_theme"

    fun saveTheme(context: Context, isDark: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_DARK_THEME, isDark).apply()
    }

    fun getTheme(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_DARK_THEME, false) // По умолчанию светлая
    }
}