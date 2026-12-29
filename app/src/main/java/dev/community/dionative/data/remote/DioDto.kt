package dev.community.dionative.data.remote

import dev.community.dionative.core.util.YouTubeUrlParser
import dev.community.dionative.domain.model.CourseModule
import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.model.Lesson
import dev.community.dionative.domain.model.LessonMaterial
import dev.community.dionative.domain.model.LessonStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DioTracksEnvelopeDto(
    val data: List<DioTrackDto> = emptyList(),
    val items: List<DioTrackDto> = emptyList(),
    val tracks: List<DioTrackDto> = emptyList()
)

@Serializable
data class DioTrackDto(
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val description: String = "",
    val category: String = "Formação",
    val level: String = "Intermediário",
    @SerialName("thumbnail_url") val thumbnailUrl: String = "",
    val image: String = "",
    val url: String = "https://web.dio.me",
    val modules: List<DioModuleDto> = emptyList()
)

@Serializable
data class DioModuleDto(
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val lessons: List<DioLessonDto> = emptyList()
)

@Serializable
data class DioLessonDto(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    @SerialName("video_url") val videoUrl: String = "",
    @SerialName("youtube_id") val youtubeId: String = "",
    @SerialName("duration_minutes") val durationMinutes: Int = 10,
    val completed: Boolean = false,
    val materials: List<DioMaterialDto> = emptyList()
)

@Serializable
data class DioMaterialDto(
    val id: String = "",
    val title: String = "",
    val url: String = "",
    val type: String = "Link"
)

object DioDtoMapper {

    fun mapEnvelope(envelope: DioTracksEnvelopeDto): List<CourseTrack> {
        val rawTracks = when {
            envelope.data.isNotEmpty() -> envelope.data
            envelope.items.isNotEmpty() -> envelope.items
            else -> envelope.tracks
        }
        return rawTracks.mapIndexedNotNull { idx, dto -> mapTrack(dto, idx) }
    }

    fun mapTrack(dto: DioTrackDto, fallbackIndex: Int = 0): CourseTrack? {
        if (dto.title.isBlank()) return null
        val trackId = dto.id.ifBlank { "remote-track-$fallbackIndex" }

        val mappedModules = dto.modules.mapIndexed { modIdx, modDto ->
            val moduleId = modDto.id.ifBlank { "$trackId-mod-$modIdx" }
            val mappedLessons = modDto.lessons.mapIndexed { lesIdx, lesDto ->
                val lessonId = lesDto.id.ifBlank { "$moduleId-les-$lesIdx" }
                val extractedVideoId = YouTubeUrlParser.extractVideoId(lesDto.youtubeId)
                    ?: YouTubeUrlParser.extractVideoId(lesDto.videoUrl)
                    ?: ""
                Lesson(
                    id = lessonId,
                    moduleId = moduleId,
                    trackId = trackId,
                    title = lesDto.title.ifBlank { "Aula ${lesIdx + 1}" },
                    description = lesDto.description,
                    youtubeVideoId = extractedVideoId,
                    durationMinutes = lesDto.durationMinutes.coerceAtLeast(1),
                    status = if (lesDto.completed) LessonStatus.COMPLETED else LessonStatus.PENDING,
                    materials = lesDto.materials.mapIndexedNotNull { matIdx, mat ->
                        if (mat.url.isBlank()) null
                        else LessonMaterial(
                            id = mat.id.ifBlank { "$lessonId-mat-$matIdx" },
                            title = mat.title.ifBlank { "Material complementar" },
                            url = mat.url,
                            type = mat.type.ifBlank { "Link" }
                        )
                    },
                    order = lesIdx
                )
            }
            CourseModule(
                id = moduleId,
                trackId = trackId,
                title = modDto.title.ifBlank { "Módulo ${modIdx + 1}" },
                subtitle = modDto.subtitle,
                lessons = mappedLessons
            )
        }

        val firstVideoId = mappedModules
            .flatMap { it.lessons }
            .firstOrNull { it.youtubeVideoId.isNotBlank() }
            ?.youtubeVideoId

        val resolvedThumb = dto.thumbnailUrl
            .ifBlank { dto.image }
            .ifBlank { firstVideoId?.let { YouTubeUrlParser.buildThumbnailUrl(it) }.orEmpty() }

        return CourseTrack(
            id = trackId,
            title = dto.title.trim(),
            subtitle = dto.subtitle.ifBlank { dto.description }.ifBlank { "Trilha sincronizada da sua conta DIO.me" },
            category = dto.category.ifBlank { "Formação" },
            level = dto.level.ifBlank { "Intermediário" },
            thumbnailUrl = resolvedThumb,
            modules = mappedModules,
            sourceUrl = dto.url.ifBlank { "https://web.dio.me" }
        )
    }
}
