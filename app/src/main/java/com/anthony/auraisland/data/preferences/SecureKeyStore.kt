package com.anthony.auraisland.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Almacenamiento estrictamente cifrado con Android Keystore (AES256-GCM / AES256-SIV).
 * Política fail-closed: jamás hace fallback a SharedPreferences en texto plano.
 */
class SecureKeyStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences? = createEncryptedPrefsOrNull(appContext)

    val isSecureStorageAvailable: Boolean
        get() = prefs != null

    private val _hasApiKey = MutableStateFlow(getGeminiApiKey().isNotBlank())
    val hasApiKey: StateFlow<Boolean> = _hasApiKey.asStateFlow()

    init {
        // Limpiar cualquier archivo heredado sin cifrar por seguridad
        appContext.deleteSharedPreferences(LEGACY_FALLBACK_PREFS_FILE)
    }

    fun getGeminiApiKey(): String {
        val securePrefs = prefs ?: return ""
        return securePrefs.getString(KEY_GEMINI_API, "")?.trim().orEmpty()
    }

    fun saveGeminiApiKey(apiKey: String): Boolean {
        val securePrefs = prefs ?: return false
        val cleaned = apiKey.trim()
        securePrefs.edit().putString(KEY_GEMINI_API, cleaned).apply()
        _hasApiKey.value = cleaned.isNotBlank()
        return true
    }

    fun clearGeminiApiKey() {
        prefs?.edit()?.remove(KEY_GEMINI_API)?.apply()
        _hasApiKey.value = false
    }

    fun getMaskedApiKey(): String {
        val key = getGeminiApiKey()
        if (key.length <= 8) return if (key.isBlank()) "" else "••••••••"
        return "${key.take(4)}••••••••${key.takeLast(4)}"
    }

    private fun createEncryptedPrefsOrNull(context: Context): SharedPreferences? {
        return try {
            buildEncryptedPrefs(context)
        } catch (_: Exception) {
            // Reintentar una vez tras limpiar un archivo corrupto del Keystore
            context.deleteSharedPreferences(PREFS_FILE)
            try {
                buildEncryptedPrefs(context)
            } catch (_: Exception) {
                // Fail-closed: nunca degradar a texto plano
                null
            }
        }
    }

    private fun buildEncryptedPrefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    companion object {
        private const val PREFS_FILE = "aura_island_secure_prefs"
        private const val LEGACY_FALLBACK_PREFS_FILE = "aura_island_secure_fallback"
        private const val KEY_GEMINI_API = "gemini_api_key"
    }
}
