package com.example.athena.data.models

data class LoginRequest(
    val email: String,
    val password: String
)

data class RegisterRequest(
    val full_name: String,
    val email: String,
    val password: String,
    val password_confirmation: String
)

data class UserDto(
    val id: Int,
    val full_name: String,
    val email: String,
    val role: String? = null,
    val phone: String? = null,
    val grade: String? = null,
    val target_icfes_score: Int? = null,
    val level: Int? = null,
    val xp: Int? = null,
    val coins: Int? = null,
    val streak_days: Int? = null
)

data class AuthResponse(
    val user: UserDto? = null,
    val token: String? = null,
    val access_token: String? = null,
    val token_type: String? = null,
    val message: String? = null
)

data class GenericResponse(
    val success: Boolean = true,
    val message: String? = null
)
