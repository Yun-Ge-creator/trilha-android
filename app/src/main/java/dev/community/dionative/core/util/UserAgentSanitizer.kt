package dev.community.dionative.core.util

/**
 * Strips WebView-specific markers ("; wv" and "Version/4.0") from the default WebView
 * User-Agent so Google and GitHub OAuth sign-in flows work without disallowed_useragent errors.
 */
object UserAgentSanitizer {

    private const val FALLBACK_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val WV_REGEX = Regex(";\\s*wv\\b", RegexOption.IGNORE_CASE)
    private val VERSION_REGEX = Regex("\\bVersion/\\d+(?:\\.\\d+)*\\s+")
    private val MULTI_SPACE_REGEX = Regex("\\s{2,}")

    fun sanitize(rawUserAgent: String?): String {
        if (rawUserAgent.isNullOrBlank()) return FALLBACK_MOBILE_UA
        val cleaned = rawUserAgent
            .replace(WV_REGEX, "")
            .replace(VERSION_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        return cleaned.ifEmpty { FALLBACK_MOBILE_UA }
    }
}
