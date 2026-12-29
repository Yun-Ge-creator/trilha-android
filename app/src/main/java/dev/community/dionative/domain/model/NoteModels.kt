package dev.community.dionative.domain.model

data class LessonNote(
    val id: Long = 0L,
    val lessonId: String,
    val lessonTitle: String,
    val trackId: String,
    val trackTitle: String,
    val content: String,
    val updatedAtEpochMs: Long
)
