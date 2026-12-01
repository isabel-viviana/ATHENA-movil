package com.example.athena.data.models

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    val email: String,
    val password: String
)

/**
 * Solicitud para POST /api/auth/firebase-login en Laravel Core (AuthController.php líneas 178-181):
 * Intercambia un Firebase ID Token del proyecto athena-595d2 por un token Sanctum sin duplicar usuarios.
 */
data class FirebaseLoginRequest(
    val firebase_token: String,
    val full_name: String? = null
)

/**
 * Solicitud para POST /api/auth/register en Laravel Core (AuthController.php líneas 127-131):
 * Requiere full_name, email, password (min 8) y password_confirmation.
 */
data class RegisterRequest(
    val full_name: String,
    val email: String,
    val password: String,
    val password_confirmation: String
)

/**
 * Solicitud para POST /api/auth/change-password en Laravel Core (AuthController.php líneas 410-414).
 */
data class ChangePasswordRequest(
    val current_password: String,
    val new_password: String,
    val new_password_confirmation: String
)

data class ForgotPasswordRequest(
    val email: String
)

/**
 * Solicitud para POST /api/auth/reset-password en Laravel Core (AuthController.php líneas 351-356).
 */
data class ResetPasswordRequest(
    val email: String,
    val token: String,
    val password: String,
    val password_confirmation: String
)

data class UserDto(
    val id: Int = 0,
    @SerializedName("full_name")
    private val _fullName: String? = null,
    val name: String? = null,
    val email: String = "",
    val role: String? = null,
    val status: String? = null,
    val phone: String? = null,
    val grade: String? = null,
    val target_icfes_score: Int? = null,
    val avatar_url: String? = null,
    val streak_days: Int? = null
) {
    val full_name: String
        get() = _fullName?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: email
}

data class AuthDataDto(
    val user: UserDto? = null,
    val token: String? = null
)

/**
 * Respuesta de POST /api/auth/login, POST /api/auth/register y GET /api/auth/me en Laravel Core:
 * { "user": {...}, "token": "...", "access_token": "...", "token_type": "Bearer" }
 */
data class AuthResponse(
    val status: String? = null,
    val success: Boolean? = null,
    val code: String? = null,
    val message: String? = null,
    val data: AuthDataDto? = null,
    val user: UserDto? = null,
    val token: String? = null,
    val access_token: String? = null,
    val token_type: String? = null
) {
    fun resolveUser(): UserDto? = user ?: data?.user
    fun resolveToken(): String? =
        (token ?: access_token ?: data?.token)?.takeIf { it.isNotBlank() }
}

data class GenericResponse(
    val status: String? = null,
    val success: Boolean? = null,
    val code: String? = null,
    val message: String? = null
)
