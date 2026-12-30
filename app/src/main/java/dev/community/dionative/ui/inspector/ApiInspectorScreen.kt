package dev.community.dionative.ui.inspector

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.community.dionative.core.util.UserAgentSanitizer
import dev.community.dionative.data.local.PreferencesStorage
import dev.community.dionative.data.local.SessionStorage
import dev.community.dionative.data.remote.ApiInspectorBus
import dev.community.dionative.data.remote.HeadlessDomScraper
import dev.community.dionative.data.remote.WebViewJsHooks
import dev.community.dionative.data.repository.RemoteDioRepository
import dev.community.dionative.domain.model.CapturedApiCall
import dev.community.dionative.ui.theme.DioAmber
import dev.community.dionative.ui.theme.DioBackground
import dev.community.dionative.ui.theme.DioBorder
import dev.community.dionative.ui.theme.DioEmerald
import dev.community.dionative.ui.theme.DioMagenta
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioSurfaceVariant
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioTextSecondary
import dev.community.dionative.ui.theme.DioViolet
import kotlinx.coroutines.launch

/**
 * Hidden Diagnostics / API Inspector screen accessible from Settings.
 * Opens the authenticated DIO page with JS hooks on window.fetch and XMLHttpRequest,
 * listing live API URLs and JSON payloads with one-tap "Copiar JSON" and "Usar Endpoint",
 * plus an on-demand DOM Scraper button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ApiInspectorScreen(
    apiInspectorBus: ApiInspectorBus,
    sessionStorage: SessionStorage,
    preferencesStorage: PreferencesStorage,
    headlessDomScraper: HeadlessDomScraper,
    remoteDioRepository: RemoteDioRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val capturedCalls by apiInspectorBus.capturedCalls.collectAsState()
    val lastSnapshot by apiInspectorBus.lastScrapedSnapshot.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Scaffold(
        containerColor = DioBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Diagnóstico / Inspetor de API", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${capturedCalls.size} requisição(ões) JSON capturada(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = DioTextSecondary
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
                        webViewRef?.evaluateJavascript(WebViewJsHooks.DOM_SCRAPER_SCRIPT) { raw ->
                            val parsed = headlessDomScraper.parseScrapeJson(raw)
                            if (parsed != null) {
                                apiInspectorBus.recordScrapedSnapshot(parsed)
                                remoteDioRepository.ingestScrapedSnapshot(parsed)
                                Toast.makeText(
                                    context,
                                    "DOM extraído: ${parsed.lessonTitles.size} aulas, ${parsed.youtubeVideoIds.size} vídeos YT",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Nenhum dado extraído desta página ainda.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = "Extrair DOM atual",
                            tint = DioEmerald
                        )
                    }
                    IconButton(onClick = { apiInspectorBus.clear() }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Limpar logs",
                            tint = DioMagenta
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DioSurface,
                    titleContentColor = DioTextPrimary,
                    navigationIconContentColor = DioTextPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = DioSurface,
                contentColor = DioViolet
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Navegar DIO (Hook)") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("APIs (${capturedCalls.size})") }
                )
            }

            // Keep WebView alive while switching tabs so fetch/XHR hooks keep capturing
            AndroidView(
                modifier = if (selectedTab == 0) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                },
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        layoutParams = android.view.ViewGroup.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportMultipleWindows(false)
                            userAgentString = UserAgentSanitizer.sanitize(userAgentString)
                        }
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                        val cookies = sessionStorage.currentSession().cookies
                        if (cookies.isNotBlank()) {
                            cookies.split(";").forEach { pair ->
                                if (pair.isNotBlank()) cm.setCookie("https://web.dio.me", pair.trim())
                            }
                            cm.flush()
                        }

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
                                    apiInspectorBus.recordApiCall(
                                        method = method,
                                        url = url,
                                        statusCode = status,
                                        responseBody = body,
                                        source = source
                                    )
                                    val ingested = remoteDioRepository.ingestRawApiJson(body, url)
                                    if (ingested != null) {
                                        val kind = dev.community.dionative.data.remote.DioDtoMapper.classifyApiPayload(body)
                                        val msg = when (kind) {
                                            "CURSOS ✓" -> "Sincronizado: cursos em andamento atualizados!"
                                            "MÓDULOS ✓" -> "Sincronizado: ${ingested.modules.size} módulos de \"${ingested.title}\"!"
                                            else -> "Sincronizado: ${ingested.allLessons.size} aula(s) real(is) capturada(s)!"
                                        }
                                        post {
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            },
                            "DioInspectorBridge"
                        )

                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView, url: String) {
                                super.onPageFinished(view, url)
                                view.evaluateJavascript(WebViewJsHooks.API_INSPECTOR_HOOK_SCRIPT, null)
                                view.evaluateJavascript(WebViewJsHooks.AUTH_TOKEN_CAPTURE_SCRIPT, null)
                                if (url.contains("dio.me")) {
                                    view.postDelayed({
                                        view.evaluateJavascript(WebViewJsHooks.DOM_SCRAPER_SCRIPT) { raw ->
                                            val parsed = headlessDomScraper.parseScrapeJson(raw)
                                            if (parsed != null) {
                                                apiInspectorBus.recordScrapedSnapshot(parsed)
                                                remoteDioRepository.ingestScrapedSnapshot(parsed)
                                            }
                                        }
                                    }, 2500L)
                                }
                            }
                        }

                        loadUrl("https://web.dio.me/")
                    }
                }
            )

            if (selectedTab == 1) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (lastSnapshot != null) {
                        item {
                            val snap = lastSnapshot!!
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(DioSurface)
                                    .border(1.dp, DioEmerald.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Última extração DOM (Fallback)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = DioEmerald
                                )
                                Text(
                                    text = "${snap.pageTitle} · ${snap.moduleTitles.size} módulos · ${snap.lessonTitles.size} aulas · ${snap.youtubeVideoIds.size} vídeos YT",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DioTextPrimary
                                )
                            }
                        }
                    }

                    if (capturedCalls.isEmpty()) {
                        item {
                            Text(
                                text = "Navegue pela aba \"Navegar DIO (Hook)\" (abra seu Dashboard, Trilhas ou uma Aula). Todas as chamadas fetch/XHR que retornarem JSON aparecerão aqui automaticamente.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DioTextSecondary,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    } else {
                        items(capturedCalls, key = { it.id }) { call ->
                            ApiCallCard(
                                call = call,
                                onCopyJson = {
                                    val formatted = buildString {
                                        appendLine("URL: ${call.url}")
                                        appendLine("METHOD: ${call.method}")
                                        appendLine("STATUS: ${call.statusCode}")
                                        appendLine()
                                        append(call.responseBody)
                                    }
                                    copyToClipboard(context, "DIO API URL + JSON", formatted)
                                    Toast.makeText(context, "URL + JSON copiados!", Toast.LENGTH_SHORT).show()
                                },
                                onMapAsTracksEndpoint = {
                                    scope.launch {
                                        val isWriteCall = call.method.uppercase() in setOf("POST", "PUT", "PATCH")
                                        if (isWriteCall) {
                                            val template = dev.community.dionative.data.remote.DioDtoMapper
                                                .templatizeCompletionUrl(
                                                    url = call.url,
                                                    knownUserId = sessionStorage.currentSession().userId
                                                )
                                            preferencesStorage.setCustomCompleteEndpointConfig(
                                                method = call.method,
                                                endpointTemplate = template
                                            )
                                            Toast.makeText(
                                                context,
                                                "Conclusão configurada: ${call.method} $template",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else {
                                            preferencesStorage.setCustomEndpointConfig(
                                                baseUrl = "https://web.dio.me/",
                                                tracksEndpoint = call.url
                                            )
                                            Toast.makeText(
                                                context,
                                                "Endpoint salvo no RemoteDioRepository!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApiCallCard(
    call: CapturedApiCall,
    onCopyJson: () -> Unit,
    onMapAsTracksEndpoint: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val statusColor = when (call.statusCode) {
        in 200..299 -> DioEmerald
        in 400..599 -> DioMagenta
        else -> DioAmber
    }

    val isWriteCall = call.method.uppercase() in setOf("POST", "PUT", "PATCH")
    val mappedBadge = remember(call.method, call.url, call.responseBody) {
        dev.community.dionative.data.remote.DioDtoMapper.classifyApiCall(
            method = call.method,
            url = call.url,
            rawJson = call.responseBody
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DioSurface)
            .border(
                1.dp,
                when {
                    mappedBadge == "CONCLUIR?" -> DioAmber.copy(alpha = 0.6f)
                    mappedBadge != null -> DioEmerald.copy(alpha = 0.55f)
                    else -> DioBorder
                },
                RoundedCornerShape(14.dp)
            )
            .clickable { expanded = !expanded }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${call.method} · ${call.statusCode} · ${call.source.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor
                )
                if (mappedBadge != null) {
                    Text(
                        text = mappedBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (mappedBadge == "CONCLUIR?") DioAmber else DioEmerald
                    )
                }
            }
            Text(
                text = if (expanded) "Ocultar payload" else "Ver payload",
                style = MaterialTheme.typography.labelSmall,
                color = DioViolet
            )
        }

        Text(
            text = call.url,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = DioTextPrimary,
            maxLines = if (expanded) 5 else 2,
            overflow = TextOverflow.Ellipsis
        )

        if (expanded) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = call.responseBody.take(1500),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = DioTextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DioSurfaceVariant)
                    .padding(10.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onCopyJson,
                colors = ButtonDefaults.buttonColors(containerColor = DioViolet),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text("Copiar URL + JSON", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onMapAsTracksEndpoint,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text(
                    text = if (isWriteCall) "Usar p/ Concluir" else "Usar Endpoint",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
