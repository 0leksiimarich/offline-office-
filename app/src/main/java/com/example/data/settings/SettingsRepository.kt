package com.example.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.OfficeFont
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "offline_office_settings")

data class OfficeSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val autoSaveEnabled: Boolean = true,
    val autoSaveIntervalSec: Int = 3,
    val defaultFont: OfficeFont = OfficeFont.INTER,
    val showPageNumbersByDefault: Boolean = true
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUTO_SAVE_ENABLED = booleanPreferencesKey("auto_save_enabled")
        val AUTO_SAVE_INTERVAL_SEC = intPreferencesKey("auto_save_interval_sec")
        val DEFAULT_FONT = stringPreferencesKey("default_font")
        val SHOW_PAGE_NUMBERS = booleanPreferencesKey("show_page_numbers")
    }

    val settingsFlow: Flow<OfficeSettings> = context.dataStore.data.map { prefs ->
        OfficeSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE_ENABLED] ?: true,
            autoSaveIntervalSec = prefs[Keys.AUTO_SAVE_INTERVAL_SEC] ?: 3,
            defaultFont = prefs[Keys.DEFAULT_FONT]?.let {
                runCatching { OfficeFont.valueOf(it) }.getOrNull()
            } ?: OfficeFont.INTER,
            showPageNumbersByDefault = prefs[Keys.SHOW_PAGE_NUMBERS] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAutoSaveEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SAVE_ENABLED] = enabled }
    }

    suspend fun setAutoSaveIntervalSec(seconds: Int) {
        context.dataStore.edit { it[Keys.AUTO_SAVE_INTERVAL_SEC] = seconds.coerceIn(1, 30) }
    }

    suspend fun setDefaultFont(font: OfficeFont) {
        context.dataStore.edit { it[Keys.DEFAULT_FONT] = font.name }
    }

    suspend fun setShowPageNumbersByDefault(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_PAGE_NUMBERS] = show }
    }
}
