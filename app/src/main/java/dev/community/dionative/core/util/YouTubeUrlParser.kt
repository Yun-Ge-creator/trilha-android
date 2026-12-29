package dev.community.dionative.core.util

import java.net.URI
import java.util.Locale

/**
 * Parses and validates YouTube URLs (watch, embed, nocookie, shorts, live, youtu.be)
 * and extracts canonical 11-character video IDs.
 */
object YouTubeUrlParser {

    private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    private val EMBED_PATH_REGEX = Regex("^/(?:embed|shorts|live|v)/([A-Za-z0-9_-]{11})(?:/.*)?$")
    private val TIME_PARAM_REGEX = Regex("^[0-9]+(?:[hms0-9]+)?$")

    private val YOUTUBE_HOSTS = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com"
    )

    fun extractVideoId(input: String?): String? {
        if (input.isNullOrBlank()) return null
        val trimmed = input.trim()

        // Allow passing a raw 11-char video ID directly
        if (VIDEO_ID_REGEX.matches(trimmed)) {
            return trimmed
        }

        val uri = parseHttpUri(trimmed) ?: return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (host !in YOUTUBE_HOSTS) return null

        val path = uri.path.orEmpty()
        if (host == "youtu.be") {
            val candidate = path.removePrefix("/").substringBefore("/")
            return candidate.takeIf { VIDEO_ID_REGEX.matches(it) }
        }

        EMBED_PATH_REGEX.matchEntire(path)?.let { match ->
            val candidate = match.groupValues[1]
            return candidate.takeIf { VIDEO_ID_REGEX.matches(it) }
        }

        if (path == "/watch" || path == "/watch/") {
            val vParam = extractQueryParam(uri.rawQuery, "v")
            return vParam?.takeIf { VIDEO_ID_REGEX.matches(it) }
        }

        return null
    }

    fun buildWatchUrl(videoIdOrUrl: String, startSeconds: Int? = null): String? {
        val videoId = extractVideoId(videoIdOrUrl) ?: return null
        val uri = parseHttpUri(videoIdOrUrl.trim())
        val existingStart = uri?.rawQuery?.let { query ->
            extractQueryParam(query, "start") ?: extractQueryParam(query, "t")
        }?.takeIf { TIME_PARAM_REGEX.matches(it) }

        val timeSuffix = when {
            startSeconds != null && startSeconds > 0 -> "&t=${startSeconds}s"
            existingStart != null -> "&t=$existingStart"
            else -> ""
        }
        return "https://www.youtube.com/watch?v=$videoId$timeSuffix"
    }

    fun buildThumbnailUrl(videoId: String): String =
        "https://img.youtube.com/vi/$videoId/hqdefault.jpg"

    private fun parseHttpUri(raw: String): URI? {
        val normalized = if (raw.startsWith("//")) "https:$raw" else raw
        return runCatching {
            val uri = URI(normalized)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            if ((scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()) uri else null
        }.getOrNull()
    }

    private fun extractQueryParam(rawQuery: String?, key: String): String? {
        if (rawQuery.isNullOrBlank()) return null
        return rawQuery.split("&")
            .asSequence()
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null else pair.substring(0, idx) to pair.substring(idx + 1)
            }
            .firstOrNull { it.first == key }
            ?.second
    }
}
