package dev.community.dionative.data.remote

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import dev.community.dionative.core.util.UserAgentSanitizer
import dev.community.dionative.data.local.SessionStorage
import dev.community.dionative.domain.model.ScrapedCourseSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.coroutines.resume

/**
 * Intelligent fallback scraper that loads an authenticated DIO page inside an offscreen
 * WebView using the saved session cookies, waits for SPA rendering, and extracts module
 * titles, lesson titles, and YouTube iframe IDs directly from the live DOM.
 */
class HeadlessDomScraper(
    private val context: Context,
    private val sessionStorage: SessionStorage,
    private val apiInspectorBus: ApiInspectorBus,
    private val json: Json
) {

    @Serializable
    private data class RawScrapedLink(
        val title: String = "",
        val url: String = "",
        val thumbnailUrl: String = ""
    )

    @Serializable
    private data class RawScrapePayload(
        val pageUrl: String = "",
        val pageTitle: String = "",
        val moduleTitles: List<String> = emptyList(),
        val lessonTitles: List<String> = emptyList(),
        val scrapedLinks: List<RawScrapedLink> = emptyList(),
        val youtubeVideoIds: List<String> = emptyList()
    )

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun scrapeUrl(targetUrl: String = "https://web.dio.me/"): ScrapedCourseSnapshot? {
        return withContext(Dispatchers.Main) {
            withTimeoutOrNull(SCRAPE_TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    val webView = WebView(context.applicationContext)
                    val handler = Handler(Looper.getMainLooper())
                    var finished = false

                    fun cleanupAndResume(snapshot: ScrapedCourseSnapshot?) {
                        if (finished) return
                        finished = true
                        handler.removeCallbacksAndMessages(null)
                        webView.stopLoading()
                        webView.destroy()
                        if (cont.isActive) {
                            cont.resume(snapshot)
                        }
                    }

                    cont.invokeOnCancellation {
                        handler.post {
                            if (!finished) {
                                finished = true
                                webView.stopLoading()
                                webView.destroy()
                            }
                        }
                    }

                    webView.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        userAgentString = UserAgentSanitizer.sanitize(userAgentString)
                    }

                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    cookieManager.setAcceptThirdPartyCookies(webView, true)

                    val storedCookies = sessionStorage.currentSession().cookies
                    if (storedCookies.isNotBlank()) {
                        storedCookies.split(";").forEach { cookiePair ->
                            val trimmed = cookiePair.trim()
                            if (trimmed.isNotBlank()) {
                                cookieManager.setCookie("https://web.dio.me", trimmed)
                            }
                        }
                        cookieManager.flush()
                    }

                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            super.onPageFinished(view, url)
                            // Wait briefly for SPA hydration before reading the DOM
                            handler.postDelayed({
                                if (finished) return@postDelayed
                                view.evaluateJavascript(WebViewJsHooks.DOM_SCRAPER_SCRIPT) { rawResult ->
                                    val snapshot = parseScrapeJson(rawResult)
                                    if (snapshot != null) {
                                        apiInspectorBus.recordScrapedSnapshot(snapshot)
                                    }
                                    cleanupAndResume(snapshot)
                                }
                            }, SPA_SETTLE_DELAY_MS)
                        }
                    }

                    webView.loadUrl(targetUrl)
                }
            }
        }
    }

    internal fun parseScrapeJson(rawEvaluateResult: String?): ScrapedCourseSnapshot? {
        if (rawEvaluateResult.isNullOrBlank() || rawEvaluateResult == "null") return null
        return runCatching {
            // evaluateJavascript returns a JSON-encoded string literal; unwrap once first
            val unwrapped = json.decodeFromString<String>(rawEvaluateResult)
            val payload = json.decodeFromString<RawScrapePayload>(unwrapped)
            ScrapedCourseSnapshot(
                pageUrl = payload.pageUrl,
                pageTitle = payload.pageTitle,
                moduleTitles = payload.moduleTitles,
                lessonTitles = payload.lessonTitles,
                scrapedLinks = payload.scrapedLinks.map {
                    dev.community.dionative.domain.model.ScrapedLinkItem(
                        title = it.title,
                        url = it.url,
                        thumbnailUrl = it.thumbnailUrl
                    )
                },
                youtubeVideoIds = payload.youtubeVideoIds,
                capturedAtEpochMs = System.currentTimeMillis()
            )
        }.getOrNull()
    }

    companion object {
        private const val SCRAPE_TIMEOUT_MS = 18_000L
        private const val SPA_SETTLE_DELAY_MS = 4_000L
    }
}
