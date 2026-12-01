package com.example.athena.data.models

/**
 * Materia oficial ICFES devuelta por GET /api/v1/student/subjects (StudentQuestionController@subjects):
 * { "id": 1, "name": "Lectura Crítica", "code": "LC", "published_count": 49 }
 *
 * Taxonomía oficial verificada:
 * 1 = Lectura Crítica
 * 2 = Matemáticas
 * 3 = Ciencias Naturales
 * 4 = Sociales y Ciudadanas
 * 5 = Inglés
 */
data class SubjectDto(
    val id: Int,
    val name: String,
    val code: String? = null,
    val published_count: Int? = 0,
    val published_questions_count: Int? = null
) {
    fun resolvePublishedCount(): Int = published_count ?: published_questions_count ?: 0
}

data class TopicDto(
    val id: Int,
    val subject_id: Int? = null,
    val name: String
)
