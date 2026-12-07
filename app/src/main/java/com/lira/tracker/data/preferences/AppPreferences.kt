package com.lira.tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("lira_preferences", Context.MODE_PRIVATE)

    var artistId: String
        get() = prefs.getString(KEY_ARTIST_ID, DEFAULT_ARTIST_ID) ?: DEFAULT_ARTIST_ID
        set(value) = prefs.edit().putString(KEY_ARTIST_ID, value).apply()

    var lastSyncTimestamp: Long
        get() = prefs.getLong(KEY_LAST_SYNC_TIMESTAMP, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SYNC_TIMESTAMP, value).apply()

    var lastSyncStatus: String
        get() = prefs.getString(KEY_LAST_SYNC_STATUS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_SYNC_STATUS, value).apply()

    // Настройка темы: true = темная, false = светлая
    var isDarkTheme: Boolean
        get() = prefs.getBoolean(KEY_IS_DARK_THEME, true)
        set(value) = prefs.edit().putBoolean(KEY_IS_DARK_THEME, value).apply()

    // Стиль оформления: "CORAL" (LIRA Coral) или "NEON_WAVE" (Неоновая волна)
    var appStyle: String
        get() = prefs.getString(KEY_APP_STYLE, STYLE_CORAL) ?: STYLE_CORAL
        set(value) = prefs.edit().putString(KEY_APP_STYLE, value).apply()

    // Опциональный OAuth-токен Яндекса
    var yandexToken: String
        get() = prefs.getString(KEY_YANDEX_TOKEN, "") ?: ""
        set(value) = prefs.edit().putString(KEY_YANDEX_TOKEN, value).apply()

    fun observeSettings(): Flow<SettingsData> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            trySend(
                SettingsData(
                    artistId = artistId,
                    isDarkTheme = isDarkTheme,
                    appStyle = appStyle
                )
            )
        }
        trySend(
            SettingsData(
                artistId = artistId,
                isDarkTheme = isDarkTheme,
                appStyle = appStyle
            )
        )
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    data class SettingsData(
        val artistId: String,
        val isDarkTheme: Boolean,
        val appStyle: String
    )

    companion object {
        private const val KEY_ARTIST_ID = "pref_artist_id"
        private const val KEY_LAST_SYNC_TIMESTAMP = "pref_last_sync_timestamp"
        private const val KEY_LAST_SYNC_STATUS = "pref_last_sync_status"
        private const val KEY_IS_DARK_THEME = "pref_is_dark_theme"
        private const val KEY_APP_STYLE = "pref_app_style"
        private const val KEY_YANDEX_TOKEN = "pref_yandex_token"

        const val DEFAULT_ARTIST_ID = "24578741"
        const val DEFAULT_ARTIST_NAME = "LIRA ULTRA"

        const val STYLE_CORAL = "CORAL"
        const val STYLE_NEON_WAVE = "NEON_WAVE"
    }
}
