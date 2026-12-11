package com.example.lab_5

import android.content.Context

object DbSettings {
    private const val PREFS_NAME = "db_settings_prefs"
    private const val KEY_DELAY_ENABLED = "db_delay_enabled"
    private const val KEY_DELAY_SECONDS = "db_delay_seconds"

    const val MIN_DELAY_SECONDS = 1
    const val MAX_DELAY_SECONDS = 10
    const val DEFAULT_DELAY_SECONDS = 3

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isDelayEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DELAY_ENABLED, false) // по умолчанию выключена

    fun setDelayEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DELAY_ENABLED, enabled).apply()
    }

    fun getDelaySeconds(context: Context): Int =
        prefs(context).getInt(KEY_DELAY_SECONDS, DEFAULT_DELAY_SECONDS)

    fun setDelaySeconds(context: Context, seconds: Int) {
        prefs(context).edit().putInt(KEY_DELAY_SECONDS, seconds).apply()
    }

    /** Итоговая задержка в миллисекундах: 0, если имитация выключена. */
    fun getDelayMs(context: Context): Long =
        if (isDelayEnabled(context)) getDelaySeconds(context) * 1000L else 0L
}
