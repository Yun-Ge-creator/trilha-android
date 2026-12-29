package dev.community.dionative

import dev.community.dionative.core.util.UserAgentSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserAgentSanitizerTest {

    @Test
    fun stripsWvAndVersionMarkersForOAuthCompatibility() {
        val raw = "Mozilla/5.0 (Linux; Android 14; Pixel 8 Build/UQ1A; wv) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/128.0.0.0 Mobile Safari/537.36"

        val cleaned = UserAgentSanitizer.sanitize(raw)

        assertFalse(cleaned.contains("; wv"))
        assertFalse(cleaned.contains("Version/4.0"))
        assertEquals(
            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Build/UQ1A) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36",
            cleaned
        )
    }

    @Test
    fun fallsBackToCleanMobileUaWhenBlank() {
        val fallback = UserAgentSanitizer.sanitize("   ")
        assertTrue(fallback.contains("Chrome/"))
        assertFalse(fallback.contains("wv"))
    }
}
