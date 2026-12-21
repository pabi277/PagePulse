package com.pabi277.pagepulse.data

import android.content.Context
import java.io.File

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val selectedWidths: Set<Int> = DEFAULT_WIDTHS,
    val loadTimeoutSeconds: Int = DEFAULT_TIMEOUT_SECONDS,
    val reauditHours: Long = DEFAULT_REAUDIT_HOURS,
    val desktopUserAgent: Boolean = true,
    val doubleBackToExit: Boolean = true,
    val inlineBase64Shots: Boolean = true,
) {
    companion object {
        val ALL_WIDTH_PRESETS: List<Int> = listOf(360, 390, 430, 480, 768, 1280, 1440, 1920)
        val DEFAULT_WIDTHS: Set<Int> = setOf(360, 390, 430, 480, 1280)
        val TIMEOUT_OPTIONS: List<Int> = listOf(15, 30, 60)
        val REAUDIT_OPTIONS_HOURS: List<Long> = listOf(12L, 24L, 168L)
        const val DEFAULT_TIMEOUT_SECONDS = 30
        const val DEFAULT_REAUDIT_HOURS = 24L
    }
}

/**
 * Local-only user preferences (SharedPreferences "settings"). Zero network,
 * zero analytics, excluded from cloud backup via allowBackup=false.
 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val themeName = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)
        val theme = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM
        val widthsRaw = prefs.getString(KEY_WIDTHS, null)
        val widths = widthsRaw
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.filter { it in MIN_CUSTOM_WIDTH..MAX_CUSTOM_WIDTH }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: AppSettings.DEFAULT_WIDTHS
        val timeout = prefs.getInt(KEY_TIMEOUT, AppSettings.DEFAULT_TIMEOUT_SECONDS)
            .coerceIn(MIN_TIMEOUT_S, MAX_TIMEOUT_S)
        val reaudit = prefs.getLong(KEY_REAUDIT_HOURS, AppSettings.DEFAULT_REAUDIT_HOURS)
            .coerceIn(MIN_REAUDIT_H, MAX_REAUDIT_H)
        return AppSettings(
            themeMode = theme,
            selectedWidths = widths,
            loadTimeoutSeconds = timeout,
            reauditHours = reaudit,
            desktopUserAgent = prefs.getBoolean(KEY_DESKTOP_UA, true),
            doubleBackToExit = prefs.getBoolean(KEY_DOUBLE_BACK, true),
            inlineBase64Shots = prefs.getBoolean(KEY_INLINE_SHOTS, true),
        )
    }

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_THEME, settings.themeMode.name)
            .putString(KEY_WIDTHS, settings.selectedWidths.sorted().joinToString(","))
            .putInt(KEY_TIMEOUT, settings.loadTimeoutSeconds)
            .putLong(KEY_REAUDIT_HOURS, settings.reauditHours)
            .putBoolean(KEY_DESKTOP_UA, settings.desktopUserAgent)
            .putBoolean(KEY_DOUBLE_BACK, settings.doubleBackToExit)
            .putBoolean(KEY_INLINE_SHOTS, settings.inlineBase64Shots)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "settings"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_WIDTHS = "selected_widths"
        private const val KEY_TIMEOUT = "load_timeout_s"
        private const val KEY_REAUDIT_HOURS = "reaudit_hours"
        private const val KEY_DESKTOP_UA = "desktop_ua"
        private const val KEY_DOUBLE_BACK = "double_back_exit"
        private const val KEY_INLINE_SHOTS = "inline_base64_shots"
        private const val MIN_CUSTOM_WIDTH = 280
        private const val MAX_CUSTOM_WIDTH = 2560
        private const val MIN_TIMEOUT_S = 10
        private const val MAX_TIMEOUT_S = 120
        private const val MIN_REAUDIT_H = 1L
        private const val MAX_REAUDIT_H = 720L

        /** Recursive byte size of the audits folder. */
        fun directoryBytes(dir: File): Long {
            if (!dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
    }
}
