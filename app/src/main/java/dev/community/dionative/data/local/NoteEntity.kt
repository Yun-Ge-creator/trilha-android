package dev.community.dionative.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "lesson_notes",
    indices = [Index(value = ["lessonId"], unique = true)]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val lessonId: String,
    val lessonTitle: String,
    val trackId: String,
    val trackTitle: String,
    val content: String,
    val updatedAtEpochMs: Long
)

@Dao
interface NoteDao {
    @Query("SELECT * FROM lesson_notes ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM lesson_notes ORDER BY updatedAtEpochMs DESC")
    suspend fun getAllSnapshot(): List<NoteEntity>

    @Query("SELECT * FROM lesson_notes WHERE lessonId = :lessonId LIMIT 1")
    fun observeByLessonId(lessonId: String): Flow<NoteEntity?>

    @Query("SELECT * FROM lesson_notes WHERE lessonId = :lessonId LIMIT 1")
    suspend fun getByLessonId(lessonId: String): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NoteEntity)

    @Query("DELETE FROM lesson_notes WHERE lessonId = :lessonId")
    suspend fun deleteByLessonId(lessonId: String)
}
