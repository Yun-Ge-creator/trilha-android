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
}
