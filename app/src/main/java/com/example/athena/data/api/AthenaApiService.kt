package com.example.athena.data.api

import com.example.athena.data.models.*
import retrofit2.Response
import retrofit2.http.*

/**
 * Interfaz Retrofit para Laravel Core (http://10.0.2.2:8000/api/).
 * Contratos verificados contra Repository-ATHENA-Laravel/routes/{auth.php, ai.php, api.php}.
 */
interface AthenaApiService {

    // Autenticación Sanctum (AuthController.php)
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    @POST("auth/firebase-login")
    suspend fun firebaseLogin(@Body request: FirebaseLoginRequest): Response<AuthResponse>

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @GET("auth/me")
    suspend fun getMe(): Response<AuthResponse>

    @POST("auth/logout")
    suspend fun logout(): Response<GenericResponse>

    @POST("auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): Response<GenericResponse>

    @POST("auth/reset-password")
    suspend fun resetPassword(@Body request: ResetPasswordRequest): Response<GenericResponse>

    @POST("auth/change-password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): Response<GenericResponse>

    // Tutor IA con persistencia en MongoDB (AIController.php)
    @POST("ai/message")
    suspend fun sendAiMessage(@Body request: AiMessageRequest): Response<AiMessageResponse>

    @GET("ai/conversations")
    suspend fun getAiConversations(): Response<ApiResponse<List<AiConversationDto>>>

    @GET("ai/history")
    suspend fun getAiHistory(): Response<ApiResponse<List<AiConversationDto>>>

    @GET("ai/conversations/{id}")
    suspend fun getAiConversationDetail(
        @Path("id") conversationId: String
    ): Response<ApiResponse<AiConversationDetailDto>>
}
