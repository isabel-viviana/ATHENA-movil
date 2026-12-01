package com.example.athena.data.models

/**
 * Solicitud para POST /api/ai/message en Laravel Core (AIController@sendMessage).
 * Parámetros reales: message (obligatorio) y conversation_id (opcional).
 */
data class AiMessageRequest(
    val message: String,
    val conversation_id: String? = null
)

/**
 * Respuesta de POST /api/ai/message (AIController.php líneas 59-65):
 * {
 *   "success": true,
 *   "message": "Respuesta de ATHENA generada correctamente.",
 *   "conversation_id": "...",
 *   "ai_response": "...",
 *   "data": { "conversation_id": "...", "title": "...", "message": "...", "ai_response": "..." }
 * }
 */
data class AiMessageResponse(
    val success: Boolean = false,
    val message: String? = null,
    val conversation_id: String? = null,
    val ai_response: String? = null,
    val data: AiMessageData? = null
) {
    fun resolveConversationId(): String? = data?.conversation_id ?: conversation_id
    fun resolveReplyText(): String? =
        (data?.ai_response ?: ai_response ?: data?.reply)?.takeIf { it.isNotBlank() }
}

data class AiMessageData(
    val conversation_id: String? = null,
    val title: String? = null,
    val message: String? = null,
    val ai_response: String? = null,
    val reply: String? = null
)

/**
 * Elemento del historial en GET /api/ai/conversations (AiService@getUserConversations líneas 296-303).
 */
data class AiConversationDto(
    val _id: String? = null,
    val id: String? = null,
    val title: String? = null,
    val total_messages: Int = 0,
    val last_message: String? = null,
    val updated_at: String? = null
) {
    fun resolveId(): String = (id ?: _id ?: "").trim()
}

/**
 * Detalle de una conversación en GET /api/ai/conversations/{id} (AiService@getConversation líneas 366-373).
 */
data class AiConversationDetailDto(
    val _id: String? = null,
    val id: String? = null,
    val title: String? = null,
    val messages: List<AiChatMessageDto> = emptyList(),
    val created_at: String? = null
) {
    fun resolveId(): String = (id ?: _id ?: "").trim()
}

data class AiChatMessageDto(
    val role: String? = null,
    val content: String? = null,
    val created_at: String? = null
)
