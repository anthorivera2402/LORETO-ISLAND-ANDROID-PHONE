package com.anthony.auraisland.data.preferences

enum class AppThemeMode(val labelEs: String) {
    SYSTEM("Sistema"),
    DARK("Oscuro"),
    LIGHT("Claro");

    companion object {
        fun fromName(name: String?): AppThemeMode {
            return entries.firstOrNull { it.name == name } ?: SYSTEM
        }
    }
}

data class IslandSettings(
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 8f,
    val collapsedWidthDp: Float = 128f,
    val collapsedHeightDp: Float = 34f,
    val expandedWidthDp: Float = 348f,
    val expandedHeightDp: Float = 152f,
    val isIslandEnabled: Boolean = false,
    val autoCollapseSeconds: Int = 6,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val updateManifestUrl: String = "",
    val wakeWordEnabled: Boolean = false,
    val wakeWord: String = DEFAULT_WAKE_WORD
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val DEFAULT_WAKE_WORD = "Loreto"

        val AVAILABLE_MODELS = listOf(
            "gemini-2.5-flash" to "Gemini 2.5 Flash (Recomendado)",
            "gemini-2.0-flash" to "Gemini 2.0 Flash (Rápido)",
            "gemini-2.5-flash-lite" to "Gemini 2.5 Flash-Lite (Ultra ligero)"
        )

        /** Valores iniciales calibrados para cámara frontal central (POCO F4 GT / Redmi / Xiaomi) */
        val XIAOMI_DEFAULT = IslandSettings(
            offsetXDp = 0f,
            offsetYDp = 8f,
            collapsedWidthDp = 128f,
            collapsedHeightDp = 34f,
            expandedWidthDp = 348f,
            expandedHeightDp = 152f
        )
    }
}
