package dev.community.dionative.data.repository

import dev.community.dionative.data.local.PreferencesStorage
import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.model.DataSourceMode
import dev.community.dionative.domain.model.LessonStatus
import dev.community.dionative.domain.repository.DioRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/**
 * Delegates transparently between MockDioRepository (Demo) and RemoteDioRepository (Real)
 * whenever the user toggles the mode in Settings.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SwitchableDioRepository(
    private val preferencesStorage: PreferencesStorage,
    private val mockRepository: MockDioRepository,
    val remoteRepository: RemoteDioRepository
) : DioRepository {

    private fun activeRepoFlow(): Flow<DioRepository> =
        preferencesStorage.preferencesFlow
            .map { it.dataSourceMode }
            .distinctUntilChanged()
            .map { mode ->
                when (mode) {
                    DataSourceMode.DEMO -> mockRepository
                    DataSourceMode.REAL -> remoteRepository
                }
            }

    private suspend fun currentRepo(): DioRepository =
        when (preferencesStorage.preferencesFlow.first().dataSourceMode) {
            DataSourceMode.DEMO -> mockRepository
            DataSourceMode.REAL -> remoteRepository
        }

    override fun observeTracks(): Flow<List<CourseTrack>> =
        activeRepoFlow().flatMapLatest { it.observeTracks() }

    override fun observeTrackById(trackId: String): Flow<CourseTrack?> =
        activeRepoFlow().flatMapLatest { it.observeTrackById(trackId) }

    override suspend fun refreshTracks(): Result<Unit> = currentRepo().refreshTracks()

    override suspend fun updateLessonStatus(
        trackId: String,
        lessonId: String,
        status: LessonStatus
    ) {
        currentRepo().updateLessonStatus(trackId, lessonId, status)
    }

    override suspend fun toggleFavorite(trackId: String) {
        currentRepo().toggleFavorite(trackId)
    }
}
