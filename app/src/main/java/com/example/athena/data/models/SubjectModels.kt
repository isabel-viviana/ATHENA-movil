package com.example.athena.data.models

data class SubjectDto(
    val id: Int,
    val name: String,
    val slug: String? = null,
    val description: String? = null,
    val topics: List<TopicDto>? = null
)

data class TopicDto(
    val id: Int,
    val subject_id: Int,
    val name: String,
    val slug: String? = null,
    val description: String? = null
)

data class SubjectsResponse(
    val success: Boolean = true,
    val data: List<SubjectDto> = emptyList()
)
