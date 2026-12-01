package com.example.athena.data.models

import com.google.gson.annotations.SerializedName

// =============================================================================
// 1. CONFIGURACIÓN E INICIO DE SIMULACROS (StudentExamController.php)
// =============================================================================

data class ExamConfigOptionsDto(
    val notice: String? = null,
    val areas: List<ExamAreaConfigDto> = emptyList(),
    val question_counts: List<ExamQuestionCountOptionDto> = emptyList(),
    val modes: List<ExamModeOptionDto> = emptyList()
)

data class ExamAreaConfigDto(
    val id: Int,
    val name: String,
    val code: String? = null,
    val published_count: Int = 0,
    val available: Boolean = false,
    val status: String? = null
)

data class ExamQuestionCountOptionDto(
    val count: Int,
    val label: String,
    val recommended_minutes: Int = 20
)

data class ExamModeOptionDto(
    val id: String,
    val label: String,
    val description: String? = null
)

/**
 * Solicitud para POST /api/v1/student/exams/start (StudentExamController@start).
 * - Por área / sesión: subject_id, mode ("area" | "custom"), questions_count (5,10,20,25,49), duration_minutes.
 * - Rápido / multiárea: mode = "quick", subject_ids, difficulty, questions_count, duration_minutes.
 */
data class StartExamRequest(
    val subject_id: Int? = null,
    val subject_ids: List<Int>? = null,
    val mode: String? = "area",
    val exam_type: String? = null,
    val difficulty: String? = null,
    val questions_count: Int? = null,
    val duration_minutes: Int? = null
)

/**
 * Nodo "data" devuelto por:
 * - POST /api/v1/student/exams/start
 * - GET /api/v1/student/exams/active
 * - GET /api/v1/student/exams/{id}
 */
data class ExamSessionDataDto(
    val attempt: ExamAttemptDto? = null,
    val questions: List<QuestionDto> = emptyList(),
    val answers_map: Map<String, SavedExamAnswerEntryDto>? = null,
    val answers: Map<String, SavedExamAnswerEntryDto>? = null
) {
    fun resolveAnswersMap(): Map<String, SavedExamAnswerEntryDto> =
        answers_map ?: answers ?: emptyMap()
}

data class SavedExamAnswerEntryDto(
    val selected_option_id: String? = null,
    val selected_option_letter: String? = null,
    val flagged: Boolean = false,
    val time_spent_seconds: Int = 0
)

data class ExamAttemptDto(
    val id: String,
    val title: String? = null,
    val subject_id: Int? = null,
    val subject_name: String? = null,
    val mode: String? = null,
    val questions_count: Int = 0,
    val duration_minutes: Int = 45,
    val started_at: String? = null,
    val expires_at: String? = null,
    val finished_at: String? = null,
    val remaining_seconds: Int? = null,
    val status: String? = null,
    val flagged_question_ids: List<String>? = emptyList(),
    val score: Int = 0,
    val correct_answers: Int = 0,
    val incorrect_answers: Int = 0,
    val omitted_answers: Int = 0,
    val accuracy: Double = 0.0,
    val total_time_seconds: Int = 0,
    val subject_performance: List<SubjectPerformanceDto>? = emptyList()
) {
    /**
     * Resuelve de forma segura los segundos restantes del intento.
     * Protege contra el caso en que POST /student/exams/start devuelve remaining_seconds = 0
     * en Carbon 3 a pesar de que expires_at está en el futuro.
     */
    fun resolveRemainingSeconds(nowEpochMillis: Long = System.currentTimeMillis()): Int {
        if (remaining_seconds != null && remaining_seconds > 0) {
            return remaining_seconds
        }
        val isoPrefix = expires_at?.trim()?.take(19)
        if (!isoPrefix.isNullOrBlank() && isoPrefix.length == 19) {
            val parsedMillis = runCatching {
                val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
                sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                sdf.parse(isoPrefix)?.time
            }.getOrNull()
            if (parsedMillis != null) {
                val diffSec = ((parsedMillis - nowEpochMillis) / 1000L).toInt()
                if (diffSec > 0) return diffSec
                if (remaining_seconds != null && remaining_seconds <= 0) return 0
            }
        }
        return duration_minutes.coerceAtLeast(1) * 60
    }

    fun resolveRemainingMinutes(nowEpochMillis: Long = System.currentTimeMillis()): Int {
        return ((resolveRemainingSeconds(nowEpochMillis) + 59) / 60).coerceAtLeast(1)
    }
}

