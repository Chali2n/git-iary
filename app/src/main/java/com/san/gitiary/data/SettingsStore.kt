package com.san.gitiary.data

import android.content.Context

enum class AppTheme(val label: String) {
    SYSTEM("Follow system"),
    LIGHT("Light"),
    DARK("Dark")
}

object SettingsStore {
    private const val PREFS = "git_iary_prefs"
    private const val KEY_THEME = "theme"
    private const val KEY_LAST_CATEGORY = "last_category"

    fun getTheme(context: Context): AppTheme {
        val raw = prefs(context).getString(KEY_THEME, AppTheme.SYSTEM.name)
        return runCatching { AppTheme.valueOf(raw ?: AppTheme.SYSTEM.name) }
            .getOrDefault(AppTheme.SYSTEM)
    }

    fun setTheme(context: Context, theme: AppTheme) {
        prefs(context).edit().putString(KEY_THEME, theme.name).apply()
    }

    fun getLastCategory(context: Context): String? =
        prefs(context).getString(KEY_LAST_CATEGORY, null)?.takeIf { it.isNotBlank() }

    fun setLastCategory(context: Context, category: String) {
        prefs(context).edit().putString(KEY_LAST_CATEGORY, category).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
