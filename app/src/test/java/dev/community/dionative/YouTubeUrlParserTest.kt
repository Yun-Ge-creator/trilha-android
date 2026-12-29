package dev.community.dionative

import dev.community.dionative.core.util.YouTubeUrlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeUrlParserTest {

    @Test
    fun extractsVideoIdFromEmbedNoCookieWatchAndShortUrls() {
        assertEquals("sWbUDq4S6Y8", YouTubeUrlParser.extractVideoId("sWbUDq4S6Y8"))
        assertEquals(
            "sWbUDq4S6Y8",
            YouTubeUrlParser.extractVideoId("https://www.youtube.com/embed/sWbUDq4S6Y8?rel=0")
        )
        assertEquals(
            "zjkBMFhNj_g",
            YouTubeUrlParser.extractVideoId("https://www.youtube-nocookie.com/embed/zjkBMFhNj_g?start=60")
        )
        assertEquals(
            "F8NKVhkZZWI",
            YouTubeUrlParser.extractVideoId("https://youtu.be/F8NKVhkZZWI?t=45s")
        )
        assertEquals(
            "cDabx3SjuOY",
            YouTubeUrlParser.extractVideoId("https://m.youtube.com/watch?v=cDabx3SjuOY")
        )
    }

    @Test
    fun buildsCanonicalWatchUrlWithTimestamp() {
        assertEquals(
            "https://www.youtube.com/watch?v=sWbUDq4S6Y8&t=120s",
            YouTubeUrlParser.buildWatchUrl("sWbUDq4S6Y8", startSeconds = 120)
        )
        assertEquals(
            "https://www.youtube.com/watch?v=zjkBMFhNj_g&t=60",
            YouTubeUrlParser.buildWatchUrl("https://www.youtube-nocookie.com/embed/zjkBMFhNj_g?start=60")
        )
    }

    @Test
    fun rejectsInvalidOrNonYouTubeUrls() {
        assertNull(YouTubeUrlParser.extractVideoId("https://example.com/watch?v=sWbUDq4S6Y8"))
        assertNull(YouTubeUrlParser.extractVideoId("javascript:alert(1)"))
        assertNull(YouTubeUrlParser.extractVideoId("too-short"))
        assertNull(YouTubeUrlParser.extractVideoId(null))
    }
}
