package dev.community.dionative.data.remote

import dev.community.dionative.core.util.YouTubeUrlParser
import dev.community.dionative.domain.model.CourseModule
import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.model.Lesson
import dev.community.dionative.domain.model.LessonMaterial
import dev.community.dionative.domain.model.LessonStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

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

/**
 * Real lesson item schema observed from DIO.me JSON API responses:
 * {
 *   "id": "uuid",
 *   "active": true,
 *   "name": "O que é um sistema operacional",
 *   "type": "video",
 *   "slug": "o-que-e-um-sistema-operacional",
 *   "content": "https://hermes.dio.me/contents/video/....mp4",
 *   "completed": false,
 *   "youtube_code": "QjLNDmctaog",
 *   "youtube_url": null,
 *   "pdf_url": null,
 *   "subtitles": [],
 *   "duration": "07:45"
 * }
 */
@Serializable
data class DioRealLessonDto(
    val id: String = "",
    val active: Boolean = true,
    val name: String = "",
    val type: String = "video",
    val slug: String = "",
    val content: String? = null,
    val completed: Boolean = false,
    @SerialName("youtube_code") val youtubeCode: String? = null,
    @SerialName("youtube_url") val youtubeUrl: String? = null,
    @SerialName("pdf_url") val pdfUrl: String? = null,
    val duration: String? = null
)

/**
 * Real module schema observed from:
 * GET https://sms.dio.me/api/tracks/{slug}/modules/
 */
@Serializable
data class DioRealModuleDto(
    val id: String = "",
    val name: String = "",
    @SerialName("total_activities") val totalActivities: Int = 0,
    @SerialName("total_activities_completed") val totalActivitiesCompleted: Int = 0,
    val code: String? = null
)

/**
 * Real unfinished course summary schema observed from:
 * GET https://sms.dio.me/api/users/{userId}/unfinished-courses/
 */
