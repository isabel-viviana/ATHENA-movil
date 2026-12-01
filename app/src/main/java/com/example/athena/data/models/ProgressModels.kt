package com.example.athena.data.models

/**
 * Payload real de GET /api/v1/student/progress (StudentQuestionController@progress).
 */
data class StudentProgressDataDto(
    val student_id: String? = null,
    val period: String? = null,
    val summary: ProgressSummaryDto? = null,
    val by_subject: List<SubjectProgressDto> = emptyList(),
    val by_topic: List<TopicProgressDto> = emptyList(),
    val weak_topics: List<TopicProgressDto> = emptyList(),
    val strong_topics: List<TopicProgressDto> = emptyList(),
    val daily_activity: List<DailyActivityDto> = emptyList(),
    val academic_analysis: AcademicAnalysisDto? = null,
    val recent_exams: List<ExamHistoryItemDto> = emptyList(),
    val recent_activity: List<RecentActivityItemDto> = emptyList(),
    val resumen_general: GeneralStatsDto? = null,
    val ultimos_simulacros: List<ExamHistoryItemDto>? = emptyList()
)

data class ProgressSummaryDto(
    val total_answered: Int = 0,
    val correct_count: Int = 0,
    val incorrect_count: Int = 0,
    val omitted_count: Int = 0,
    val accuracy: Double = 0.0,
    val best_accuracy: Double = 0.0,
    val best_exam_score: Int = 0,
    val completed_exams_count: Int = 0,
    val practice_questions_answered: Int = 0,
    val practice_sessions_count: Int = 0,
    val total_time_seconds: Int = 0,
    val streak_days: Int = 0
)

data class SubjectProgressDto(
    val subject_id: Int,
    val subject_name: String,
    val subject_code: String? = null,
    val published_in_bank: Int = 0,
    val status: String? = null,
    val total_answered: Int = 0,
    val correct_count: Int = 0,
    val incorrect_count: Int = 0,
    val accuracy: Double = 0.0,
    val error_rate: Double = 0.0,
    val avg_time_seconds: Double = 0.0
)

data class TopicProgressDto(
    val topic_id: Int? = null,
    val topic_name: String? = null,
    val name: String? = null,
    val subject_id: Int? = null,
    val subject_name: String? = null,
    val total_answered: Int = 0,
    val correct_count: Int = 0,
    val incorrect_count: Int = 0,
    val accuracy: Double = 0.0,
    val error_rate: Double = 0.0,
    val avg_time_seconds: Double = 0.0
) {
    fun resolveName(): String = topic_name ?: name ?: "Tema evaluado"
}

data class DailyActivityDto(
    val date: String,
    val total: Int = 0,
    val correct: Int = 0,
    val incorrect: Int = 0,
    val accuracy: Double = 0.0,
    val avg_time_seconds: Double = 0.0
)

data class AcademicAnalysisDto(
    val has_sufficient_data: Boolean = false,
    val minimum_questions_required: Int = 3,
    val questions_remaining_for_diagnosis: Int = 0,
    val strongest_area: AreaSummaryInsightDto? = null,
    val needs_practice_area: AreaSummaryInsightDto? = null,
    val study_recommendations: List<StudyRecommendationDto> = emptyList(),
    val pedagogical_advice: String? = null
)

data class AreaSummaryInsightDto(
    val subject_id: Int,
    val name: String,
    val accuracy: Double = 0.0,
    val error_rate: Double = 0.0,
    val answered: Int = 0,
    val correct_count: Int = 0,
    val incorrect_count: Int = 0
)

data class StudyRecommendationDto(
    val type: String? = null,
    val priority: String? = null,
    val title: String? = null,
    val description: String? = null,
    val subject_id: Int? = null,
    val subject_name: String? = null,
    val topic_id: Int? = null,
    val topic_name: String? = null,
    val accuracy: Double = 0.0,
    val error_rate: Double = 0.0,
    val action_label: String? = null
)

data class RecentActivityItemDto(
    val answer_id: String? = null,
    val question_id: String? = null,
    val statement: String? = null,
    val subject_id: Int? = null,
    val subject_name: String? = null,
    val selected_option_letter: String? = null,
    val is_correct: Boolean = false,
    val practice_mode: String? = null,
    val time_spent_seconds: Int = 0,
    val answered_at: String? = null
)

data class GeneralStatsDto(
    val porcentaje_global_aciertos: Double = 0.0,
    val mejor_resultado: Double = 0.0,
    val mejor_puntaje_simulacro: Int = 0,
    val total_simulacros_completados: Int = 0,
    val total_practicas_realizadas: Int = 0,
    val total_preguntas_practica: Int = 0,
    val total_preguntas_respondidas: Int = 0,
    val total_correctas: Int = 0,
    val total_incorrectas: Int = 0,
    val total_omitidas: Int = 0,
    val racha_dias: Int = 0
)

/**
 * Elemento del historial de simulacros en GET /api/v1/student/exams/history
 * y en recent_exams de GET /api/v1/student/progress.
 */
data class ExamHistoryItemDto(
    val id: String,
    val title: String? = null,
    val subject_id: Int? = null,
    val subject_name: String? = null,
    val mode: String? = null,
    val exam_type: String? = null,
    val questions_count: Int = 0,
    val score: Int = 0,
    val correct_answers: Int = 0,
    val incorrect_answers: Int = 0,
    val omitted_answers: Int = 0,
    val accuracy: Double = 0.0,
    val porcentaje: Double? = null,
    val total_time_seconds: Int = 0,
    val started_at: String? = null,
    val finished_at: String? = null
) {
    fun resolveAccuracy(): Double = porcentaje ?: accuracy
}
