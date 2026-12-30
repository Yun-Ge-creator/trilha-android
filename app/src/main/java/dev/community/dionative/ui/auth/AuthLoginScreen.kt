package dev.community.dionative.ui.auth

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.community.dionative.core.util.UserAgentSanitizer
import dev.community.dionative.data.local.SessionStorage
import dev.community.dionative.data.remote.WebViewJsHooks
import dev.community.dionative.ui.theme.DioBackground
import dev.community.dionative.ui.theme.DioEmerald
import dev.community.dionative.ui.theme.DioMagenta
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioTextSecondary
import dev.community.dionative.ui.theme.DioViolet

private const val DIO_ENTRY_URL = "https://web.dio.me/"

/**
 * Dedicated login screen using an isolated WebView pointed at https://web.dio.me/
 * with a clean mobile User-Agent (no "; wv") so Google and GitHub OAuth sign-in work seamlessly.
 * Captures session cookies and any Bearer/JWT tokens into EncryptedSharedPreferences.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AuthLoginScreen(
    sessionStorage: SessionStorage,
    onLoginCompleted: (rawScrapeJson: String?) -> Unit,
    onBack: () -> Unit,
    onApiCaptured: ((method: String, url: String, status: Int, body: String, source: String) -> Unit)? = null
) {
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var currentUrl by remember { mutableStateOf(DIO_ENTRY_URL) }
    var tokenCaptured by remember { mutableStateOf(sessionStorage.currentSession().bearerToken.isNotBlank()) }
    var detectedUser by remember { mutableStateOf(sessionStorage.currentSession().userDisplayName) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler(enabled = webViewRef?.canGoBack() == true) {
        webViewRef?.goBack()
    }

    val captureAndFinish = {
        val cookieManager = CookieManager.getInstance()
        cookieManager.flush()
        val cookies = listOf(
            cookieManager.getCookie("https://web.dio.me").orEmpty(),
            cookieManager.getCookie("https://sms.dio.me").orEmpty()
        )
            .flatMap { it.split(";") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("; ")
        if (cookies.isNotBlank() || sessionStorage.currentSession().bearerToken.isNotBlank()) {
            sessionStorage.saveSession(
                cookies = cookies,
                bearerToken = sessionStorage.currentSession().bearerToken,
                userDisplayName = detectedUser.ifBlank { "Estudante DIO" }
            )
            val wv = webViewRef
            if (wv != null && currentUrl.contains("dio.me")) {
                wv.evaluateJavascript(WebViewJsHooks.DOM_SCRAPER_SCRIPT) { rawJson ->
                    onLoginCompleted(rawJson)
                }
            } else {
                onLoginCompleted(null)
            }
        }
    }

    Scaffold(
        containerColor = DioBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Login Oficial DIO.me", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (tokenCaptured) "Sessão/Token detectado!" else "Login direto na DIO · OAuth Google/GitHub",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (tokenCaptured) DioEmerald else DioTextSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        errorMessage = null
                        webViewRef?.let { wv ->
                            if (wv.url.isNullOrBlank()) {
                                wv.loadUrl(DIO_ENTRY_URL)
                            } else {
                                wv.reload()
                            }
                        }
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Recarregar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DioSurface,
                    titleContentColor = DioTextPrimary,
                    navigationIconContentColor = DioTextPrimary,
                    actionIconContentColor = DioTextPrimary
                )
            )
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DioSurface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Concluiu o login na página?",
                        style = MaterialTheme.typography.labelLarge,
                        color = DioTextPrimary
                    )
                    Text(
                        text = currentUrl.take(46),
                        style = MaterialTheme.typography.bodySmall,
                        color = DioTextSecondary,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = captureAndFinish,
                    colors = ButtonDefaults.buttonColors(containerColor = DioViolet)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text("Salvar Sessão")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isLoading && loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = DioViolet,
                    trackColor = DioSurface
                )
            } else if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = DioViolet,
                    trackColor = DioSurface
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DioSurface)
                        .border(1.dp, DioMagenta.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = DioTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            errorMessage = null
                            webViewRef?.loadUrl(DIO_ENTRY_URL)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DioMagenta)
                    ) {
                        Text("Tentar")
                    }
                }
            }

            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(android.graphics.Color.parseColor("#0D0F14"))

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            javaScriptCanOpenWindowsAutomatically = true
                            setSupportMultipleWindows(false)
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            cacheMode = WebSettings.LOAD_DEFAULT
                            userAgentString = UserAgentSanitizer.sanitize(userAgentString)
                        }

                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)

                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onTokenCaptured(token: String) {
                                    sessionStorage.updateBearerToken(token)
                                    tokenCaptured = true
                                }

                                @JavascriptInterface
                                fun onUserDetected(name: String) {
                                    if (name.isNotBlank()) {
                                        detectedUser = name
                                    }
                                }
                            },
                            "DioSessionBridge"
                        )

                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onApiResponse(
                                    method: String,
                                    url: String,
                                    status: Int,
                                    body: String,
                                    source: String
                                ) {
                                    onApiCaptured?.invoke(method, url, status, body, source)
                                }
                            },
                            "DioInspectorBridge"
                        )

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                                if (newProgress >= 95) {
                                    isLoading = false
                                }
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url?.toString().orEmpty()
                                if (target.startsWith("http://") || target.startsWith("https://")) {
                                    return false
                                }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                isLoading = true
                                errorMessage = null
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                }
                            }

                            override fun onPageCommitVisible(view: WebView?, url: String?) {
                                super.onPageCommitVisible(view, url)
                                isLoading = false
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                }
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                super.onPageFinished(view, url)
                                isLoading = false
                                currentUrl = url
                                cm.flush()
                                val cookies = cm.getCookie("https://web.dio.me").orEmpty()
                                if (cookies.isNotBlank() && url.contains("web.dio.me/home")) {
                                    sessionStorage.saveSession(
                                        cookies = cookies,
                                        bearerToken = sessionStorage.currentSession().bearerToken,
                                        userDisplayName = detectedUser.ifBlank { "Estudante DIO" }
                                    )
                                }
                                if (url.contains("dio.me")) {
                                    view.evaluateJavascript(WebViewJsHooks.AUTH_TOKEN_CAPTURE_SCRIPT, null)
                                    view.evaluateJavascript(WebViewJsHooks.API_INSPECTOR_HOOK_SCRIPT, null)
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    errorMessage = "Não foi possível carregar (${error?.description ?: "erro de rede"})."
                                }
                            }
                        }

                        loadUrl(DIO_ENTRY_URL)
                    }
                },
                onRelease = { view ->
                    view.stopLoading()
                    view.removeJavascriptInterface("DioSessionBridge")
                    view.removeJavascriptInterface("DioInspectorBridge")
                    view.destroy()
                    webViewRef = null
                }
            )
        }
    }
}
