package com.example.athena.data.models

data class DashboardResponse(
    val success: Boolean,
    val message: String? = null,
    val data: DashboardData? = null
)

data class DashboardData(
    val resumen_general: GeneralStatsDto? = null,
    val materias: List<SubjectStatsDto>? = emptyList(),
    val temas_fuertes: List<TopicMasteryDto>? = emptyList(),
    val temas_debiles: List<TopicMasteryDto>? = emptyList(),
    val ultimos_simulacros: List<ExamHistoryItemDto>? = emptyList()
)

data class GeneralStatsDto(
    val total_simulacros_completados: Int? = 0,
    val total_preguntas_respondidas: Int? = 0,
    val total_correctas: Int? = 0,
    val total_incorrectas: Int? = 0,
    val total_omitidas: Int? = 0,
    val porcentaje_global_aciertos: Double? = 0.0,
    val promedio_porcentaje_simulacro: Double? = 0.0,
    val mejor_resultado: Double? = 0.0,
    val peor_resultado: Double? = 0.0
)

data class SubjectStatsDto(
    val subject_id: Int,
    val subject_name: String,
    val subject_slug: String? = null,
    val total_preguntas: Int? = 0,
    val correctas: Int? = 0,
    val incorrectas: Int? = 0,
    val omitidas: Int? = 0,
    val porcentaje_aciertos: Double? = 0.0,
    val nivel_desempeno: String? = "Bajo"
)

data class TopicMasteryDto(
    val topic_id: Int,
    val topic_name: String,
    val subject_name: String? = null,
    val mastery_score: Double = 0.0
)

data class ExamHistoryItemDto(
    val id: Int,
    val fecha: String? = null,
    val tipo: String? = null,
    val cantidad_preguntas: Int? = 0,
    val correctas: Int? = 0,
    val incorrectas: Int? = 0,
    val omitidas: Int? = 0,
    val porcentaje: Double? = 0.0,
    val tiempo_empleado_segundos: Int? = 0,
    val estado: String? = null
)

data class HistoryResponse(
    val success: Boolean,
    val message: String? = null,
    val data: List<ExamHistoryItemDto>? = emptyList()
)
