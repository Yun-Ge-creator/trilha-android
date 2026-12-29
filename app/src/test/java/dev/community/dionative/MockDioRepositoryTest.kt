package dev.community.dionative

import dev.community.dionative.data.local.FavoriteTrackDao
import dev.community.dionative.data.local.FavoriteTrackEntity
import dev.community.dionative.data.local.LessonProgressDao
import dev.community.dionative.data.local.LessonProgressEntity
import dev.community.dionative.data.repository.MockDioRepository
import dev.community.dionative.domain.model.LessonStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MockDioRepositoryTest {

    private class FakeProgressDao : LessonProgressDao {
        private val items = MutableStateFlow<Map<String, LessonProgressEntity>>(emptyMap())

        override fun observeAll(): Flow<List<LessonProgressEntity>> =
            items.map { it.values.toList() }

        override suspend fun upsert(entity: LessonProgressEntity) {
            items.value = items.value + (entity.lessonId to entity)
        }

        override suspend fun clearAll() {
            items.value = emptyMap()
        }
    }

    private class FakeFavoriteDao : FavoriteTrackDao {
        private val ids = MutableStateFlow<Set<String>>(emptySet())

        override fun observeFavoriteIds(): Flow<List<String>> =
            ids.map { it.toList() }

        override suspend fun isFavorite(trackId: String): Boolean = trackId in ids.value

        override suspend fun addFavorite(entity: FavoriteTrackEntity) {
            ids.value = ids.value + entity.trackId
        }

        override suspend fun removeFavorite(trackId: String) {
            ids.value = ids.value - trackId
        }
    }

    @Test
    fun emitsSeedTracksAndPersistsLessonProgressAndFavorites() = runTest {
        val repo = MockDioRepository(FakeProgressDao(), FakeFavoriteDao())

        val initial = repo.observeTracks().first()
        assertTrue(initial.size >= 3)

        val linuxTrack = initial.first { it.id == "track-linux-fundamentals" }
        val pendingLesson = linuxTrack.allLessons.first { it.status == LessonStatus.PENDING }
        assertNotNull(pendingLesson)

        repo.updateLessonStatus(linuxTrack.id, pendingLesson.id, LessonStatus.COMPLETED)
        val updatedTrack = repo.observeTrackById(linuxTrack.id).first()!!
        val updatedLesson = updatedTrack.allLessons.first { it.id == pendingLesson.id }
        assertEquals(LessonStatus.COMPLETED, updatedLesson.status)

        val androidTrackId = "track-android-compose"
        assertFalse(repo.observeTrackById(androidTrackId).first()!!.isFavorite)
        repo.toggleFavorite(androidTrackId)
        assertTrue(repo.observeTrackById(androidTrackId).first()!!.isFavorite)
    }
}
