package com.example.athena.data.models

data class ProfileResponse(
    val success: Boolean,
    val message: String? = null,
    val data: UserDto? = null
)

data class UpdateProfileRequest(
    val full_name: String? = null,
    val phone: String? = null,
    val grade: String? = null,
    val target_icfes_score: Int? = null
)

data class NotificationDto(
    val id: Int,
    val title: String,
    val message: String,
    val type: String? = null,
    val is_read: Boolean = false,
    val created_at: String? = null
)

data class NotificationsResponse(
    val success: Boolean,
    val data: List<NotificationDto>? = emptyList()
)

data class RankingItemDto(
    val position: Int,
    val user_id: Int,
    val name: String,
    val grade: String? = null,
    val score_points: Int = 0,
    val average_score: Double = 0.0,
    val is_current_user: Boolean = false
)

data class RankingDataDto(
    val leaderboard: List<RankingItemDto> = emptyList(),
    val current_user: RankingItemDto? = null
)

data class RankingResponse(
    val success: Boolean,
    val message: String? = null,
    val data: RankingDataDto? = null
)
