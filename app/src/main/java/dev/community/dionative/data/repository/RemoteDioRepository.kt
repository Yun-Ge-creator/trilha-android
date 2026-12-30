package dev.community.dionative.data.repository

import dev.community.dionative.core.util.YouTubeUrlParser
import dev.community.dionative.data.local.FavoriteTrackDao
import dev.community.dionative.data.local.FavoriteTrackEntity
import dev.community.dionative.data.local.LessonProgressDao
import dev.community.dionative.data.local.LessonProgressEntity
import dev.community.dionative.data.local.PreferencesStorage
import dev.community.dionative.data.local.SessionStorage
import dev.community.dionative.data.remote.DioApiService
import dev.community.dionative.data.remote.DioDtoMapper
import dev.community.dionative.data.remote.DioTrackDto
import dev.community.dionative.data.remote.DioTracksEnvelopeDto
import dev.community.dionative.data.remote.HeadlessDomScraper
import dev.community.dionative.domain.model.CourseModule
import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.model.Lesson
import dev.community.dionative.domain.model.LessonStatus
import dev.community.dionative.domain.model.ScrapedCourseSnapshot
import dev.community.dionative.domain.repository.DioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Real-mode DioRepository backed by:
 * 1. Verified sms.dio.me endpoints via Retrofit + OkHttp AuthInterceptor (using user's encrypted session).
 * 2. Automatic parallel module hydration for tracks/courses with known slugs.
 * 3. Configurable completion sync template (POST/PUT/PATCH) without guessing undocumented write paths.
 * 4. Intelligent fallback via HeadlessDomScraper when no endpoint is mapped yet or if a REST contract changes.
 * Local lesson completion and favorites are overlaid from Room.
 */
class RemoteDioRepository(
    private val apiService: DioApiService,
    private val sessionStorage: SessionStorage,
    private val preferencesStorage: PreferencesStorage,
    private val headlessDomScraper: HeadlessDomScraper,
    private val progressDao: LessonProgressDao,
    private val favoriteDao: FavoriteTrackDao,
    private val json: Json
) : DioRepository {

    private val rawRemoteTracks = MutableStateFlow<List<CourseTrack>>(emptyList())

    private val _lastCompletionSyncMessage = MutableStateFlow<String?>(null)
    val lastCompletionSyncMessage: StateFlow<String?> = _lastCompletionSyncMessage.asStateFlow()

    fun clearCompletionSyncMessage() {
        _lastCompletionSyncMessage.value = null
    }

    override fun observeTracks(): Flow<List<CourseTrack>> {
        return combine(
            rawRemoteTracks,
            progressDao.observeAll(),
            favoriteDao.observeFavoriteIds()
        ) { tracks, progressList, favoriteIds ->
            val progressMap = progressList.associate { entity ->
                entity.lessonId to (runCatching { LessonStatus.valueOf(entity.statusName) }
                    .getOrDefault(LessonStatus.PENDING))
            }
            val favSet = favoriteIds.toSet()
            tracks.map { track ->
                track.copy(
                    isFavorite = track.id in favSet,
                    modules = track.modules.map { module ->
                        module.copy(
                            lessons = module.lessons.map { lesson ->
                                val persisted = progressMap[lesson.id]
                                if (persisted != null) lesson.copy(status = persisted) else lesson
                            }
                        )
                    }
                )
            }
        }
    }

    override fun observeTrackById(trackId: String): Flow<CourseTrack?> =
        observeTracks().map { tracks -> tracks.firstOrNull { it.id == trackId } }

    override suspend fun refreshTracks(): Result<Unit> = withContext(Dispatchers.IO) {
        val session = sessionStorage.currentSession()
        if (!session.isAuthenticated) {
            return@withContext Result.failure(
                IllegalStateException("Sessão não conectada. Faça login em web.dio.me na aba Perfil.")
            )
        }

        // Step 1: Verified community endpoint for user's real unfinished courses
        if (session.userId.isNotBlank()) {
            val coursesResult = runCatching {
                val response = apiService.fetchUnfinishedCourses(session.userId)
                if (!response.isSuccessful) {
                    error("HTTP ${response.code()} ao buscar cursos em andamento")
                }
                val dtoList = response.body().orEmpty()
                DioDtoMapper.mapRealCoursesToTracks(dtoList)
            }
            val realCourses = coursesResult.getOrNull().orEmpty()
            if (realCourses.isNotEmpty()) {
                mergeCoursesList(realCourses)
                // Automatically hydrate modules for any course/track slug without blocking the whole list
                coroutineScope {
                    realCourses
                        .filter { it.remoteSlug.isNotBlank() }
                        .take(8)
                        .map { course ->
                            async {
                                fetchModulesForSlug(course.remoteSlug)
                            }
                        }
                        .awaitAll()
                }
                return@withContext Result.success(Unit)
            }
        }

        val prefs = preferencesStorage.preferencesFlow.first()

        // Step 2: Try custom mapped REST endpoint if configured via API Inspector
        if (prefs.customTracksEndpoint.isNotBlank()) {
            val fullUrl = buildEndpointUrl(prefs.customApiBaseUrl, prefs.customTracksEndpoint)
            val restResult = runCatching {
                val response = apiService.fetchRawJson(fullUrl)
                if (!response.isSuccessful) {
                    error("HTTP ${response.code()} ao consultar endpoint mapeado")
                }
                val body = response.body()?.string().orEmpty().trim()
                parseTracksJson(body, fullUrl)
            }
            val parsed = restResult.getOrNull().orEmpty()
            if (parsed.isNotEmpty()) {
                mergeCoursesList(parsed)
                return@withContext Result.success(Unit)
            }
        }

        // Step 3: Intelligent fallback using Headless WebView DOM Scraper
        val scraped = headlessDomScraper.scrapeUrl("https://web.dio.me/")
        if (scraped != null) {
            val fallbackTrack = mapScrapedSnapshotToTrack(scraped)
            if (fallbackTrack != null) {
                upsertTrack(fallbackTrack)
                return@withContext Result.success(Unit)
            }
        }

        Result.failure(
            IllegalStateException(
                "Nenhum curso retornado ainda. Abra o Inspetor de API em Perfil > Diagnóstico para capturar automaticamente sua sessão e seus cursos reais."
            )
        )
    }

    /**
     * Allows live fetch/XHR hooks (AuthLoginScreen and ApiInspectorScreen) to ingest real
     * DIO courses, modules, and lesson JSON payloads automatically as soon as they appear
     * during browsing, while dynamically learning each user's own userId.
     */
    fun ingestRawApiJson(rawJson: String, sourceUrl: String): CourseTrack? {
        DioDtoMapper.extractUserIdFromUrl(sourceUrl)?.let { detectedUserId ->
            sessionStorage.updateUserId(detectedUserId)
        }

        // 1. Real unfinished courses list from https://sms.dio.me/api/users/{userId}/unfinished-courses/
        DioDtoMapper.tryParseRealCourses(
            json = json,
            rawJson = rawJson
        )?.let { courseList ->
            mergeCoursesList(courseList)
            return courseList.firstOrNull()
        }

        // 2. Real track modules array from https://sms.dio.me/api/tracks/{slug}/modules/
        DioDtoMapper.tryParseRealModules(
            json = json,
            rawJson = rawJson,
            sourceUrl = sourceUrl
        )?.let { modulesTrack ->
            return mergeModulesTrack(modulesTrack)
        }

        // 3. Real lessons array (youtube_code, content MP4, pdf_url, duration)
        DioDtoMapper.tryParseRealLessons(
            json = json,
            rawJson = rawJson,
            sourceUrl = sourceUrl
        )?.let { lessonsTrack ->
            return attachLessonsTrack(lessonsTrack, sourceUrl)
        }

        return null
    }

    private fun mergeCoursesList(incomingList: List<CourseTrack>) {
        if (incomingList.isEmpty()) return
        val existingById = rawRemoteTracks.value.associateBy { it.id }
        val mergedIncoming = incomingList.map { course ->
            val prev = existingById[course.id]
            if (prev != null && prev.modules.isNotEmpty()) {
                course.copy(modules = prev.modules)
            } else {
                course
            }
        }
        val incomingIds = incomingList.map { it.id }.toSet()
        val remaining = rawRemoteTracks.value.filterNot { it.id in incomingIds }
        rawRemoteTracks.value = mergedIncoming + remaining
    }

    /**
     * Fetches modules directly from the verified sms.dio.me endpoint for any known track slug.
     */
    suspend fun fetchModulesForSlug(slug: String): Result<CourseTrack> = withContext(Dispatchers.IO) {
        runCatching {
            val response = apiService.fetchTrackModules(slug)
            if (!response.isSuccessful) {
                error("HTTP ${response.code()} ao buscar módulos de $slug")
            }
            val body = response.body().orEmpty()
            val mapped = DioDtoMapper.mapRealModulesToTrack(
                dtoList = body,
                sourceUrl = "https://sms.dio.me/api/tracks/$slug/modules/",
                explicitSlug = slug
            ) ?: error("Nenhum módulo retornado para $slug")
            mergeModulesTrack(mapped)
        }
    }

    /**
     * Fetches lesson contents (YouTube codes, direct hermes.dio.me MP4 streams, PDF slides)
     * directly from the verified sms.dio.me endpoint for any known lesson UUID.
     */
    suspend fun fetchLessonContents(lessonId: String): Result<CourseTrack> = withContext(Dispatchers.IO) {
        runCatching {
            val response = apiService.fetchLessonContents(lessonId)
            if (!response.isSuccessful) {
                error("HTTP ${response.code()} ao buscar conteúdos da aula $lessonId")
            }
            val sourceUrl = "https://sms.dio.me/api/lessons/$lessonId/contents/"
            val body = response.body().orEmpty()
            val mapped = DioDtoMapper.mapRealLessonsToTrack(
                dtoList = body,
                sourceUrl = sourceUrl
            ) ?: error("Nenhum conteúdo de vídeo retornado para a aula $lessonId")
            attachLessonsTrack(mapped, sourceUrl)
        }
    }

    private fun mergeModulesTrack(incoming: CourseTrack): CourseTrack {
        val current = rawRemoteTracks.value.firstOrNull { existing ->
            existing.id == incoming.id ||
                (incoming.remoteSlug.isNotBlank() && existing.remoteSlug == incoming.remoteSlug)
        }
        val merged = if (current == null) {
            incoming
        } else {
            val existingById = current.modules.associateBy { it.id }
            val mergedModules = incoming.modules.map { mod ->
                val prev = existingById[mod.id]
                val rekeyed = mod.copy(trackId = current.id)
                if (prev != null && prev.lessons.isNotEmpty()) {
                    rekeyed.copy(
                        lessons = prev.lessons.map { it.copy(trackId = current.id) }
                    )
                } else {
                    rekeyed
                }
            }
            current.copy(
                subtitle = incoming.subtitle.ifBlank { current.subtitle },
                thumbnailUrl = current.thumbnailUrl.ifBlank { incoming.thumbnailUrl },
                remoteSlug = current.remoteSlug.ifBlank { incoming.remoteSlug },
                modules = mergedModules
            )
        }
        upsertTrack(merged)
        return merged
    }

    private fun attachLessonsTrack(lessonsTrack: CourseTrack, sourceUrl: String): CourseTrack {
        val newLessons = lessonsTrack.allLessons
        val slugFromUrl = DioDtoMapper.extractTrackSlugFromUrl(sourceUrl)
        val lessonIdFromUrl = DioDtoMapper.extractLessonIdFromUrl(sourceUrl)
        val matchedTrack = rawRemoteTracks.value.firstOrNull { existing ->
            (slugFromUrl != null && existing.id == "dio-track-$slugFromUrl") ||
                (lessonIdFromUrl != null && existing.sourceUrl.contains(lessonIdFromUrl, ignoreCase = true)) ||
                existing.modules.any { mod ->
                    mod.id.isNotBlank() && sourceUrl.contains(mod.id, ignoreCase = true)
                }
        }

        if (matchedTrack == null) {
            upsertTrack(lessonsTrack)
            return lessonsTrack
        }

        val updatedModules = matchedTrack.modules.mapIndexed { idx, mod ->
            val idMatch = mod.id.isNotBlank() && sourceUrl.contains(mod.id, ignoreCase = true)
            val shouldAttach = idMatch || (matchedTrack.modules.none { m ->
                m.id.isNotBlank() && sourceUrl.contains(m.id, ignoreCase = true)
            } && idx == 0)
            if (shouldAttach) {
                mod.copy(
                    lessons = newLessons.map { lesson ->
                        lesson.copy(moduleId = mod.id, trackId = matchedTrack.id)
                    }
                )
            } else {
                mod
            }
        }

        val updatedTrack = matchedTrack.copy(
            thumbnailUrl = matchedTrack.thumbnailUrl.ifBlank { lessonsTrack.thumbnailUrl },
            modules = updatedModules
        )
        upsertTrack(updatedTrack)
        return updatedTrack
    }

    /**
     * Allows the API Inspector screen to feed a freshly scraped DOM page directly into the
     * native course catalog.
     */
    fun ingestScrapedSnapshot(snapshot: ScrapedCourseSnapshot) {
        val mapped = mapScrapedSnapshotToTrack(snapshot) ?: return
        upsertTrack(mapped)
    }

    private fun upsertTrack(track: CourseTrack) {
        val existing = rawRemoteTracks.value.filterNot { it.id == track.id }
        rawRemoteTracks.value = listOf(track) + existing
    }

    /**
     * Automatically fetches modules (for track/course slugs) or lesson contents (for lesson UUIDs)
     * when opening a real course/track whose modules or lessons are still empty.
     */
    suspend fun ensureTrackModulesLoaded(trackId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val current = rawRemoteTracks.value.firstOrNull { it.id == trackId }
            ?: return@withContext Result.success(Unit)

        if (current.modules.isNotEmpty() && current.allLessons.isNotEmpty()) {
            return@withContext Result.success(Unit)
        }

        val slug = current.remoteSlug.ifBlank {
            DioDtoMapper.extractTrackSlugFromUrl(current.sourceUrl).orEmpty()
        }
        if (slug.isNotBlank() && current.modules.isEmpty()) {
            val result = fetchModulesForSlug(slug)
            if (result.isSuccess) {
                return@withContext Result.success(Unit)
            }
        }

        val lessonId = DioDtoMapper.extractLessonIdFromUrl(current.sourceUrl)
        if (!lessonId.isNullOrBlank() && current.allLessons.isEmpty()) {
            val result = fetchLessonContents(lessonId)
            if (result.isSuccess) {
                return@withContext Result.success(Unit)
            }
        }

        Result.failure(IllegalStateException("Módulos ainda não disponíveis via API para este item."))
    }

    override suspend fun updateLessonStatus(
        trackId: String,
        lessonId: String,
        status: LessonStatus
    ) {
        // 1. Always save locally first (offline-first, instant UI)
        progressDao.upsert(
            LessonProgressEntity(
                lessonId = lessonId,
                trackId = trackId,
                statusName = status.name,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )

        // 2. When marking COMPLETED in Real mode, sync to DIO if a verified completion endpoint template is mapped
        if (status != LessonStatus.COMPLETED) return
        val session = sessionStorage.currentSession()
        val prefs = preferencesStorage.preferencesFlow.first()
        if (!session.isAuthenticated) return

        val template = prefs.customCompleteEndpointTemplate.trim()
        if (template.isBlank()) {
            _lastCompletionSyncMessage.value =
                "Salvo localmente! Para sincronizar na DIO, mapeie o POST/PATCH de conclusão no Inspetor de API."
            return
        }

        val resolvedUrl = resolveCompletionUrl(
            template = template,
            lessonId = lessonId,
            userId = session.userId
        )
        val syncResult = withContext(Dispatchers.IO) {
            runCatching {
                val response = when (prefs.customCompleteMethod.uppercase()) {
                    "PUT" -> apiService.putDynamic(resolvedUrl)
                    "PATCH" -> apiService.patchDynamic(resolvedUrl)
                    else -> apiService.postDynamic(resolvedUrl)
                }
                if (!response.isSuccessful) {
                    error("HTTP ${response.code()}")
                }
            }
        }

        _lastCompletionSyncMessage.value = syncResult.fold(
            onSuccess = { "Aula concluída e sincronizada na DIO.me ✓" },
            onFailure = { err -> "Salvo localmente (falha ao sincronizar na DIO: ${err.message})" }
        )
    }

    internal fun resolveCompletionUrl(
        template: String,
        lessonId: String,
        userId: String
    ): String = template
        .replace("{contentId}", lessonId)
        .replace("{lessonId}", lessonId)
        .replace("{userId}", userId)

    override suspend fun toggleFavorite(trackId: String) {
        if (favoriteDao.isFavorite(trackId)) {
            favoriteDao.removeFavorite(trackId)
        } else {
            favoriteDao.addFavorite(
                FavoriteTrackEntity(
                    trackId = trackId,
                    addedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    internal fun parseTracksJson(rawJson: String, sourceUrl: String = ""): List<CourseTrack> {
        if (rawJson.isBlank()) return emptyList()
        DioDtoMapper.tryParseRealCourses(json, rawJson)?.let { courseList ->
            return courseList
        }
        DioDtoMapper.tryParseRealModules(json, rawJson, sourceUrl)?.let { modulesTrack ->
            return listOf(modulesTrack)
        }
        DioDtoMapper.tryParseRealLessons(json, rawJson, sourceUrl)?.let { realTrack ->
            return listOf(realTrack)
        }
        return if (rawJson.startsWith("[")) {
            val list = json.decodeFromString<List<DioTrackDto>>(rawJson)
            list.mapIndexedNotNull { idx, dto -> DioDtoMapper.mapTrack(dto, idx) }
        } else {
            val envelope = json.decodeFromString<DioTracksEnvelopeDto>(rawJson)
            DioDtoMapper.mapEnvelope(envelope)
        }
    }

    internal fun mapScrapedSnapshotToTrack(snapshot: ScrapedCourseSnapshot): CourseTrack? {
        if (snapshot.scrapedLinks.isEmpty()
            && snapshot.lessonTitles.isEmpty()
            && snapshot.youtubeVideoIds.isEmpty()
            && snapshot.moduleTitles.isEmpty()
        ) {
            return null
        }

        val trackId = "scraped-${snapshot.pageUrl.hashCode()}"
        val moduleId = "$trackId-mod-0"
        val linkCount = snapshot.scrapedLinks.size
        val lessonCount = maxOf(linkCount, snapshot.lessonTitles.size, snapshot.youtubeVideoIds.size)

        val lessons = (0 until lessonCount).map { idx ->
            val link = snapshot.scrapedLinks.getOrNull(idx)
            val title = link?.title?.takeIf { it.isNotBlank() }
                ?: snapshot.lessonTitles.getOrElse(idx) { "Aula extraída ${idx + 1}" }
            val videoId = snapshot.youtubeVideoIds.getOrElse(idx) {
                snapshot.youtubeVideoIds.firstOrNull().orEmpty()
            }
            val lessonUrl = link?.url?.takeIf { it.isNotBlank() } ?: snapshot.pageUrl
            Lesson(
                id = "$moduleId-les-$idx",
                moduleId = moduleId,
                trackId = trackId,
                title = title,
                description = "Conteúdo sincronizado da sua conta DIO.me ($lessonUrl)",
                youtubeVideoId = videoId,
                durationMinutes = 12,
                status = LessonStatus.PENDING,
                order = idx + 1,
                lessonUrl = lessonUrl
            )
        }

        val moduleTitle = snapshot.moduleTitles.firstOrNull() ?: "Conteúdo sincronizado da DIO"
        val firstThumb = snapshot.scrapedLinks.firstOrNull { it.thumbnailUrl.isNotBlank() }?.thumbnailUrl
            ?: snapshot.youtubeVideoIds.firstOrNull()?.let { YouTubeUrlParser.buildThumbnailUrl(it) }
            ?: ""

        return CourseTrack(
            id = trackId,
            title = snapshot.pageTitle.ifBlank { "Minha Conta DIO.me" },
            subtitle = "Sincronizado via DOM autenticado. Toque em qualquer aula para abrir o player.",
            category = "Modo Real · DIO",
            level = "Sua Conta",
            thumbnailUrl = firstThumb,
            accentHex = 0xFF7B61FF,
            modules = listOf(
                CourseModule(
                    id = moduleId,
                    trackId = trackId,
                    title = moduleTitle,
                    subtitle = "${lessons.size} item(ns) detectado(s)",
                    lessons = lessons
                )
            ),
            sourceUrl = snapshot.pageUrl
        )
    }

    private fun buildEndpointUrl(baseUrl: String, endpoint: String): String {
        val trimmedEndpoint = endpoint.trim()
        if (trimmedEndpoint.startsWith("http://") || trimmedEndpoint.startsWith("https://")) {
            return trimmedEndpoint
        }
        val normalizedBase = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return normalizedBase + trimmedEndpoint.removePrefix("/")
    }
}
