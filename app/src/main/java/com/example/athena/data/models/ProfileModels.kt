package com.example.athena.data.models

// =============================================================================
// 1. PERFIL DEL ESTUDIANTE (StudentProfileController.php en Question Bank :8001)
// =============================================================================

data class StudentProfileDto(
    val id: String? = null,
    val full_name: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val role: String? = null,
    val avatar_url: String? = null,
    val grade: String? = null,
    val target_icfes_score: Int? = null,
    val streak_days: Int? = 0,
    val status: String? = null,
    val created_at: String? = null,
    val last_login_at: String? = null
) {
    fun toUserDto(): UserDto {
        return UserDto(
            id = id?.toIntOrNull() ?: 0,
            name = full_name,
            email = email ?: "",
            role = role,
            status = status,
            phone = phone,
            grade = grade,
            target_icfes_score = target_icfes_score,
            avatar_url = avatar_url,
            streak_days = streak_days
        )
    }
}

/**
 * Campos aceptados por PUT /api/v1/student/profile (StudentProfileController@update líneas 166-172):
 * full_name, phone, grade, target_icfes_score (0..500), avatar_url.
 */
data class UpdateProfileRequest(
    val full_name: String? = null,
    val phone: String? = null,
    val grade: String? = null,
    val target_icfes_score: Int? = null,
    val avatar_url: String? = null
)

/**
 * Campos aceptados por POST /api/v1/student/profile/password (StudentProfileController@changePassword líneas 249-253):
 * current_password, new_password (min 6).
 */
data class QbChangePasswordRequest(
    val current_password: String,
    val new_password: String
)

// =============================================================================
// 2. LOGROS ACADÉMICOS REALES (GET /api/v1/student/achievements)
// =============================================================================

data class AchievementsDataDto(
    val summary: AchievementsSummaryDto? = null,
    val achievements: List<AchievementItemDto> = emptyList()
)

data class AchievementsSummaryDto(
    val unlocked_count: Int = 0,
    val total_count: Int = 0,
    val completion_percent: Int = 0,
    val total_answered: Int = 0,
    val distinct_correct: Int = 0,
    val accuracy: Double = 0.0,
    val streak_days: Int = 0,
    val distinct_subjects: Int = 0,
    val completed_exams_count: Int = 0
)

data class AchievementItemDto(
    val id: String,
    val title: String,
    val description: String,
    val category: String? = null,
    val icon: String? = null,
    val current: Int = 0,
    val target: Int = 1,
    val unit: String? = null,
    val progress_percent: Int = 0,
    val unlocked: Boolean = false
)

// =============================================================================
// 3. NOTIFICACIONES (StudentNotificationController.php)
// =============================================================================

data class NotificationDto(
    val id: Int,
    val title: String,
    val message: String,
    val type: String? = null,
    val is_read: Boolean = false,
    val created_at: String? = null
)

// =============================================================================
// 4. RANKING INSTITUCIONAL (StudentRankingController.php)
// =============================================================================

data class RankingItemDto(
    val rank: Int = 0,
    val student_id: String? = null,
    val full_name: String? = null,
    val public_name: String? = null,
    val avatar_url: String? = null,
    val grade: String? = null,
    val score: Int = 0,
    val distinct_correct: Int = 0,
    val total_answered: Int = 0,
    val accuracy: Double = 0.0,
    val last_activity: String? = null,
    val is_current_student: Boolean = false
) {
    fun resolveDisplayName(): String {
        val base = public_name?.takeIf { it.isNotBlank() }
            ?: full_name?.takeIf { it.isNotBlank() }
            ?: "Estudiante"
        return if (is_current_student) "$base (Tú)" else base
    }
}

data class RankingDataDto(
    val top_3: List<RankingItemDto> = emptyList(),
    val ranking: List<RankingItemDto> = emptyList(),
    val my_rank: RankingItemDto? = null,
    val total_participants: Int = 0
)
