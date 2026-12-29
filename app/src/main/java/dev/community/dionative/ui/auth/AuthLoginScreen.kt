package dev.community.dionative.ui.auth

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.community.dionative.core.util.UserAgentSanitizer
import dev.community.dionative.data.local.SessionStorage
import dev.community.dionative.data.remote.WebViewJsHooks
import dev.community.dionative.ui.theme.DioBackground
import dev.community.dionative.ui.theme.DioEmerald
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioTextSecondary
import dev.community.dionative.ui.theme.DioViolet

/**
 * Dedicated login screen using an isolated WebView pointed exclusively at https://web.dio.me
 * with a clean mobile User-Agent (no "; wv") so Google and GitHub OAuth sign-in work seamlessly.
 * Captures session cookies and any Bearer/JWT tokens into EncryptedSharedPreferences.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AuthLoginScreen(
    sessionStorage: SessionStorage,
    onLoginCompleted: () -> Unit,
    onBack: () -> Unit
) {
    var isLoading by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf("https://web.dio.me/login") }
    var tokenCaptured by remember { mutableStateOf(sessionStorage.currentSession().bearerToken.isNotBlank()) }
    var detectedUser by remember { mutableStateOf(sessionStorage.currentSession().userDisplayName) }

    val captureAndFinish = {
        val cookieManager = CookieManager.getInstance()
        cookieManager.flush()
        val cookies = cookieManager.getCookie("https://web.dio.me").orEmpty()
        if (cookies.isNotBlank() || sessionStorage.currentSession().bearerToken.isNotBlank()) {
            sessionStorage.saveSession(
                cookies = cookies,
                bearerToken = sessionStorage.currentSession().bearerToken,
                userDisplayName = detectedUser.ifBlank { "Estudante DIO" }
            )
            onLoginCompleted()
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DioSurface,
                    titleContentColor = DioTextPrimary,
                    navigationIconContentColor = DioTextPrimary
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
            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = DioViolet,
                    trackColor = DioSurface
                )
            }

            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            javaScriptCanOpenWindowsAutomatically = true
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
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

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                return false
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
                                }
                            }
                        }

                        loadUrl("https://web.dio.me/login")
                    }
                }
            )
        }
    }
}
