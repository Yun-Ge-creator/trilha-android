package dev.community.dionative.core.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Launches YouTube videos in the official YouTube Android app (for PiP / native controls),
 * with automatic fallback to vnd.youtube: and the system browser.
 */
object YouTubeIntentLauncher {

    private const val YOUTUBE_PACKAGE = "com.google.android.youtube"

    fun openVideo(context: Context, videoIdOrUrl: String, startSeconds: Int? = null) {
        val watchUrl = YouTubeUrlParser.buildWatchUrl(videoIdOrUrl, startSeconds)
        if (watchUrl == null) {
            Toast.makeText(
                context,
                "Nenhum vídeo do YouTube detectado para esta aula.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        val watchUri = Uri.parse(watchUrl)

        val appIntent = Intent(Intent.ACTION_VIEW, watchUri).apply {
            setPackage(YOUTUBE_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(appIntent)
            return
        } catch (_: ActivityNotFoundException) {
            // Fall through to vnd.youtube or browser
        }

        val videoId = YouTubeUrlParser.extractVideoId(videoIdOrUrl)
        if (videoId != null) {
            val vndIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(vndIntent)
                return
            } catch (_: ActivityNotFoundException) {
                // Fall through to browser
            }
        }

        openExternalUrl(context, watchUrl)
    }

    fun openExternalUrl(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                context,
                "Nenhum aplicativo encontrado para abrir este link.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