@Serializable
data class DioRealCourseSummaryDto(
    val id: String = "",
    val name: String = "",
    val slug: String = "",
    val badge: String? = null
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
                val directVideo = lesDto.videoUrl
                    .takeIf { it.startsWith("http") && extractedVideoId.isBlank() }
                    .orEmpty()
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
                    order = lesIdx,
                    videoUrl = directVideo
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
            subtitle = dto.subtitle.ifBlank { dto.description }
                .ifBlank { "Trilha sincronizada da sua conta DIO.me" },
            category = dto.category.ifBlank { "Formação" },
            level = dto.level.ifBlank { "Intermediário" },
            thumbnailUrl = resolvedThumb,
            modules = mappedModules,
            sourceUrl = dto.url.ifBlank { "https://web.dio.me" }
        )
    }

    /**
     * Quickly detects whether a raw JSON payload matches DIO's real lessons array schema.
     */
    fun looksLikeRealLessonsJson(rawJson: String): Boolean {
        val trimmed = rawJson.trimStart()
        if (!trimmed.startsWith("[")) return false
        return trimmed.contains("\"youtube_code\"")
            || trimmed.contains("hermes.dio.me/contents/")
            || (trimmed.contains("\"slug\"") && trimmed.contains("\"duration\"") && trimmed.contains("\"completed\""))
    }

    /**
     * Parses a real DIO lessons JSON array into a CourseTrack ready for the native UI.
     */
    fun tryParseRealLessons(
        json: Json,
        rawJson: String,
        sourceUrl: String,
        fallbackTitle: String = ""
    ): CourseTrack? {
        if (!looksLikeRealLessonsJson(rawJson)) return null
        val dtoList = runCatching {
            json.decodeFromString<List<DioRealLessonDto>>(rawJson.trim())
        }.getOrNull() ?: return null
        return mapRealLessonsToTrack(dtoList, sourceUrl, fallbackTitle)
    }

    fun mapRealLessonsToTrack(
        dtoList: List<DioRealLessonDto>,
        sourceUrl: String,
        fallbackTitle: String = ""
    ): CourseTrack? {
        val activeLessons = dtoList.filter { it.active && it.name.isNotBlank() }
        if (activeLessons.isEmpty()) return null

        val lessonIdFromUrl = extractLessonIdFromUrl(sourceUrl)
        val keySeed = lessonIdFromUrl ?: activeLessons.first().id.ifBlank { sourceUrl }
        val trackId = if (lessonIdFromUrl != null) {
            "dio-lesson-$lessonIdFromUrl"
        } else {
            "dio-lessons-${abs(keySeed.hashCode())}"
        }
        val moduleId = "$trackId-mod-0"

        val mappedLessons = activeLessons.mapIndexed { idx, dto ->
            val lessonId = dto.id.ifBlank { "$moduleId-les-$idx" }
            val youtubeId = YouTubeUrlParser.extractVideoId(dto.youtubeCode)
                ?: YouTubeUrlParser.extractVideoId(dto.youtubeUrl)
                ?: ""
            val directMp4 = dto.content
                ?.trim()
                ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                .orEmpty()
            val materials = buildList {
                val pdf = dto.pdfUrl?.trim().orEmpty()
                if (pdf.startsWith("http://") || pdf.startsWith("https://")) {
                    add(
                        LessonMaterial(
                            id = "$lessonId-pdf",
                            title = "Slides / PDF da Aula",
                            url = pdf,
                            type = "PDF"
                        )
                    )
                }
            }
            val durationMin = parseDurationMinutes(dto.duration)
            val status = if (dto.completed) LessonStatus.COMPLETED else LessonStatus.PENDING
            val descriptionParts = buildList {
                add("Tipo: ${dto.type.replaceFirstChar { it.uppercase() }}")
                if (!dto.duration.isNullOrBlank()) add("Duração: ${dto.duration}")
                if (youtubeId.isNotBlank() && directMp4.isNotBlank()) {
                    add("YouTube + MP4 direto disponíveis")
                } else if (directMp4.isNotBlank()) {
                    add("Vídeo MP4 direto disponível")
                }
            }

            Lesson(
                id = lessonId,
                moduleId = moduleId,
                trackId = trackId,
                title = dto.name.trim(),
                description = descriptionParts.joinToString(" · "),
                youtubeVideoId = youtubeId,
                durationMinutes = durationMin,
                status = status,
                materials = materials,
                order = idx + 1,
                lessonUrl = sourceUrl.ifBlank { "https://web.dio.me/" },
                videoUrl = directMp4
            )
        }

        val firstVideoId = mappedLessons.firstOrNull { it.youtubeVideoId.isNotBlank() }?.youtubeVideoId
        val resolvedTitle = fallbackTitle.ifBlank {
            val firstTitle = mappedLessons.first().title
            "Aulas DIO · $firstTitle"
        }

        return CourseTrack(
            id = trackId,
            title = resolvedTitle,
            subtitle = "${mappedLessons.size} aula(s) real(is) sincronizada(s) da sua conta DIO.me",
            category = "DIO.me · Real",
            level = "Sua Conta",
            thumbnailUrl = firstVideoId?.let { YouTubeUrlParser.buildThumbnailUrl(it) }.orEmpty(),
            accentHex = 0xFFE4105D,
            modules = listOf(
                CourseModule(
                    id = moduleId,
                    trackId = trackId,
                    title = "Aulas Capturadas",
                    subtitle = "${mappedLessons.size} vídeo(s)",
                    lessons = mappedLessons
                )
            ),
            sourceUrl = sourceUrl.ifBlank { "https://web.dio.me/" }
        )
    }

    private val TRACK_SLUG_REGEX = Regex(
        """(?:/api/tracks/|/track/)([a-zA-Z0-9_-]+)""",
        RegexOption.IGNORE_CASE
    )

    fun extractTrackSlugFromUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return TRACK_SLUG_REGEX.find(url)?.groupValues?.getOrNull(1)?.lowercase()
    }

    fun formatSlugAsTitle(slug: String): String {
        val cleaned = slug.replace('-', ' ').replace('_', ' ').trim()
        if (cleaned.isEmpty()) return "Trilha DIO.me"
        return cleaned.split(Regex("\\s+")).joinToString(" ") { word ->
            if (word.length <= 2) word.lowercase()
            else word.replaceFirstChar { it.uppercase() }
        }
    }

    private val USER_ID_REGEX = Regex(
        """/api/users/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})""",
        RegexOption.IGNORE_CASE
    )

    fun extractUserIdFromUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return USER_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.lowercase()
    }

    private val LESSON_ID_REGEX = Regex(
        """/api/lessons/([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})/contents""",
        RegexOption.IGNORE_CASE
    )

    fun extractLessonIdFromUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return LESSON_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.lowercase()
    }

    private val UUID_REGEX = Regex(
        """[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"""
    )

    private val COMPLETION_KEYWORDS_REGEX = Regex(
        """(complete|finish|progress|done|check|watched)""",
        RegexOption.IGNORE_CASE
    )

    fun isLikelyCompletionCall(method: String, url: String): Boolean {
        val m = method.trim().uppercase()
        if (m != "POST" && m != "PUT" && m != "PATCH") return false
        return url.contains("dio.me", ignoreCase = true) && COMPLETION_KEYWORDS_REGEX.containsMatchIn(url)
    }

    /**
     * Converts a captured completion URL into a community-reusable template by replacing
     * the user's UUID with {userId} and lesson/content UUIDs with {lessonId}/{contentId}.
     */
    fun templatizeCompletionUrl(url: String, knownUserId: String = ""): String {
        var result = url.trim()
        if (knownUserId.isNotBlank()) {
            result = result.replace(knownUserId, "{userId}", ignoreCase = true)
        }
        result = result.replace(
            Regex("""(/users/)$UUID_REGEX""", RegexOption.IGNORE_CASE),
            "$1{userId}"
        )
        result = result.replace(
            Regex("""(/lessons/)$UUID_REGEX""", RegexOption.IGNORE_CASE),
            "$1{lessonId}"
        )
        result = result.replace(
            Regex("""(/contents/)$UUID_REGEX""", RegexOption.IGNORE_CASE),
            "$1{contentId}"
        )
        // Any remaining standalone UUID is likely the contentId being marked completed
        result = result.replace(UUID_REGEX, "{contentId}")
        return result
    }

    fun classifyApiPayload(rawJson: String): String? = when {
        looksLikeRealCoursesJson(rawJson) -> "CURSOS ✓"
        looksLikeRealModulesJson(rawJson) -> "MÓDULOS ✓"
        looksLikeRealLessonsJson(rawJson) -> "AULAS ✓"
        else -> null
    }

    fun classifyApiCall(method: String, url: String, rawJson: String): String? {
        if (isLikelyCompletionCall(method, url)) return "CONCLUIR?"
        return classifyApiPayload(rawJson)
    }

    fun looksLikeRealCoursesJson(rawJson: String): Boolean {
        val trimmed = rawJson.trimStart()
        if (!trimmed.startsWith("[")) return false
        return trimmed.contains("\"badge\"")
            && trimmed.contains("\"slug\"")
            && trimmed.contains("\"name\"")
    }

    fun tryParseRealCourses(
        json: Json,
        rawJson: String
    ): List<CourseTrack>? {
        if (!looksLikeRealCoursesJson(rawJson)) return null
        val dtoList = runCatching {
            json.decodeFromString<List<DioRealCourseSummaryDto>>(rawJson.trim())
        }.getOrNull() ?: return null
        return mapRealCoursesToTracks(dtoList).takeIf { it.isNotEmpty() }
    }

    fun mapRealCoursesToTracks(dtoList: List<DioRealCourseSummaryDto>): List<CourseTrack> {
        return dtoList.mapNotNull { dto ->
            if (dto.name.isBlank()) return@mapNotNull null
            val key = dto.slug.ifBlank { dto.id }
            if (key.isBlank()) return@mapNotNull null
            CourseTrack(
                id = "dio-course-$key",
                title = dto.name.trim(),
                subtitle = "Curso em andamento na sua conta DIO.me",
                category = "DIO.me · Em Andamento",
                level = "Sua Conta",
                thumbnailUrl = dto.badge?.trim().orEmpty(),
                accentHex = 0xFFE4105D,
                modules = emptyList(),
                sourceUrl = "https://web.dio.me/",
                remoteSlug = dto.slug.trim()
            )
        }
    }

    fun looksLikeRealModulesJson(rawJson: String): Boolean {
        val trimmed = rawJson.trimStart()
        if (!trimmed.startsWith("[")) return false
        return trimmed.contains("\"total_activities\"")
            && trimmed.contains("\"total_activities_completed\"")
    }

    fun tryParseRealModules(
        json: Json,
        rawJson: String,
        sourceUrl: String
    ): CourseTrack? {
        if (!looksLikeRealModulesJson(rawJson)) return null
        val dtoList = runCatching {
            json.decodeFromString<List<DioRealModuleDto>>(rawJson.trim())
        }.getOrNull() ?: return null
        return mapRealModulesToTrack(dtoList, sourceUrl)
    }

    fun mapRealModulesToTrack(
        dtoList: List<DioRealModuleDto>,
        sourceUrl: String,
        explicitSlug: String? = null
    ): CourseTrack? {
        val validModules = dtoList.filter { it.name.isNotBlank() }
        if (validModules.isEmpty()) return null

        val slug = explicitSlug?.takeIf { it.isNotBlank() }
            ?: extractTrackSlugFromUrl(sourceUrl)
            ?: abs(validModules.first().id.hashCode()).toString()
        val trackId = "dio-track-$slug"
        val totalActivities = validModules.sumOf { it.totalActivities }
        val totalCompleted = validModules.sumOf { it.totalActivitiesCompleted }

        val mappedModules = validModules.mapIndexed { idx, modDto ->
            val moduleId = modDto.id.ifBlank { "$trackId-mod-$idx" }
            CourseModule(
                id = moduleId,
                trackId = trackId,
                title = modDto.name.trim(),
                subtitle = "${modDto.totalActivitiesCompleted}/${modDto.totalActivities} atividades",
                lessons = emptyList(),
                reportedTotalCount = modDto.totalActivities,
                reportedCompletedCount = modDto.totalActivitiesCompleted
            )
        }

        return CourseTrack(
            id = trackId,
            title = formatSlugAsTitle(slug),
            subtitle = "${mappedModules.size} módulo(s) · $totalCompleted/$totalActivities atividades concluídas",
            category = "DIO.me · Real",
            level = "Sua Conta",
            thumbnailUrl = "",
            accentHex = 0xFF7B61FF,
            modules = mappedModules,
            sourceUrl = "https://web.dio.me/track/$slug",
            remoteSlug = slug
        )
    }

    /**
     * Parses duration strings like "07:45", "14:44", or "01:12:30" into rounded minutes.
     */
    fun parseDurationMinutes(rawDuration: String?): Int {
        if (rawDuration.isNullOrBlank()) return 10
        val parts = rawDuration.trim().split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> {
                val (min, sec) = parts
                (min + if (sec >= 30) 1 else 0).coerceAtLeast(1)
            }
            3 -> {
                val (hour, min, sec) = parts
                (hour * 60 + min + if (sec >= 30) 1 else 0).coerceAtLeast(1)
            }
            1 -> parts[0].coerceAtLeast(1)
            else -> 10
        }
    }
}
