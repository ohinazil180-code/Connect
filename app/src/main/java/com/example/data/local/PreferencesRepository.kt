package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.FontSizePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "saffatchat_prefs")

enum class AppLanguage(val code: String) {
    ENGLISH("en"),
    BANGLA("bn");

    companion object {
        fun fromCode(code: String?): AppLanguage = entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class WallpaperMode(val key: String) {
    PATTERN("pattern"),
    SOLID_SAND("solid_sand"),
    SOLID_TEAL("solid_teal"),
    SOLID_SLATE("solid_slate"),
    CUSTOM_URI("custom");

    companion object {
        fun fromKey(key: String?): WallpaperMode = entries.firstOrNull { it.key == key } ?: PATTERN
    }
}

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accentPreset: AccentPreset = AccentPreset.TEAL,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val banglaDigits: Boolean = false,
    val fontSizePreset: FontSizePreset = FontSizePreset.MEDIUM,
    val wallpaperMode: WallpaperMode = WallpaperMode.PATTERN,
    val customWallpaperUri: String? = null,
    val reducedMotion: Boolean = false,
    val hapticFeedback: Boolean = true,
    val screenshotBlock: Boolean = false,
    val appLockEnabled: Boolean = false,
    val appLockPin: String = "",
    val appLockTimeoutMin: Int = 1,
    val notifMessages: Boolean = true,
    val notifGroups: Boolean = true,
    val notifCalls: Boolean = true,
    val notifLockPreview: Boolean = true,
    val notifSound: Boolean = true,
    val notifVibrate: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietStartMinutes: Int = 23 * 60,
    val quietEndMinutes: Int = 7 * 60,
    val dataSaver: Boolean = false,
    val autoDownloadWifiOnly: Boolean = true,
    val estimatedMonthlyCallBytes: Long = 0L,
    val estimatedMonthlyMediaBytes: Long = 0L
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val LANGUAGE = stringPreferencesKey("language")
        val BANGLA_DIGITS = booleanPreferencesKey("bangla_digits")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val WALLPAPER_MODE = stringPreferencesKey("wallpaper_mode")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val SCREENSHOT_BLOCK = booleanPreferencesKey("screenshot_block")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN = stringPreferencesKey("app_lock_pin")
        val APP_LOCK_TIMEOUT = intPreferencesKey("app_lock_timeout")
        val NOTIF_MESSAGES = booleanPreferencesKey("notif_messages")
        val NOTIF_GROUPS = booleanPreferencesKey("notif_groups")
        val NOTIF_CALLS = booleanPreferencesKey("notif_calls")
        val NOTIF_LOCK_PREVIEW = booleanPreferencesKey("notif_lock_preview")
        val NOTIF_SOUND = booleanPreferencesKey("notif_sound")
        val NOTIF_VIBRATE = booleanPreferencesKey("notif_vibrate")
        val QUIET_HOURS = booleanPreferencesKey("quiet_hours")
        val QUIET_START = intPreferencesKey("quiet_start")
        val QUIET_END = intPreferencesKey("quiet_end")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val AUTO_DOWNLOAD_WIFI = booleanPreferencesKey("auto_download_wifi")
        val CALL_BYTES = longPreferencesKey("call_bytes")
        val MEDIA_BYTES = longPreferencesKey("media_bytes")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = AppThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            accentPreset = AccentPreset.fromKey(prefs[Keys.ACCENT_PRESET]),
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            banglaDigits = prefs[Keys.BANGLA_DIGITS] ?: false,
            fontSizePreset = FontSizePreset.fromKey(prefs[Keys.FONT_SIZE]),
            wallpaperMode = WallpaperMode.fromKey(prefs[Keys.WALLPAPER_MODE]),
            customWallpaperUri = prefs[Keys.CUSTOM_WALLPAPER_URI],
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            screenshotBlock = prefs[Keys.SCREENSHOT_BLOCK] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            appLockPin = prefs[Keys.APP_LOCK_PIN] ?: "",
            appLockTimeoutMin = prefs[Keys.APP_LOCK_TIMEOUT] ?: 1,
            notifMessages = prefs[Keys.NOTIF_MESSAGES] ?: true,
            notifGroups = prefs[Keys.NOTIF_GROUPS] ?: true,
            notifCalls = prefs[Keys.NOTIF_CALLS] ?: true,
            notifLockPreview = prefs[Keys.NOTIF_LOCK_PREVIEW] ?: true,
            notifSound = prefs[Keys.NOTIF_SOUND] ?: true,
            notifVibrate = prefs[Keys.NOTIF_VIBRATE] ?: true,
            quietHoursEnabled = prefs[Keys.QUIET_HOURS] ?: false,
            quietStartMinutes = prefs[Keys.QUIET_START] ?: (23 * 60),
            quietEndMinutes = prefs[Keys.QUIET_END] ?: (7 * 60),
            dataSaver = prefs[Keys.DATA_SAVER] ?: false,
            autoDownloadWifiOnly = prefs[Keys.AUTO_DOWNLOAD_WIFI] ?: true,
            estimatedMonthlyCallBytes = prefs[Keys.CALL_BYTES] ?: 0L,
            estimatedMonthlyMediaBytes = prefs[Keys.MEDIA_BYTES] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.dataStore.edit { it[Keys.ACCENT_PRESET] = preset.key }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setBanglaDigits(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BANGLA_DIGITS] = enabled }
    }

    suspend fun setFontSizePreset(preset: FontSizePreset) {
        context.dataStore.edit { it[Keys.FONT_SIZE] = preset.key }
    }

    suspend fun setWallpaper(mode: WallpaperMode, customUri: String? = null) {
        context.dataStore.edit {
            it[Keys.WALLPAPER_MODE] = mode.key
            if (customUri != null) it[Keys.CUSTOM_WALLPAPER_URI] = customUri
            else if (mode != WallpaperMode.CUSTOM_URI) it.remove(Keys.CUSTOM_WALLPAPER_URI)
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setScreenshotBlock(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCREENSHOT_BLOCK] = enabled }
    }

    suspend fun setAppLock(enabled: Boolean, pin: String? = null, timeoutMin: Int? = null) {
        context.dataStore.edit {
            it[Keys.APP_LOCK_ENABLED] = enabled
            if (pin != null) it[Keys.APP_LOCK_PIN] = pin
            if (timeoutMin != null) it[Keys.APP_LOCK_TIMEOUT] = timeoutMin
        }
    }

    suspend fun updateNotifications(
        messages: Boolean? = null,
        groups: Boolean? = null,
        calls: Boolean? = null,
        lockPreview: Boolean? = null,
        sound: Boolean? = null,
        vibrate: Boolean? = null,
        quietHours: Boolean? = null,
        quietStart: Int? = null,
        quietEnd: Int? = null
    ) {
        context.dataStore.edit { prefs ->
            messages?.let { prefs[Keys.NOTIF_MESSAGES] = it }
            groups?.let { prefs[Keys.NOTIF_GROUPS] = it }
            calls?.let { prefs[Keys.NOTIF_CALLS] = it }
            lockPreview?.let { prefs[Keys.NOTIF_LOCK_PREVIEW] = it }
            sound?.let { prefs[Keys.NOTIF_SOUND] = it }
            vibrate?.let { prefs[Keys.NOTIF_VIBRATE] = it }
            quietHours?.let { prefs[Keys.QUIET_HOURS] = it }
            quietStart?.let { prefs[Keys.QUIET_START] = it }
            quietEnd?.let { prefs[Keys.QUIET_END] = it }
        }
    }

    suspend fun setDataSettings(dataSaver: Boolean, wifiOnly: Boolean) {
        context.dataStore.edit {
            it[Keys.DATA_SAVER] = dataSaver
            it[Keys.AUTO_DOWNLOAD_WIFI] = wifiOnly
        }
    }

    suspend fun addCallUsageBytes(bytes: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CALL_BYTES] = (prefs[Keys.CALL_BYTES] ?: 0L) + bytes
        }
    }

    suspend fun addMediaUsageBytes(bytes: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MEDIA_BYTES] = (prefs[Keys.MEDIA_BYTES] ?: 0L) + bytes
        }
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
