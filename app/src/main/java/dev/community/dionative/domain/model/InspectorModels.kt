package dev.community.dionative.domain.model

data class CapturedApiCall(
    val id: Long,
    val timestampEpochMs: Long,
    val method: String,
    val url: String,
    val statusCode: Int,
    val responseBody: String,
    val source: String // "fetch" or "xhr"
)

data class ScrapedLinkItem(
    val title: String,
    val url: String,
    val thumbnailUrl: String = ""
)

data class ScrapedCourseSnapshot(
    val pageUrl: String,
    val pageTitle: String,
    val moduleTitles: List<String>,
    val lessonTitles: List<String>,
    val scrapedLinks: List<ScrapedLinkItem> = emptyList(),
    val youtubeVideoIds: List<String>,
    val capturedAtEpochMs: Long
)
