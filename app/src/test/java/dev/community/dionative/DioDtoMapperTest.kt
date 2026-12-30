package dev.community.dionative

import dev.community.dionative.data.remote.DioDtoMapper
import dev.community.dionative.data.remote.DioTracksEnvelopeDto
import dev.community.dionative.domain.model.LessonStatus
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DioDtoMapperTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Test
    fun mapsJsonEnvelopeIntoDomainTracksAndExtractsYouTubeIds() {
        val rawJson = """
            {
              "data": [
                {
                  "id": "tr-1",
                  "title": "Formação Linux Fundamentals",
                  "category": "DevOps",
                  "modules": [
                    {
                      "id": "m-1",
                      "title": "Módulo 1",
                      "lessons": [
                        {
                          "id": "l-1",
                          "title": "Shell e Permissões",
                          "video_url": "https://www.youtube.com/embed/sWbUDq4S6Y8?rel=0",
                          "duration_minutes": 20,
                          "completed": true,
                          "materials": [
                            { "title": "Guia Bash", "url": "https://www.gnu.org/software/bash/" }
                          ]
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val envelope = json.decodeFromString<DioTracksEnvelopeDto>(rawJson)
        val tracks = DioDtoMapper.mapEnvelope(envelope)

        assertEquals(1, tracks.size)
        val track = tracks.first()
        assertEquals("tr-1", track.id)
        assertEquals("Formação Linux Fundamentals", track.title)
        assertEquals(100, track.progressPercent)
        assertTrue(track.isCompleted)

        val lesson = track.allLessons.first()
        assertEquals("sWbUDq4S6Y8", lesson.youtubeVideoId)
        assertEquals(LessonStatus.COMPLETED, lesson.status)
        assertEquals(1, lesson.materials.size)
    }

    @Test
    fun parsesRealDioLessonArraySchemaAndDuration() {
        val rawJson = """
            [
              {
                "id": "7b44aa9e-156a-4a05-a702-fb906cc69020",
                "active": true,
                "name": "O que é um sistema operacional",
                "type": "video",
                "slug": "o-que-e-um-sistema-operacional",
                "content": "https://hermes.dio.me/contents/video/1483fd02-d7e1-4d38-9851-c6f59d37d964.mp4",
                "completed": false,
                "youtube_code": "QjLNDmctaog",
                "youtube_url": null,
                "pdf_url": "https://hermes.dio.me/contents/slides/exemplo.pdf",
                "subtitles": [],
                "duration": "07:45"
              },
              {
                "id": "841345d0-ec6e-4b2f-8645-9f06aa769268",
                "active": true,
                "name": "O que é o Linux",
                "type": "video",
                "slug": "o-que-e-o-linux",
                "content": "https://hermes.dio.me/contents/video/f2d29791-34f3-45ec-a74f-82077db4cdaa.mp4",
                "completed": true,
                "youtube_code": "T2t3L97t5C8",
                "youtube_url": null,
                "pdf_url": null,
                "subtitles": [],
                "duration": "14:44"
              }
            ]
        """.trimIndent()

        assertTrue(DioDtoMapper.looksLikeRealLessonsJson(rawJson))

        val track = DioDtoMapper.tryParseRealLessons(
            json = json,
            rawJson = rawJson,
            sourceUrl = "https://web.dio.me/"
        )!!

        assertEquals(2, track.totalLessons)
        assertEquals(50, track.progressPercent)

        val first = track.allLessons[0]
        assertEquals("O que é um sistema operacional", first.title)
        assertEquals("QjLNDmctaog", first.youtubeVideoId)
        assertEquals(
            "https://hermes.dio.me/contents/video/1483fd02-d7e1-4d38-9851-c6f59d37d964.mp4",
            first.videoUrl
        )
        assertEquals(8, first.durationMinutes)
        assertEquals(LessonStatus.PENDING, first.status)
        assertEquals(1, first.materials.size)
        assertEquals("PDF", first.materials.first().type)

        val second = track.allLessons[1]
        assertEquals("T2t3L97t5C8", second.youtubeVideoId)
        assertEquals(15, second.durationMinutes)
        assertEquals(LessonStatus.COMPLETED, second.status)
        assertEquals(1, DioDtoMapper.parseDurationMinutes("00:20"))
        assertEquals(75, DioDtoMapper.parseDurationMinutes("01:14:44"))
    }

    @Test
    fun parsesRealDioModulesArrayFromSmsEndpoint() {
        val url = "https://sms.dio.me/api/tracks/formacao-linux-fundamentals/modules/"
        val rawJson = """
            [
              {"id":"17304519-25e4-4e28-87e6-18ccf116ec53","name":"Introdução ao Linux","path":[],"total_activities":4,"total_activities_completed":1,"code":null},
              {"id":"ffa6aea9-683f-4836-bc14-33f007ae35e0","name":"Trabalhando com Usuários, Arquivos e Diretórios no Linux","path":[],"total_activities":4,"total_activities_completed":0,"code":null}
            ]
        """.trimIndent()

        assertTrue(DioDtoMapper.looksLikeRealModulesJson(rawJson))
        assertEquals("MÓDULOS ✓", DioDtoMapper.classifyApiPayload(rawJson))
        assertEquals("formacao-linux-fundamentals", DioDtoMapper.extractTrackSlugFromUrl(url))

        val track = DioDtoMapper.tryParseRealModules(json, rawJson, url)!!
        assertEquals("dio-track-formacao-linux-fundamentals", track.id)
        assertEquals("Formacao Linux Fundamentals", track.title)
        assertEquals(2, track.modules.size)
        assertEquals(8, track.totalLessons)
        assertEquals(1, track.completedLessons)
        assertEquals(12, track.progressPercent)
        assertEquals("Introdução ao Linux", track.modules.first().title)
        assertEquals(4, track.modules.first().totalCount)
    }

    @Test
    fun parsesRealDioUnfinishedCoursesAndExtractsUserId() {
        val sampleUserId = "00000000-0000-0000-0000-000000000001"
        val url = "https://sms.dio.me/api/users/$sampleUserId/unfinished-courses/"
        val rawJson = """
            [
              {"id":"dd1d2332-4a99-4fd5-a423-a797d69f7aba","name":"Introdução ao Sistema Operacional Linux","slug":"introducao-ao-sistema-operacional-linux","badge":"https://hermes.dio.me/courses/badge/dd1d2332-4a99-4fd5-a423-a797d69f7aba.png"},
              {"id":"5fd6425a-3e48-4799-a14d-8422ef8ffa38","name":"Aplicações Práticas da Inteligência Artificial","slug":"aplicacoes-praticas-da-inteligencia-artificia-poc","badge":"https://hermes.dio.me/courses/badge/5fd6425a-3e48-4799-a14d-8422ef8ffa38.png"}
            ]
        """.trimIndent()

        assertEquals(sampleUserId, DioDtoMapper.extractUserIdFromUrl(url))
        assertTrue(DioDtoMapper.looksLikeRealCoursesJson(rawJson))
        assertEquals("CURSOS ✓", DioDtoMapper.classifyApiPayload(rawJson))

        val courses = DioDtoMapper.tryParseRealCourses(json, rawJson)!!
        assertEquals(2, courses.size)
        assertEquals("Introdução ao Sistema Operacional Linux", courses[0].title)
        assertEquals(
            "https://hermes.dio.me/courses/badge/dd1d2332-4a99-4fd5-a423-a797d69f7aba.png",
            courses[0].thumbnailUrl
        )
        assertEquals("dio-course-introducao-ao-sistema-operacional-linux", courses[0].id)
    }

    @Test
    fun extractsLessonIdFromVerifiedContentsEndpoint() {
        val sampleLessonId = "00000000-0000-0000-0000-000000000002"
        val url = "https://sms.dio.me/api/lessons/$sampleLessonId/contents/"
        val rawJson = """
            [
              {
                "id": "7b44aa9e-156a-4a05-a702-fb906cc69020",
                "active": true,
                "name": "O que é um sistema operacional",
                "type": "video",
                "slug": "o-que-e-um-sistema-operacional",
                "content": "https://hermes.dio.me/contents/video/1483fd02-d7e1-4d38-9851-c6f59d37d964.mp4",
                "completed": false,
                "youtube_code": "QjLNDmctaog",
                "youtube_url": null,
                "pdf_url": null,
                "subtitles": [],
                "duration": "07:45"
              }
            ]
        """.trimIndent()

        assertEquals(sampleLessonId, DioDtoMapper.extractLessonIdFromUrl(url))
        assertEquals("AULAS ✓", DioDtoMapper.classifyApiPayload(rawJson))

        val track = DioDtoMapper.tryParseRealLessons(json, rawJson, url)!!
        assertEquals("dio-lesson-$sampleLessonId", track.id)
        assertEquals(url, track.sourceUrl)
    }

    @Test
    fun detectsAndTemplatizesCompletionEndpoints() {
        val sampleUser = "00000000-0000-0000-0000-000000000001"
        val sampleLesson = "00000000-0000-0000-0000-000000000002"
        val sampleContent = "00000000-0000-0000-0000-000000000003"
        val url = "https://sms.dio.me/api/users/$sampleUser/lessons/$sampleLesson/contents/$sampleContent/complete"

        assertTrue(DioDtoMapper.isLikelyCompletionCall("POST", url))
        assertTrue(DioDtoMapper.isLikelyCompletionCall("PATCH", url))
        assertEquals("CONCLUIR?", DioDtoMapper.classifyApiCall("POST", url, ""))

        val template = DioDtoMapper.templatizeCompletionUrl(url, knownUserId = sampleUser)
        assertEquals(
            "https://sms.dio.me/api/users/{userId}/lessons/{lessonId}/contents/{contentId}/complete",
            template
        )

        val apiStyleUrl = "https://sms.dio.me/api/lessons/$sampleLesson/contents/$sampleContent/complete"
        assertEquals(
            "https://sms.dio.me/api/lessons/{lessonId}/contents/{contentId}/complete",
            DioDtoMapper.templatizeCompletionUrl(apiStyleUrl)
        )
    }
}
