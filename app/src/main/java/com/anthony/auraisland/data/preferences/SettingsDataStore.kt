package com.anthony.auraisland.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.anthony.auraisland.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_island_settings"
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val OFFSET_X = floatPreferencesKey("island_offset_x_dp")
        val OFFSET_Y = floatPreferencesKey("island_offset_y_dp")
        val COLLAPSED_W = floatPreferencesKey("island_collapsed_w_dp")
        val COLLAPSED_H = floatPreferencesKey("island_collapsed_h_dp")
        val EXPANDED_W = floatPreferencesKey("island_expanded_w_dp")
        val EXPANDED_H = floatPreferencesKey("island_expanded_h_dp")
        val CAMERA_GAP = floatPreferencesKey("island_camera_gap_dp")
        val KEYLINE_TINT = booleanPreferencesKey("island_show_keyline_tint")
        val ISLAND_ENABLED = booleanPreferencesKey("island_service_enabled")
        val AUTO_COLLAPSE_SEC = intPreferencesKey("island_auto_collapse_sec")
        val THEME_MODE = stringPreferencesKey("app_theme_mode")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val UPDATE_MANIFEST_URL = stringPreferencesKey("update_manifest_url")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("loreto_wake_word_enabled")
        val WAKE_WORD = stringPreferencesKey("loreto_wake_word")
    }

    val settingsFlow: Flow<IslandSettings> = context.settingsDataStore.data.map { prefs ->
        val defaults = IslandSettings.XIAOMI_DEFAULT
        IslandSettings(
            offsetXDp = prefs[Keys.OFFSET_X] ?: defaults.offsetXDp,
            offsetYDp = prefs[Keys.OFFSET_Y] ?: defaults.offsetYDp,
            collapsedWidthDp = prefs[Keys.COLLAPSED_W] ?: defaults.collapsedWidthDp,
            collapsedHeightDp = prefs[Keys.COLLAPSED_H] ?: defaults.collapsedHeightDp,
            expandedWidthDp = prefs[Keys.EXPANDED_W] ?: defaults.expandedWidthDp,
            expandedHeightDp = prefs[Keys.EXPANDED_H] ?: defaults.expandedHeightDp,
            cameraGapDp = prefs[Keys.CAMERA_GAP] ?: defaults.cameraGapDp,
            showKeylineTint = prefs[Keys.KEYLINE_TINT] ?: defaults.showKeylineTint,
            isIslandEnabled = prefs[Keys.ISLAND_ENABLED] ?: false,
            autoCollapseSeconds = prefs[Keys.AUTO_COLLAPSE_SEC] ?: 6,
            themeMode = AppThemeMode.fromName(prefs[Keys.THEME_MODE]),
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: IslandSettings.DEFAULT_GEMINI_MODEL,
            updateManifestUrl = prefs[Keys.UPDATE_MANIFEST_URL]?.takeIf { it.isNotBlank() }
                ?: BuildConfig.UPDATE_MANIFEST_URL,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            wakeWord = prefs[Keys.WAKE_WORD]?.takeIf { it.isNotBlank() } ?: IslandSettings.DEFAULT_WAKE_WORD
        )
    }

    suspend fun updateCalibration(
        offsetXDp: Float? = null,
        offsetYDp: Float? = null,
        collapsedWidthDp: Float? = null,
        collapsedHeightDp: Float? = null,
        expandedWidthDp: Float? = null,
        expandedHeightDp: Float? = null,
        cameraGapDp: Float? = null
    ) {
        context.settingsDataStore.edit { prefs ->
            offsetXDp?.let { prefs[Keys.OFFSET_X] = it.coerceIn(-120f, 120f) }
            offsetYDp?.let { prefs[Keys.OFFSET_Y] = it.coerceIn(-24f, 96f) }
            collapsedWidthDp?.let { prefs[Keys.COLLAPSED_W] = it.coerceIn(76f, 240f) }
            collapsedHeightDp?.let { prefs[Keys.COLLAPSED_H] = it.coerceIn(24f, 60f) }
            expandedWidthDp?.let { prefs[Keys.EXPANDED_W] = it.coerceIn(260f, 396f) }
            expandedHeightDp?.let { prefs[Keys.EXPANDED_H] = it.coerceIn(104f, 240f) }
            cameraGapDp?.let { prefs[Keys.CAMERA_GAP] = it.coerceIn(24f, 76f) }
        }
    }

    suspend fun setShowKeylineTint(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.KEYLINE_TINT] = enabled }
    }

    suspend fun resetCalibration() {
        val d = IslandSettings.XIAOMI_DEFAULT
        updateCalibration(
            offsetXDp = d.offsetXDp,
            offsetYDp = d.offsetYDp,
            collapsedWidthDp = d.collapsedWidthDp,
            collapsedHeightDp = d.collapsedHeightDp,
            expandedWidthDp = d.expandedWidthDp,
            expandedHeightDp = d.expandedHeightDp,
            cameraGapDp = d.cameraGapDp
        )
        setShowKeylineTint(d.showKeylineTint)
    }

    suspend fun setIslandEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ISLAND_ENABLED] = enabled }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setGeminiModel(model: String) {
        context.settingsDataStore.edit { it[Keys.GEMINI_MODEL] = model }
    }

    suspend fun setAutoCollapseSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.AUTO_COLLAPSE_SEC] = seconds.coerceIn(3, 20) }
    }

    suspend fun setUpdateManifestUrl(url: String) {
        context.settingsDataStore.edit { it[Keys.UPDATE_MANIFEST_URL] = url.trim() }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setWakeWord(word: String) {
        val cleaned = word.trim().take(24).ifBlank { IslandSettings.DEFAULT_WAKE_WORD }
        context.settingsDataStore.edit { it[Keys.WAKE_WORD] = cleaned }
    }
}
