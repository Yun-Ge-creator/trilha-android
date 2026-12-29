package dev.community.dionative.domain.repository

import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.model.LessonStatus
import kotlinx.coroutines.flow.Flow

/**
 * Decoupled repository interface for DIO courses/tracks.
 * Implemented by both MockDioRepository (Demo) and RemoteDioRepository (Real + Scraper fallback).
 */
interface DioRepository {
    fun observeTracks(): Flow<List<CourseTrack>>
    fun observeTrackById(trackId: String): Flow<CourseTrack?>
    suspend fun refreshTracks(): Result<Unit>
    suspend fun updateLessonStatus(trackId: String, lessonId: String, status: LessonStatus)
    suspend fun toggleFavorite(trackId: String)
}
