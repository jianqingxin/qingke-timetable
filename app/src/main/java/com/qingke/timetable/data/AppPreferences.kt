package com.qingke.timetable.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("纯净浅色"),
    DARK("深邃暗夜")
}

enum class BackdropStyle(val label: String) {
    AURORA_MORNING("晨曦极光"),
    AURORA_TWILIGHT("暮色流光"),
    AURORA_MINT("海盐薄荷"),
    PURE("极简纯色"),
    CUSTOM_PHOTO("自选壁纸")
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val backdropStyle: BackdropStyle = BackdropStyle.AURORA_MORNING,
    val customWallpaperPath: String = "",
    val wallpaperBlurDp: Float = 18f,
    val glassIntensity: Float = 0.78f,
    val gyroSpecularEnabled: Boolean = true,
    val showWeekends: Boolean = true,
    val showNonCurrentWeekCourses: Boolean = true,
    val reminderEnabled: Boolean = true,
    val reminderMinutesBefore: Int = 15,
    val eveningPreviewEnabled: Boolean = true,
    val eveningPreviewHour: Int = 22,
    val eveningPreviewMinute: Int = 30,
    val ongoingCapsuleEnabled: Boolean = false,
    val aiBaseUrl: String = "https://api.openai.com/v1/chat/completions",
    val aiApiKey: String = "",
    val aiModel: String = "gpt-4o-mini",
    val savedPortalUrl: String = "https://jwxt.example.edu.cn"
)

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("qingke_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private fun load(): UserSettings {
        val modeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val themeMode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.SYSTEM)
        val backdropName = prefs.getString(KEY_BACKDROP_STYLE, BackdropStyle.AURORA_MORNING.name)
            ?: BackdropStyle.AURORA_MORNING.name
        val backdropStyle = runCatching { BackdropStyle.valueOf(backdropName) }
            .getOrDefault(BackdropStyle.AURORA_MORNING)

        return UserSettings(
            themeMode = themeMode,
            backdropStyle = backdropStyle,
            customWallpaperPath = prefs.getString(KEY_WALLPAPER_PATH, "") ?: "",
            wallpaperBlurDp = prefs.getFloat(KEY_WALLPAPER_BLUR, 18f).coerceIn(0f, 32f),
            glassIntensity = prefs.getFloat(KEY_GLASS_INTENSITY, 0.78f).coerceIn(0.35f, 1.0f),
            gyroSpecularEnabled = prefs.getBoolean(KEY_GYRO_SPECULAR, true),
            showWeekends = prefs.getBoolean(KEY_SHOW_WEEKENDS, true),
            showNonCurrentWeekCourses = prefs.getBoolean(KEY_SHOW_NON_CURRENT, true),
            reminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, true),
            reminderMinutesBefore = prefs.getInt(KEY_REMINDER_MINUTES, 15),
            eveningPreviewEnabled = prefs.getBoolean(KEY_EVENING_PREVIEW_ENABLED, true),
            eveningPreviewHour = prefs.getInt(KEY_EVENING_PREVIEW_HOUR, 22).coerceIn(19, 23),
            eveningPreviewMinute = prefs.getInt(KEY_EVENING_PREVIEW_MINUTE, 30).coerceIn(0, 59),
            ongoingCapsuleEnabled = prefs.getBoolean(KEY_ONGOING_CAPSULE_ENABLED, false),
            aiBaseUrl = prefs.getString(KEY_AI_BASE_URL, "https://api.openai.com/v1/chat/completions")
                ?: "https://api.openai.com/v1/chat/completions",
            aiApiKey = prefs.getString(KEY_AI_API_KEY, "") ?: "",
            aiModel = prefs.getString(KEY_AI_MODEL, "gpt-4o-mini") ?: "gpt-4o-mini",
            savedPortalUrl = prefs.getString(KEY_PORTAL_URL, "https://jwxt.example.edu.cn")
                ?: "https://jwxt.example.edu.cn"
        )
    }

    fun update(transform: (UserSettings) -> UserSettings) {
        val updated = transform(_settings.value)
        prefs.edit()
            .putString(KEY_THEME_MODE, updated.themeMode.name)
            .putString(KEY_BACKDROP_STYLE, updated.backdropStyle.name)
            .putString(KEY_WALLPAPER_PATH, updated.customWallpaperPath)
            .putFloat(KEY_WALLPAPER_BLUR, updated.wallpaperBlurDp)
            .putFloat(KEY_GLASS_INTENSITY, updated.glassIntensity)
            .putBoolean(KEY_GYRO_SPECULAR, updated.gyroSpecularEnabled)
            .putBoolean(KEY_SHOW_WEEKENDS, updated.showWeekends)
            .putBoolean(KEY_SHOW_NON_CURRENT, updated.showNonCurrentWeekCourses)
            .putBoolean(KEY_REMINDER_ENABLED, updated.reminderEnabled)
            .putInt(KEY_REMINDER_MINUTES, updated.reminderMinutesBefore)
            .putBoolean(KEY_EVENING_PREVIEW_ENABLED, updated.eveningPreviewEnabled)
            .putInt(KEY_EVENING_PREVIEW_HOUR, updated.eveningPreviewHour)
            .putInt(KEY_EVENING_PREVIEW_MINUTE, updated.eveningPreviewMinute)
            .putBoolean(KEY_ONGOING_CAPSULE_ENABLED, updated.ongoingCapsuleEnabled)
            .putString(KEY_AI_BASE_URL, updated.aiBaseUrl)
            .putString(KEY_AI_API_KEY, updated.aiApiKey)
            .putString(KEY_AI_MODEL, updated.aiModel)
            .putString(KEY_PORTAL_URL, updated.savedPortalUrl)
            .apply()
        _settings.value = updated
    }

    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_BACKDROP_STYLE = "backdrop_style"
        private const val KEY_WALLPAPER_PATH = "wallpaper_path"
        private const val KEY_WALLPAPER_BLUR = "wallpaper_blur"
        private const val KEY_GLASS_INTENSITY = "glass_intensity"
        private const val KEY_GYRO_SPECULAR = "gyro_specular"
        private const val KEY_SHOW_WEEKENDS = "show_weekends"
        private const val KEY_SHOW_NON_CURRENT = "show_non_current"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_MINUTES = "reminder_minutes"
        private const val KEY_EVENING_PREVIEW_ENABLED = "evening_preview_enabled"
        private const val KEY_EVENING_PREVIEW_HOUR = "evening_preview_hour"
        private const val KEY_EVENING_PREVIEW_MINUTE = "evening_preview_minute"
        private const val KEY_ONGOING_CAPSULE_ENABLED = "ongoing_capsule_enabled"
        private const val KEY_AI_BASE_URL = "ai_base_url"
        private const val KEY_AI_API_KEY = "ai_api_key"
        private const val KEY_AI_MODEL = "ai_model"
        private const val KEY_PORTAL_URL = "portal_url"
    }
}
