package com.example.athena.data.models

data class AiMessageRequest(
    val message: String,
    val conversation_id: String? = null
)

data class AiMessageResponse(
    val success: Boolean,
    val message: String? = null,
    val data: AiMessageData? = null
)

data class AiMessageData(
    val reply: String? = null,
    val ai_response: String? = null,
    val conversation_id: String? = null
) {
    fun getMessageText(): String {
        return ai_response ?: reply ?: "Respuesta procesada correctamente."
    }
}
