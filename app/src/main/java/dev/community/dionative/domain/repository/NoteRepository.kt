package dev.community.dionative.domain.repository

import dev.community.dionative.domain.model.LessonNote
import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun observeAllNotes(): Flow<List<LessonNote>>
    fun observeNoteForLesson(lessonId: String): Flow<LessonNote?>
    suspend fun saveNote(
        lessonId: String,
        lessonTitle: String,
        trackId: String,
        trackTitle: String,
        content: String
    )
    suspend fun deleteNote(lessonId: String)
    suspend fun exportAllAsMarkdown(): String
}
