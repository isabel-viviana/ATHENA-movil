package com.example.athena.data.models

/**
 * Envoltorio estándar de respuesta para Laravel Core (http://10.0.2.2:8000/api/).
 */
data class ApiResponse<T>(
    val status: String? = null,
    val success: Boolean? = null,
    val code: String? = null,
    val message: String? = null,
    val data: T? = null,
    val errors: Map<String, List<String>>? = null
) {
    val isOk: Boolean
        get() = success == true || status.equals("success", ignoreCase = true)
}

/**
 * Envoltorio estándar de respuesta para Question Bank (http://10.0.2.2:8001/api/v1/).
 * Verificado en todos los controladores Student*Controller.php:
 * {
 *   "success": true | false,
 *   "message": "...",
 *   "data": ...,
 *   "meta": { "current_page": 1, "last_page": 1, "per_page": 10, "total": 49 },
 *   "unread_count": 2,
 *   "count": 2,
 *   "available_by_subject": { "1": 49 }
 * }
 */
data class QbResponse<T>(
    val success: Boolean = false,
    val ok: Boolean? = null,
    val message: String? = null,
    val data: T? = null,
    val meta: QbMetaDto? = null,
    val unread_count: Int? = null,
    val count: Int? = null,
    val available_by_subject: Map<String, Int>? = null,
    val errors: Map<String, List<String>>? = null
) {
    val isOk: Boolean
        get() = success || ok == true
}

data class QbMetaDto(
    val current_page: Int? = null,
    val last_page: Int? = null,
    val per_page: Int? = null,
    val total: Int? = null,
    val from: Int? = null,
    val to: Int? = null,
    val unread_count: Int? = null
)