// =============================================================================
// 2. PREGUNTAS, OPCIONES, ESTÍMULOS, PROGRESO POR PREGUNTA Y MEDIOS
// =============================================================================

data class StudentQuestionProgressDto(
    val answered: Boolean = false,
    val selected_option_id: String? = null,
    val selected_option_letter: String? = null,
    val is_correct: Boolean? = null,
    val answered_at: String? = null
)

data class QuestionDto(
    val id: String,
    val order: Int? = null,
    val order_in_group: Int? = 1,
    val subject_id: Int? = null,
    val topic_id: Int? = null,
    val stimulus_id: String? = null,
    val source_document_id: String? = null,
    val source_page: Int? = null,
    val statement: String? = null,
    val difficulty: String? = null,
    val question_image_path: String? = null,
    val visual_transcription: String? = null,
    val visual_description: String? = null,
    val explanation: String? = null,
    val subject: SubjectSimpleDto? = null,
    val topic: TopicSimpleDto? = null,
    val stimulus: StimulusDto? = null,
    val confirmed_media_assets: List<MediaAssetDto>? = emptyList(),
    val options: List<OptionDto> = emptyList(),
    val student_progress: StudentQuestionProgressDto? = null
) {
    fun resolveImagePath(): String? {
        if (!question_image_path.isNullOrBlank()) return question_image_path
        return confirmed_media_assets?.firstOrNull()?.resolvePath()
    }

    fun resolveAllImagePaths(): List<String> {
        val paths = mutableListOf<String>()
        question_image_path?.takeIf { it.isNotBlank() }?.let { paths.add(it) }
        confirmed_media_assets?.forEach { asset ->
            asset.resolvePath()?.let { p ->
                if (!paths.contains(p)) paths.add(p)
            }
        }
        return paths
    }

    fun resolveStimulusGroupKey(): String? {
        return stimulus_id?.takeIf { it.isNotBlank() }
            ?: stimulus?.id?.takeIf { it.isNotBlank() }
    }
}

data class SubjectSimpleDto(
    val id: Int,
    val name: String,
    val code: String? = null
)

data class TopicSimpleDto(
    val id: Int,
    val name: String,
    val subject_id: Int? = null
)

data class StimulusDto(
    val id: String? = null,
    val title: String? = null,
    val instructions: String? = null,
    val content_text: String? = null,
    val content: String? = null,
    val source_page: Int? = null,
    val media_path: String? = null,
    val media_url: String? = null,
    val visual_transcription: String? = null,
    val confirmed_media_assets: List<MediaAssetDto>? = emptyList(),
    @SerializedName("confirmedMediaAssets")
    val confirmedMediaAssetsCamel: List<MediaAssetDto>? = null
) {
    fun resolveText(): String? {
        return content_text?.takeIf { it.isNotBlank() } ?: content?.takeIf { it.isNotBlank() }
    }

    fun resolveMediaAssets(): List<MediaAssetDto> {
        return when {
            !confirmed_media_assets.isNullOrEmpty() -> confirmed_media_assets
            !confirmedMediaAssetsCamel.isNullOrEmpty() -> confirmedMediaAssetsCamel
            else -> emptyList()
        }
    }

    fun resolveAllImagePaths(): List<String> {
        val paths = mutableListOf<String>()
        media_path?.takeIf { it.isNotBlank() }?.let { paths.add(it) }
        media_url?.takeIf { it.isNotBlank() }?.let { if (!paths.contains(it)) paths.add(it) }
        resolveMediaAssets().forEach { asset ->
            asset.resolvePath()?.let { p ->
                if (!paths.contains(p)) paths.add(p)
            }
        }
        return paths
    }
}

