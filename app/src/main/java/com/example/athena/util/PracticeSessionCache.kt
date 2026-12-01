package com.example.athena.util

import com.example.athena.data.models.QuestionDetailDto
import com.example.athena.data.models.SubjectPerformanceDto

/**
 * Almacén ligero en memoria para conservar el detalle real de las respuestas calificadas
 * por el servidor durante la sesión de Práctica recién concluida, permitiendo su revisión
 * pregunta por pregunta en ExamResultActivity y ExamReviewActivity.
 */
object PracticeSessionCache {

    data class PracticeSessionSummary(
        val title: String,
        val areaName: String,
        val isReviewMode: Boolean,
        val totalQuestions: Int,
        val answeredCount: Int,
        val correctCount: Int,
        val incorrectCount: Int,
        val omittedCount: Int,
        val totalTimeSeconds: Int,
        val subjectPerformance: List<SubjectPerformanceDto>,
        val questionsDetail: List<QuestionDetailDto>
    )

    @Volatile
    var lastSession: PracticeSessionSummary? = null
}
