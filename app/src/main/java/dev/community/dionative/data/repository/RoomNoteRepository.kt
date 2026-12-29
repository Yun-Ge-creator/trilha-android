package dev.community.dionative.data.repository

import dev.community.dionative.data.local.NoteDao
import dev.community.dionative.data.local.NoteEntity
import dev.community.dionative.domain.model.LessonNote
import dev.community.dionative.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RoomNoteRepository(
    private val noteDao: NoteDao
) : NoteRepository {

    override fun observeAllNotes(): Flow<List<LessonNote>> =
        noteDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeNoteForLesson(lessonId: String): Flow<LessonNote?> =
        noteDao.observeByLessonId(lessonId).map { it?.toDomain() }

    override suspend fun saveNote(
        lessonId: String,
        lessonTitle: String,
        trackId: String,
        trackTitle: String,
        content: String
    ) {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) {
            noteDao.deleteByLessonId(lessonId)
            return
        }
        val existing = noteDao.getByLessonId(lessonId)
        noteDao.upsert(
            NoteEntity(
                id = existing?.id ?: 0L,
                lessonId = lessonId,
                lessonTitle = lessonTitle,
                trackId = trackId,
                trackTitle = trackTitle,
                content = trimmed,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteNote(lessonId: String) {
        noteDao.deleteByLessonId(lessonId)
    }

    override suspend fun exportAllAsMarkdown(): String {
        val notes = noteDao.getAllSnapshot()
        if (notes.isEmpty()) {
            return "# Minhas Anotações — DIO Native\n\nNenhuma anotação salva ainda.\n"
        }

        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR"))
        return buildString {
            appendLine("# Minhas Anotações — DIO Native")
            appendLine()
            val grouped = notes.groupBy { it.trackTitle }
            grouped.forEach { (trackTitle, trackNotes) ->
                appendLine("## $trackTitle")
                appendLine()
                trackNotes.forEach { note ->
                    appendLine("### ${note.lessonTitle}")
                    appendLine("_Atualizado em ${dateFormat.format(Date(note.updatedAtEpochMs))}_")
                    appendLine()
                    appendLine(note.content)
                    appendLine()
                    appendLine("---")
                    appendLine()
                }
            }
        }
    }

    private fun NoteEntity.toDomain(): LessonNote = LessonNote(
        id = id,
        lessonId = lessonId,
        lessonTitle = lessonTitle,
        trackId = trackId,
        trackTitle = trackTitle,
        content = content,
        updatedAtEpochMs = updatedAtEpochMs
    )
}