data class MediaAssetDto(
    val id: String? = null,
    @SerializedName("storage_path")
    val storage_path: String? = null,
    @SerializedName("file_path")
    val file_path: String? = null,
    val asset_type: String? = null,
    val mime_type: String? = null,
    val page_number: Int? = null
) {
    fun resolvePath(): String? {
        return storage_path?.takeIf { it.isNotBlank() } ?: file_path?.takeIf { it.isNotBlank() }
    }
}

data class OptionDto(
    val id: String,
    val question_id: String? = null,
    val option_letter: String,
    val option_text: String? = null,
    val option_image_path: String? = null,
    val is_correct: Boolean? = null
)

// =============================================================================
// 3. CALIFICACIÓN DE PRÁCTICAS Y GUARDADO DE RESPUESTAS DE SIMULACRO
// =============================================================================

data class PracticeAnswerRequest(
    val selected_option_id: String? = null,
    val selected_option_letter: String? = null,
    val practice_mode: String = "practice",
    val time_spent_seconds: Int = 0
)

data class PracticeAnswerResultDto(
    val answer_id: String? = null,
    val student_id: String? = null,
    val question_id: String,
    val is_correct: Boolean = false,
    val selected_option_id: String? = null,
    val selected_option_letter: String? = null,
    val correct_option_id: String? = null,
    val correct_option_letter: String? = null,
    val explanation: String? = null,
    val answered_at: String? = null
)

/**
 * Cuerpo para POST /api/v1/student/exams/{id}/answers (StudentExamController@saveAnswer).
 */
data class SaveExamAnswerRequest(
    val question_id: String,
    val selected_option_id: String? = null,
    val selected_option_letter: String? = null,
    val time_spent_seconds: Int = 0,
    val flagged: Boolean? = null
)

data class ExamAnswerSavedDto(
    val question_id: String,
    val selected_option_id: String? = null,
    val selected_option_letter: String? = null,
    val flagged: Boolean = false
)

// =============================================================================
// 4. RESULTADOS Y REVISIÓN DETALLADA (GET /api/v1/student/exams/{id}/results)
// =============================================================================

data class ExamResultsData(
    val attempt: ExamAttemptDto? = null,
    val questions_detail: List<QuestionDetailDto> = emptyList()
)

data class SubjectPerformanceDto(
    val subject_name: String? = null,
    val name: String? = null,
    val correct: Int = 0,
    val total: Int = 0,
    val percent: Int = 0
) {
    fun resolveAreaName(): String = subject_name ?: name ?: "Área ICFES"
}

data class QuestionDetailDto(
    val order: Int = 1,
    val question_id: String,
    val statement: String? = null,
    val subject_name: String? = null,
    val topic_name: String? = null,
    val stimulus: StimulusDto? = null,
    val confirmed_media_assets: List<MediaAssetDto>? = emptyList(),
    val options: List<OptionDto> = emptyList(),
    val user_selected_option: String? = null,
    val user_selected_id: String? = null,
    val correct_option_letter: String? = null,
    val correct_option_id: String? = null,
    val is_correct: Boolean = false,
    val is_omitted: Boolean = false,
    val flagged: Boolean = false,
    val time_spent_seconds: Int = 0,
    val explanation: String? = null
) {
    fun resolveAllImagePaths(): List<String> {
        val paths = mutableListOf<String>()
        confirmed_media_assets?.forEach { asset ->
            asset.resolvePath()?.let { p ->
                if (!paths.contains(p)) paths.add(p)
            }
        }
        return paths
    }
}
