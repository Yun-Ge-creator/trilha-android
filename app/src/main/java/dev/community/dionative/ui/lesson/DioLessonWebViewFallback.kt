package dev.community.dionative.ui.lesson

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import dev.community.dionative.core.util.UserAgentSanitizer
import dev.community.dionative.data.remote.WebViewJsHooks
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioViolet

/**
 * Authenticated inline DIO lesson player fallback used when a real DIO lesson does not yet
 * have a mapped YouTube video ID (for example, lessons scraped from the dashboard or hosted
 * on non-YouTube players). Automatically runs a MutationObserver to detect any embedded
 * YouTube iframe and surface its videoId to the native player & "Abrir no App do YouTube" CTA.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DioLessonWebViewFallback(
    lessonUrl: String,
    sessionCookies: String,
    onYouTubeDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoading by remember(lessonUrl) { mutableStateOf(true) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        userAgentString = UserAgentSanitizer.sanitize(userAgentString)
                    }

                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)
                    if (sessionCookies.isNotBlank()) {
                        sessionCookies.split(";").forEach { pair ->
                            if (pair.isNotBlank()) cm.setCookie("https://web.dio.me", pair.trim())
                        }
                        cm.flush()
                    }

                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onYouTubeDetected(videoId: String) {
                                if (videoId.isNotBlank()) {
                                    post { onYouTubeDetected(videoId) }
                                }
                            }
                        },
                        "DioLessonBridge"
                    )

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            super.onPageFinished(view, url)
                            isLoading = false
                            view.evaluateJavascript(WebViewJsHooks.LESSON_YT_DETECTOR_SCRIPT, null)
                        }
                    }

                    loadUrl(lessonUrl.ifBlank { "https://web.dio.me/" })
                }
            },
            update = { view ->
                val target = lessonUrl.ifBlank { "https://web.dio.me/" }
                if (view.url != target) {
                    isLoading = true
                    view.loadUrl(target)
                }
            },
            onRelease = { view ->
                view.stopLoading()
                view.removeJavascriptInterface("DioLessonBridge")
                view.destroy()
            }
        )

        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                color = DioViolet,
                trackColor = DioSurface
            )
        }
    }
}
