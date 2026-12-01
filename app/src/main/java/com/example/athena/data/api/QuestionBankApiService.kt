package com.example.athena.data.api

import com.example.athena.data.models.*
import retrofit2.Response
import retrofit2.http.*

/**
 * Interfaz Retrofit dedicada a Question Bank (http://10.0.2.2:8001/api/v1/).
 * Todas las rutas, verbos HTTP y parámetros verificados directamente contra
 * athena-question-bank/routes/api.php y Student*Controller.php.
 */
interface QuestionBankApiService {

    // 1. Catálogo Oficial ICFES (1=LC, 2=MAT, 3=CN, 4=SC, 5=ING)
    @GET("student/subjects")
    suspend fun getSubjects(): Response<QbResponse<List<SubjectDto>>>

    // 2. Banco de Preguntas y Prácticas (StudentQuestionController.php)
    @GET("student/questions")
    suspend fun getQuestions(
        @Query("subject_id") subjectId: Int? = null,
        @Query("search") search: String? = null,
        @Query("per_page") perPage: Int = 100,
        @Query("page") page: Int = 1
    ): Response<QbResponse<List<QuestionDto>>>

    @GET("student/questions/{id}")
    suspend fun getQuestionById(
        @Path("id") questionId: String
    ): Response<QbResponse<QuestionDto>>

    @POST("student/questions/{id}/answer")
    suspend fun submitPracticeAnswer(
        @Path("id") questionId: String,
        @Body request: PracticeAnswerRequest
    ): Response<QbResponse<PracticeAnswerResultDto>>

    // 3. Progreso Académico, Estadísticas y Racha
    @GET("student/progress")
    suspend fun getProgress(
        @Query("period") period: String = "all"
    ): Response<QbResponse<StudentProgressDataDto>>

    // 4. Simulacros Estructurados ICFES (StudentExamController.php)
    @GET("student/exams/config-options")
    suspend fun getExamConfigOptions(): Response<QbResponse<ExamConfigOptionsDto>>

    @GET("student/exams/active")
    suspend fun getActiveExam(): Response<QbResponse<ExamSessionDataDto?>>

    @POST("student/exams/start")
    suspend fun startExam(
        @Body request: StartExamRequest
    ): Response<QbResponse<ExamSessionDataDto>>

    @GET("student/exams/history")
    suspend fun getExamHistory(): Response<QbResponse<List<ExamHistoryItemDto>>>

    @GET("student/exams/{id}")
    suspend fun getExamAttempt(
        @Path("id") attemptId: String
    ): Response<QbResponse<ExamSessionDataDto>>

    @POST("student/exams/{id}/answers")
    suspend fun saveExamAnswer(
        @Path("id") attemptId: String,
        @Body request: SaveExamAnswerRequest
    ): Response<QbResponse<ExamAnswerSavedDto>>

    @POST("student/exams/{id}/finish")
    suspend fun finishExam(
        @Path("id") attemptId: String
    ): Response<QbResponse<ExamResultsData>>

    @GET("student/exams/{id}/results")
    suspend fun getExamResults(
        @Path("id") attemptId: String
    ): Response<QbResponse<ExamResultsData>>

    // 5. Perfil del Estudiante y Cambio de Contraseña (StudentProfileController.php)
    @GET("student/profile")
    suspend fun getProfile(): Response<QbResponse<StudentProfileDto>>

    @PUT("student/profile")
    suspend fun updateProfile(
        @Body request: UpdateProfileRequest
    ): Response<QbResponse<StudentProfileDto>>

    @POST("student/profile/password")
    suspend fun changePassword(
        @Body request: QbChangePasswordRequest
    ): Response<QbResponse<Any>>

    // 6. Logros Académicos Reales (StudentAchievementController.php)
    @GET("student/achievements")
    suspend fun getAchievements(): Response<QbResponse<AchievementsDataDto>>

    // 7. Ranking Institucional (StudentRankingController.php)
    @GET("student/ranking")
    suspend fun getRanking(): Response<QbResponse<RankingDataDto>>

    @GET("student/ranking/me")
    suspend fun getMyRanking(): Response<QbResponse<RankingItemDto?>>

    // 8. Notificaciones (StudentNotificationController.php)
    @GET("student/notifications")
    suspend fun getNotifications(
        @Query("filter") filter: String = "all"
    ): Response<QbResponse<List<NotificationDto>>>

    @GET("student/notifications/unread-count")
    suspend fun getUnreadNotificationsCount(): Response<QbResponse<Any>>

    @PATCH("student/notifications/read-all")
    suspend fun markAllNotificationsAsRead(): Response<QbResponse<Any>>

    @PATCH("student/notifications/{id}/read")
    suspend fun markNotificationAsRead(
        @Path("id") notificationId: Int
    ): Response<QbResponse<Any>>

    @DELETE("student/notifications/{id}")
    suspend fun deleteNotification(
        @Path("id") notificationId: Int
    ): Response<QbResponse<Any>>
}
