package dev.community.dionative.ui.lesson

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.community.dionative.core.util.YouTubeIntentLauncher
import dev.community.dionative.ui.theme.DioMagenta
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioViolet

/**
 * Zero-dependency native Android MP4 player for direct DIO video streams
 * (e.g. https://hermes.dio.me/contents/video/<uuid>.mp4).
 */
@Composable
fun DirectMp4PlayerSection(
    videoUrl: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findOwnerActivity() }

    var isBuffering by remember(videoUrl) { mutableStateOf(true) }
    var errorMessage by remember(videoUrl) { mutableStateOf<String?>(null) }

    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                VideoView(ctx).apply {
                    val videoView = this
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    val controller = MediaController(ctx).apply {
                        setAnchorView(videoView)
                    }
                    setMediaController(controller)
                    setOnPreparedListener { mp ->
                        isBuffering = false
                        errorMessage = null
                        mp.isLooping = false
                        start()
                    }
                    setOnErrorListener { _, what, extra ->
                        isBuffering = false
                        errorMessage = "Não foi possível reproduzir o MP4 ($what/$extra)."
                        true
                    }
                    setVideoURI(Uri.parse(videoUrl))
                    requestFocus()
                }
            },
            update = { view ->
                val currentTag = view.tag as? String
                if (currentTag != videoUrl) {
                    view.tag = videoUrl
                    isBuffering = true
                    errorMessage = null
                    view.setVideoURI(Uri.parse(videoUrl))
                }
            },
            onRelease = { view ->
                view.stopPlayback()
            }
        )

        if (isBuffering && errorMessage == null) {
            CircularProgressIndicator(
                modifier = Modifier.size(32.dp),
                color = DioViolet,
                strokeWidth = 3.dp
            )
        }

        if (errorMessage != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = DioTextPrimary,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = { YouTubeIntentLauncher.openExternalUrl(context, videoUrl) },
                    modifier = Modifier.padding(top = 12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DioMagenta)
                ) {
                    Text("Abrir MP4 Externo")
                }
            }
        }
    }
}

private fun Context.findOwnerActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
