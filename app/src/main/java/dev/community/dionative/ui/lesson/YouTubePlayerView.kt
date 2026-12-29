package dev.community.dionative.ui.lesson

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.FullscreenListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import dev.community.dionative.core.util.YouTubeIntentLauncher
import dev.community.dionative.domain.model.PlaybackSpeedOption
import dev.community.dionative.ui.theme.DioMagenta
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioTextSecondary
import dev.community.dionative.ui.theme.DioViolet

/**
 * Native integrated YouTube player powered by androidyoutubeplayer:core 13.1.0 with:
 * - Proper IFramePlayerOptions(context) Referer/origin support
 * - Explicit MATCH_PARENT layoutParams inside Compose AndroidView
 * - Fullscreen support + automatic landscape rotation
 * - Playback speed controls (1x / 1.25x / 1.5x / 2x)
 * - Error fallback overlay with 1-tap "Abrir no App do YouTube"
 * - FLAG_KEEP_SCREEN_ON while active
 */
@Composable
fun NativeYouTubePlayerSection(
    videoId: String,
    selectedSpeed: PlaybackSpeedOption,
    onSpeedSelected: (PlaybackSpeedOption) -> Unit,
    onCurrentSecondChanged: (Int) -> Unit,
    onFullscreenChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findActivity() }
    val latestVideoId by rememberUpdatedState(videoId)
    val latestSpeed by rememberUpdatedState(selectedSpeed)

    var playerInstance by remember { mutableStateOf<YouTubePlayer?>(null) }
    var loadedVideoId by remember { mutableStateOf<String?>(null) }
    var isPlayerReady by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var fullscreenView by remember { mutableStateOf<View?>(null) }

    // Keep screen awake while the lesson player is active
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.setSystemBarsVisible(true)
        }
    }

    // Load new video ONLY when switching to a different lesson (avoids double-load race on init)
    LaunchedEffect(videoId, playerInstance) {
        val player = playerInstance ?: return@LaunchedEffect
        if (videoId.isNotBlank() && videoId != loadedVideoId) {
            playerError = null
            loadedVideoId = videoId
            player.loadVideo(videoId, 0f)
        }
    }

    // Apply playback speed changes immediately
    LaunchedEffect(selectedSpeed, playerInstance) {
        playerInstance?.setPlaybackRate(selectedSpeed.toPlayerRate())
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (videoId.isBlank()) {
                Text(
                    text = "Vídeo não disponível para esta aula.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DioTextSecondary
                )
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        YouTubePlayerView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            enableAutomaticInitialization = false
                            lifecycleOwner.lifecycle.addObserver(this)

                            addFullscreenListener(object : FullscreenListener {
                                override fun onEnterFullscreen(
                                    view: View,
                                    exitFullscreen: () -> Unit
                                ) {
                                    fullscreenView = view
                                    onFullscreenChanged(true)
                                    activity?.let { act ->
                                        act.requestedOrientation =
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        act.setSystemBarsVisible(false)
                                        val decor = act.window.decorView as? ViewGroup
                                        decor?.addView(
                                            view,
                                            FrameLayout.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                        )
                                    }
                                }

                                override fun onExitFullscreen() {
                                    onFullscreenChanged(false)
                                    activity?.let { act ->
                                        val decor = act.window.decorView as? ViewGroup
                                        fullscreenView?.let { decor?.removeView(it) }
                                        act.requestedOrientation =
                                            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                        act.setSystemBarsVisible(true)
                                    }
                                    fullscreenView = null
                                }
                            })

                            val options = IFramePlayerOptions.Builder(ctx)
                                .controls(1)
                                .fullscreen(1)
                                .rel(0)
                                .build()

                            initialize(
                                object : AbstractYouTubePlayerListener() {
                                    override fun onReady(youTubePlayer: YouTubePlayer) {
                                        isPlayerReady = true
                                        playerError = null
                                        playerInstance = youTubePlayer
                                        val idToLoad = latestVideoId
                                        if (idToLoad.isNotBlank()) {
                                            loadedVideoId = idToLoad
                                            youTubePlayer.loadVideo(idToLoad, 0f)
                                        }
                                        youTubePlayer.setPlaybackRate(latestSpeed.toPlayerRate())
                                    }

                                    override fun onCurrentSecond(
                                        youTubePlayer: YouTubePlayer,
                                        second: Float
                                    ) {
                                        onCurrentSecondChanged(second.toInt())
                                    }

                                    override fun onError(
                                        youTubePlayer: YouTubePlayer,
                                        error: PlayerConstants.PlayerError
                                    ) {
                                        isPlayerReady = true
                                        playerError = when (error) {
                                            PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER ->
                                                "O criador restringiu a reprodução embutida deste vídeo."
                                            PlayerConstants.PlayerError.VIDEO_NOT_FOUND ->
                                                "Vídeo não encontrado ou indisponível no YouTube."
                                            else ->
                                                "Não foi possível reproduzir aqui ($error)."
                                        }
                                    }
                                },
                                true,
                                options
                            )
                        }
                    },
                    onRelease = { view ->
                        lifecycleOwner.lifecycle.removeObserver(view)
                        view.release()
                    }
                )

                if (!isPlayerReady && playerError == null) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        color = DioViolet,
                        strokeWidth = 3.dp
                    )
                }

                if (playerError != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.88f))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = playerError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = DioTextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier.padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { YouTubeIntentLauncher.openVideo(context, videoId) },
                                colors = ButtonDefaults.buttonColors(containerColor = DioMagenta)
                            ) {
                                Text("Abrir no YouTube")
                            }
                            OutlinedButton(
                                onClick = {
                                    playerError = null
                                    loadedVideoId = videoId
                                    playerInstance?.loadVideo(videoId, 0f)
                                }
                            ) {
                                Text("Tentar", color = DioTextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Clean speed selector bar directly below the player
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DioSurface)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Velocidade",
                style = MaterialTheme.typography.labelMedium,
                color = DioTextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PlaybackSpeedOption.entries.forEach { option ->
                    FilterChip(
                        selected = selectedSpeed == option,
                        onClick = { onSpeedSelected(option) },
                        label = {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DioViolet.copy(alpha = 0.28f),
                            selectedLabelColor = DioTextPrimary
                        )
                    )
                }
            }
        }
    }
}

private fun PlaybackSpeedOption.toPlayerRate(): PlayerConstants.PlaybackRate = when (this) {
    PlaybackSpeedOption.X1 -> PlayerConstants.PlaybackRate.RATE_1
    PlaybackSpeedOption.X1_25 -> PlayerConstants.PlaybackRate.RATE_1_25
    PlaybackSpeedOption.X1_5 -> PlayerConstants.PlaybackRate.RATE_1_5
    PlaybackSpeedOption.X2 -> PlayerConstants.PlaybackRate.RATE_2
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun Activity.setSystemBarsVisible(visible: Boolean) {
    val controller = WindowInsetsControllerCompat(window, window.decorView)
    if (visible) {
        controller.show(WindowInsetsCompat.Type.systemBars())
    } else {
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
