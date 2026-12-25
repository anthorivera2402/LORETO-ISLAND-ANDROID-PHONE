package com.anthony.auraisland.data.model

enum class TaskPriority(val labelEs: String, val weight: Int) {
    LOW("Baja", 1),
    MEDIUM("Media", 2),
    HIGH("Alta", 3),
    URGENT("Urgente", 4);

    companion object {
        fun fromString(raw: String?): TaskPriority {
            return when (raw?.trim()?.uppercase()) {
                "LOW", "BAJA" -> LOW
                "MEDIUM", "MEDIA", "NORMAL" -> MEDIUM
                "HIGH", "ALTA" -> HIGH
                "URGENT", "URGENTE", "CRITICAL", "CRITICA" -> URGENT
                else -> MEDIUM
            }
        }
    }
}
