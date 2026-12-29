package dev.community.dionative.data.repository

import dev.community.dionative.core.util.YouTubeUrlParser
import dev.community.dionative.data.local.FavoriteTrackDao
import dev.community.dionative.data.local.FavoriteTrackEntity
import dev.community.dionative.data.local.LessonProgressDao
import dev.community.dionative.data.local.LessonProgressEntity
import dev.community.dionative.domain.model.CourseModule
import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.model.Lesson
import dev.community.dionative.domain.model.LessonMaterial
import dev.community.dionative.domain.model.LessonStatus
import dev.community.dionative.domain.repository.DioRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Demo implementation of DioRepository with realistic DIO-style formations and real public
 * YouTube educational videos so 100% of the UI, navigation, notes, and player can be tested
 * immediately without needing credentials.
 */
class MockDioRepository(
    private val progressDao: LessonProgressDao,
    private val favoriteDao: FavoriteTrackDao
) : DioRepository {

    override fun observeTracks(): Flow<List<CourseTrack>> {
        return combine(
            progressDao.observeAll(),
            favoriteDao.observeFavoriteIds()
        ) { progressList, favoriteIds ->
            val progressMap = progressList.associate { entity ->
                entity.lessonId to (runCatching { LessonStatus.valueOf(entity.statusName) }
                    .getOrDefault(LessonStatus.PENDING))
            }
            val favSet = favoriteIds.toSet()

            seedTracks().map { track ->
                track.copy(
                    isFavorite = track.id in favSet || track.isFavorite && favoriteIds.isEmpty(),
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

    override suspend fun refreshTracks(): Result<Unit> = Result.success(Unit)

    override suspend fun updateLessonStatus(
        trackId: String,
        lessonId: String,
        status: LessonStatus
    ) {
        progressDao.upsert(
            LessonProgressEntity(
                lessonId = lessonId,
                trackId = trackId,
                statusName = status.name,
                updatedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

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

    companion object {
        fun seedTracks(): List<CourseTrack> = listOf(
            CourseTrack(
                id = "track-linux-fundamentals",
                title = "Formação Linux Fundamentals",
                subtitle = "Domine o terminal, sistema de arquivos, permissões, processos e shell script para ambientes cloud e DevOps.",
                category = "Infra & DevOps",
                level = "Básico ao Intermediário",
                thumbnailUrl = YouTubeUrlParser.buildThumbnailUrl("sWbUDq4S6Y8"),
                accentHex = 0xFFE4105D,
                isFavorite = true,
                sourceUrl = "https://web.dio.me/track/formacao-linux-fundamentals",
                modules = listOf(
                    CourseModule(
                        id = "linux-mod-1",
                        trackId = "track-linux-fundamentals",
                        title = "Módulo 1 · Primeiros Passos com Linux",
                        subtitle = "Arquitetura do kernel, distribuições e navegação essencial no terminal",
                        lessons = listOf(
                            Lesson(
                                id = "linux-1-1",
                                moduleId = "linux-mod-1",
                                trackId = "track-linux-fundamentals",
                                title = "Introdução ao Linux e Linha de Comando",
                                description = "Entenda como o kernel Linux funciona, a hierarquia FHS (/, /etc, /var, /home) e os comandos essenciais para navegar no terminal.",
                                youtubeVideoId = "sWbUDq4S6Y8",
                                durationMinutes = 18,
                                status = LessonStatus.COMPLETED,
                                materials = listOf(
                                    LessonMaterial(
                                        id = "mat-l1",
                                        title = "Guia de referência rápida do Bash (GNU)",
                                        url = "https://www.gnu.org/software/bash/manual/",
                                        type = "Documentação"
                                    ),
                                    LessonMaterial(
                                        id = "mat-l2",
                                        title = "Filesystem Hierarchy Standard (FHS)",
                                        url = "https://refspecs.linuxfoundation.org/FHS_3.0/fhs/index.html",
                                        type = "Artigo"
                                    )
                                ),
                                order = 1
                            ),
                            Lesson(
                                id = "linux-1-2",
                                moduleId = "linux-mod-1",
                                trackId = "track-linux-fundamentals",
                                title = "Gerenciamento de Usuários, Grupos e Permissões",
                                description = "Aprenda a usar chmod, chown, sudoers e boas práticas de segurança multiusuário em servidores Linux.",
                                youtubeVideoId = "IVquJh3DXUA",
                                durationMinutes = 22,
                                status = LessonStatus.IN_PROGRESS,
                                materials = listOf(
                                    LessonMaterial(
                                        id = "mat-l3",
                                        title = "Manual chmod (Linux man7)",
                                        url = "https://man7.org/linux/man-pages/man1/chmod.1.html",
                                        type = "Man Page"
                                    )
                                ),
                                order = 2
                            )
                        )
                    ),
                    CourseModule(
                        id = "linux-mod-2",
                        trackId = "track-linux-fundamentals",
                        title = "Módulo 2 · Processos, Redes e Automação",
                        subtitle = "Monitoramento de serviços com systemd, SSH e scripts de automação",
                        lessons = listOf(
                            Lesson(
                                id = "linux-2-1",
                                moduleId = "linux-mod-2",
                                trackId = "track-linux-fundamentals",
                                title = "Shell Scripting e Automação de Rotinas",
                                description = "Crie scripts Bash reutilizáveis para backup, provisionamento de servidores e monitoramento automatizado.",
                                youtubeVideoId = "tK9Oc6AEnR4",
                                durationMinutes = 25,
                                status = LessonStatus.PENDING,
                                materials = listOf(
                                    LessonMaterial(
                                        id = "mat-l4",
                                        title = "ShellCheck — Validador de scripts Bash",
                                        url = "https://www.shellcheck.net/",
                                        type = "Ferramenta"
                                    )
                                ),
                                order = 3
                            ),
                            Lesson(
                                id = "linux-2-2",
                                moduleId = "linux-mod-2",
                                trackId = "track-linux-fundamentals",
                                title = "Redes, SSH e Firewall em Produção",
                                description = "Configure chaves SSH, diagnóstico com ss/curl/dig e regras essenciais de firewall para proteger servidores.",
                                youtubeVideoId = "qiQR5rTSshw",
                                durationMinutes = 19,
                                status = LessonStatus.PENDING,
                                order = 4
                            )
                        )
                    )
                )
            ),
            CourseTrack(
                id = "track-ai-agents",
                title = "Formação Agentes de IA & LLMs",
                subtitle = "Construa agentes autônomos com raciocínio em etapas, function calling, RAG e avaliação contínua em produção.",
                category = "Inteligência Artificial",
                level = "Intermediário ao Avançado",
                thumbnailUrl = YouTubeUrlParser.buildThumbnailUrl("zjkBMFhNj_g"),
                accentHex = 0xFF7B61FF,
                isFavorite = true,
                sourceUrl = "https://web.dio.me/track/formacao-agentes-de-ia",
                modules = listOf(
                    CourseModule(
                        id = "ai-mod-1",
                        trackId = "track-ai-agents",
                        title = "Módulo 1 · Fundamentos de LLMs e Prompt Engineering",
                        subtitle = "Como modelos de linguagem funcionam e técnicas estruturadas de prompting",
                        lessons = listOf(
                            Lesson(
                                id = "ai-1-1",
                                moduleId = "ai-mod-1",
                                trackId = "track-ai-agents",
                                title = "Introdução a Large Language Models (LLMs)",
                                description = "Entenda tokenização, janela de contexto, temperatura, embeddings e o papel de modelos fundacionais em arquiteturas agênticas.",
                                youtubeVideoId = "zjkBMFhNj_g",
                                durationMinutes = 28,
                                status = LessonStatus.COMPLETED,
                                materials = listOf(
                                    LessonMaterial(
                                        id = "mat-ai1",
                                        title = "Documentação Gemini API — Function Calling",
                                        url = "https://ai.google.dev/gemini-api/docs/function-calling",
                                        type = "Documentação"
                                    )
                                ),
                                order = 1
                            ),
                            Lesson(
                                id = "ai-1-2",
                                moduleId = "ai-mod-1",
                                trackId = "track-ai-agents",
                                title = "Arquitetura de Agentes: ReAct, Tools e Memória",
                                description = "Projete loops de raciocínio + ação com ferramentas tipadas, validação de saída estruturada e memória de curto/longo prazo.",
                                youtubeVideoId = "F8NKVhkZZWI",
                                durationMinutes = 24,
                                status = LessonStatus.PENDING,
                                materials = listOf(
                                    LessonMaterial(
                                        id = "mat-ai2",
                                        title = "Paper ReAct: Synergizing Reasoning and Acting",
                                        url = "https://arxiv.org/abs/2210.03629",
                                        type = "Paper"
                                    )
                                ),
                                order = 2
                            )
                        )
                    ),
                    CourseModule(
                        id = "ai-mod-2",
                        trackId = "track-ai-agents",
                        title = "Módulo 2 · RAG, Vetores e Orquestração",
                        subtitle = "Busca semântica, grounding e mitigação de alucinações",
                        lessons = listOf(
                            Lesson(
                                id = "ai-2-1",
                                moduleId = "ai-mod-2",
                                trackId = "track-ai-agents",
                                title = "RAG na Prática com Embeddings e Busca Híbrida",
                                description = "Implemente pipelines de chunking, indexação vetorial, reranking e citações verificáveis para respostas confiáveis.",
                                youtubeVideoId = "T-D1OfcDW1M",
                                durationMinutes = 21,
                                status = LessonStatus.PENDING,
                                order = 3
                            )
                        )
                    )
                )
            ),
            CourseTrack(
                id = "track-android-compose",
                title = "Formação Android com Kotlin & Jetpack Compose",
                subtitle = "Crie aplicativos modernos com Material 3, Clean Architecture, Coroutines, Flow e persistência offline com Room.",
                category = "Mobile Android",
                level = "Intermediário",
                thumbnailUrl = YouTubeUrlParser.buildThumbnailUrl("cDabx3SjuOY"),
                accentHex = 0xFF00C2A8,
                isFavorite = false,
                sourceUrl = "https://web.dio.me/track/formacao-android-developer",
                modules = listOf(
                    CourseModule(
                        id = "and-mod-1",
                        trackId = "track-android-compose",
                        title = "Módulo 1 · UI Declarativa com Jetpack Compose",
                        subtitle = "Estado unidirecional, recomposição eficiente e Material 3",
                        lessons = listOf(
                            Lesson(
                                id = "and-1-1",
                                moduleId = "and-mod-1",
                                trackId = "track-android-compose",
                                title = "Pensando em Compose e Gerenciamento de Estado",
                                description = "Domine State Hoisting, remember, StateFlow e boas práticas para interfaces fluidas a 60/120fps.",
                                youtubeVideoId = "cDabx3SjuOY",
                                durationMinutes = 16,
                                status = LessonStatus.COMPLETED,
                                materials = listOf(
                                    LessonMaterial(
                                        id = "mat-and1",
                                        title = "Android Developers — Jetpack Compose Docs",
                                        url = "https://developer.android.com/compose",
                                        type = "Documentação"
                                    )
                                ),
                                order = 1
                            ),
                            Lesson(
                                id = "and-1-2",
                                moduleId = "and-mod-1",
                                trackId = "track-android-compose",
                                title = "Arquitetura MVVM, Room e Offline-First",
                                description = "Estruture repositórios desacoplados combinando banco SQLite via Room com chamadas HTTP via Retrofit e OkHttp.",
                                youtubeVideoId = "BBWyXo-3JGQ",
                                durationMinutes = 20,
                                status = LessonStatus.COMPLETED,
                                order = 2
                            )
                        )
                    )
                )
            )
        )
    }
}
