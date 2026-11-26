package com.example.athena.data.models

data class StartExamRequest(
    val exam_type: String? = "quick",
    val difficulty: String? = "medium",
    val subject_ids: List<Int>? = null,
    val topic_id: Int? = null,
    val questions_count: Int? = null
)

data class StartExamResponse(
    val success: Boolean,
    val message: String? = null,
    val data: StartExamData? = null
)

data class StartExamData(
    val attempt: ExamAttemptDto? = null
)

data class ExamAttemptDto(
    val id: Int,
    val user_id: Int,
    val exam_config_id: Int? = null,
    val mode: String? = null,
    val status: String? = null
)

data class ExamQuestionsResponse(
    val success: Boolean,
    val message: String? = null,
    val data: ExamQuestionsData? = null
)

data class ExamQuestionsData(
    val attempt_id: Int,
    val status: String? = null,
    val total_questions: Int = 0,
    val questions: List<QuestionDto> = emptyList()
)

data class QuestionDto(
    val id: Int,
    val statement: String,
    val difficulty: String? = null,
    val subject: SubjectSimpleDto? = null,
    val topic: TopicSimpleDto? = null,
    val stimulus: StimulusDto? = null,
    val options: List<OptionDto> = emptyList()
)

data class SubjectSimpleDto(
    val id: Int,
    val name: String,
    val slug: String? = null
)

data class TopicSimpleDto(
    val id: Int,
    val name: String,
    val slug: String? = null
)

data class StimulusDto(
    val id: Int? = null,
    val title: String? = null,
    val instructions: String? = null,
    val content_text: String? = null,
    val media_type: String? = null,
    val media_url: String? = null,
    val media_caption: String? = null
)

data class OptionDto(
    val id: Int,
    val option_letter: String,
    val option_text: String
)

data class SubmitAnswerRequest(
    val question_id: Int,
    val selected_option_id: Int?,
    val time_spent_seconds: Int = 0
)

data class SubmitAnswerResponse(
    val success: Boolean,
    val message: String? = null,
    val data: Any? = null
)

data class FinishExamRequest(
    val duration_seconds: Int = 0
)

data class FinishExamResponse(
    val success: Boolean,
    val message: String? = null,
    val data: ExamResultsData? = null
)

data class ExamResultsResponse(
    val success: Boolean,
    val message: String? = null,
    val data: ExamResultsData? = null
)

data class ExamResultsData(
    val attempt_id: Int,
    val exam_type: String? = null,
    val status: String? = null,
    val score_percentage: Double? = 0.0,
    val total_questions: Int? = 0,
    val correct_answers: Int? = 0,
    val incorrect_answers: Int? = 0,
    val omitted_answers: Int? = 0,
    val duration_seconds: Int? = 0,
    val subject_performance: List<SubjectPerformanceDto>? = emptyList(),
    val topic_performance: List<TopicPerformanceDto>? = emptyList(),
    val questions_detail: List<QuestionDetailDto>? = emptyList()
)

data class SubjectPerformanceDto(
    val subject_id: Int? = null,
    val subject_name: String? = null,
    val total: Int? = 0,
    val correct: Int? = 0,
    val incorrect: Int? = 0,
    val omitted: Int? = 0,
    val score_percentage: Double? = 0.0
)

data class TopicPerformanceDto(
    val topic_id: Int? = null,
    val topic_name: String? = null,
    val subject_name: String? = null,
    val total: Int? = 0,
    val correct: Int? = 0,
    val incorrect: Int? = 0,
    val omitted: Int? = 0,
    val score_percentage: Double? = 0.0
)

data class QuestionDetailDto(
    val question_id: Int,
    val order_position: Int? = 1,
    val statement: String? = null,
    val explanation: String? = null,
    val difficulty: String? = null,
    val subject_name: String? = null,
    val topic_name: String? = null,
    val stimulus: StimulusDto? = null,
    val user_selected_option: OptionDto? = null,
    val correct_option: OptionDto? = null,
    val is_correct: Boolean? = false,
    val time_spent_seconds: Int? = 0
)
