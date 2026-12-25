package com.anthony.auraisland.data.remote

import com.anthony.auraisland.data.model.TaskPriority
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GeminiGenerateRequest(
    val systemInstruction: GeminiContent? = null,
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig
)

@Serializable
data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart>
)

@Serializable
data class GeminiPart(
    val text: String? = null,
    val inlineData: GeminiInlineData? = null
)

@Serializable
data class GeminiInlineData(
    val mimeType: String,
    val data: String
)

@Serializable
data class GeminiGenerationConfig(
    val temperature: Float = 0.1f,
    val maxOutputTokens: Int = 320,
    val responseMimeType: String = "application/json"
)

@Serializable
data class GeminiGenerateResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val error: GeminiApiErrorBody? = null
)

@Serializable
data class GeminiCandidate(
    val content: GeminiContent? = null
)

@Serializable
data class GeminiApiErrorBody(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null
)

@Serializable
data class ParsedTaskDto(
    val title: String,
    val description: String = "",
    val category: String = "General",
    val priority: String = "MEDIUM",
    @SerialName("dueDateTime_iso")
    val dueDateTimeIso: String? = null
)

@Serializable
data class LoretoResponseDto(
    val reply: String = "",
    val followUpQuestion: String = "",
    val proposedTasks: List<ParsedTaskDto> = emptyList()
)

data class ProposedTaskItem(
    val id: Long,
    val title: String,
    val description: String,
    val category: String,
    val priority: TaskPriority,
    val dueDateTime: Long?,
    val selected: Boolean = true,
    val saved: Boolean = false
)

data class LoretoChatMessage(
    val id: Long,
    val isFromUser: Boolean,
    val text: String,
    val attachmentName: String? = null,
    val followUpQuestion: String = "",
    val proposedTasks: List<ProposedTaskItem> = emptyList()
)

sealed interface GeminiResult<out T> {
    data class Success<T>(val data: T) : GeminiResult<T>
    data object MissingApiKey : GeminiResult<Nothing>
    data class Error(val message: String, val isAuthError: Boolean = false) : GeminiResult<Nothing>
}
