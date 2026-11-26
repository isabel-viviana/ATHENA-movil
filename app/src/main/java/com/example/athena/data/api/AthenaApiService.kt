package com.example.athena.data.api

import com.example.athena.data.models.*
import retrofit2.Response
import retrofit2.http.*

interface AthenaApiService {

    // Auth
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @GET("auth/me")
    suspend fun getMe(): Response<AuthResponse>

    @POST("auth/logout")
    suspend fun logout(): Response<GenericResponse>

    // Subjects & Topics
    @GET("subjects")
    suspend fun getSubjects(): Response<SubjectsResponse>

    // Exams & Practices
    @POST("exams/configure")
    suspend fun configureExam(@Body request: StartExamRequest): Response<StartExamResponse>

    @GET("exams/{id}/questions")
    suspend fun getExamQuestions(@Path("id") examId: Int): Response<ExamQuestionsResponse>

    @POST("exams/{id}/answer")
    suspend fun submitAnswer(
        @Path("id") examId: Int,
        @Body request: SubmitAnswerRequest
    ): Response<SubmitAnswerResponse>

    @POST("exams/{id}/finish")
    suspend fun finishExam(
        @Path("id") examId: Int,
        @Body request: FinishExamRequest
    ): Response<FinishExamResponse>

    @GET("exams/{id}/results")
    suspend fun getExamResults(@Path("id") examId: Int): Response<ExamResultsResponse>

    // Progress & History
    @GET("progress")
    suspend fun getDashboard(): Response<DashboardResponse>

    @GET("progress/history")
    suspend fun getHistory(): Response<HistoryResponse>

    // AI Tutor
    @POST("ai/message")
    suspend fun sendAiMessage(@Body request: AiMessageRequest): Response<AiMessageResponse>

    // Profile
    @GET("profile")
    suspend fun getProfile(): Response<ProfileResponse>

    @PUT("profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): Response<ProfileResponse>

    // Notifications
    @GET("notifications")
    suspend fun getNotifications(): Response<NotificationsResponse>

    @PATCH("notifications/{id}/read")
    suspend fun markNotificationAsRead(@Path("id") id: Int): Response<GenericResponse>

    // Ranking
    @GET("ranking")
    suspend fun getRanking(): Response<RankingResponse>
}
