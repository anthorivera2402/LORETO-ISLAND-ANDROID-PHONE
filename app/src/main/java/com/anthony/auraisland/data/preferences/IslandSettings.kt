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
    val collapsedWidthDp: Float = 96f,
    val collapsedHeightDp: Float = 30f,
    val expandedWidthDp: Float = 352f,
    val expandedHeightDp: Float = 156f,
    val cameraGapDp: Float = 42f,
    val showKeylineTint: Boolean = true,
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

        /** Valores compactos estilo iPhone 18 Pro Max calibrados para cámara frontal central (Xiaomi/POCO/Redmi) */
        val XIAOMI_DEFAULT = IslandSettings(
            offsetXDp = 0f,
            offsetYDp = 8f,
            collapsedWidthDp = 96f,
            collapsedHeightDp = 30f,
            expandedWidthDp = 352f,
            expandedHeightDp = 156f,
            cameraGapDp = 42f,
            showKeylineTint = true
        )
    }
}
