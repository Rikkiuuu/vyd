@file:OptIn(UnstableApi::class)

package com.rikkiuuu.vyd

import android.content.Context
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.rikkiuuu.vyd.model.MediaKind
import com.rikkiuuu.vyd.platform.PlaybackState
import com.rikkiuuu.vyd.platform.PlayerHandle
import com.rikkiuuu.vyd.platform.TrimResult
import com.rikkiuuu.vyd.platform.VydPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Playback with ExoPlayer, trimming with the bundled ffmpeg, thumbnails with BitmapFactory. */
class AndroidPlatform(private val context: Context) : VydPlatform {

    override fun createPlayer(source: String, isVideo: Boolean): PlayerHandle = ExoHandle(context, source)

    @Composable
    override fun VideoSurface(player: PlayerHandle, modifier: Modifier) {
        val exo = (player as ExoHandle).exo
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    this.player = exo
                }
            },
            update = { it.player = exo },
        )
    }

    @Composable
    override fun Thumbnail(path: String?, modifier: Modifier, fallback: @Composable () -> Unit) {
        val bitmap by produceState<ImageBitmap?>(initialValue = null, path) {
            value = if (path == null) null else withContext(Dispatchers.IO) { decode(path) }
        }
        val image = bitmap
        if (image != null) {
            val fade = remember { androidx.compose.animation.core.Animatable(0f) }
            LaunchedEffect(image) { fade.animateTo(1f, androidx.compose.animation.core.tween(450)) }
            Image(
                image, contentDescription = null,
                modifier = modifier.graphicsLayer { alpha = fade.value },
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(modifier) { fallback() }
        }
    }

    @Composable
    override fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
        androidx.activity.compose.BackHandler(enabled = enabled, onBack = onBack)
    }

    override fun share(source: String, isVideo: Boolean, title: String) {
        val uri = android.net.Uri.parse(source)
        val mime = context.contentResolver.getType(uri) ?: if (isVideo) "video/mp4" else "audio/*"
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = mime
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            putExtra(android.content.Intent.EXTRA_SUBJECT, title)
            clipData = android.content.ClipData.newRawUri(title, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = android.content.Intent.createChooser(send, title)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(chooser)
    }

    override fun showInFolder(location: String, source: String, isVideo: Boolean) {
        val flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
        val folder = android.provider.DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents", "primary:" + location.substringBeforeLast('/'),
        )
        try {
            context.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW)
                    .setDataAndType(folder, android.provider.DocumentsContract.Document.MIME_TYPE_DIR).addFlags(flags),
            )
        } catch (_: Exception) {
            val mime = context.contentResolver.getType(android.net.Uri.parse(source)) ?: if (isVideo) "video/*" else "audio/*"
            runCatching {
                context.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(android.net.Uri.parse(source), mime).addFlags(flags),
                )
            }
        }
    }

    override suspend fun trim(
        source: String,
        isVideo: Boolean,
        startMs: Long,
        endMs: Long,
        title: String,
    ): TrimResult = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "trim/${System.nanoTime()}").apply { mkdirs() }
        try {
            val uri = android.net.Uri.parse(source)
            val ext = extensionOf(uri) ?: if (isVideo) "mp4" else "m4a"
            // ffmpeg can't open content:// links, so it gets a plain copy of the file.
            val input = File(dir, "in.$ext")
            val stream = context.contentResolver.openInputStream(uri) ?: error("could not open the file")
            stream.use { i -> input.outputStream().use { o -> i.copyTo(o) } }

            val safeTitle = title.replace(Regex("[^\\p{L}\\p{N} ._-]"), "").trim().ifBlank { "clip" }.take(80)
            val output = File(dir, "$safeTitle (clip).$ext")
            // Copies the streams without re-encoding: fast and no quality loss. A video cut starts
            // at the nearest earlier keyframe, so it can begin a moment before the chosen point.
            Ffmpeg.run(
                context,
                listOf(
                    "-y", "-ss", seconds(startMs), "-i", input.absolutePath,
                    "-t", seconds(endMs - startMs), "-c", "copy",
                    "-avoid_negative_ts", "make_zero", output.absolutePath,
                ),
            )
            if (!output.exists() || output.length() == 0L) error("ffmpeg made an empty file")
            val saved = MediaSaver.save(context, output, if (isVideo) MediaKind.Video else MediaKind.Audio)
            TrimResult(saved.location, saved.uri)
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun seconds(ms: Long): String = String.format(java.util.Locale.US, "%.3f", ms / 1000.0)

    private fun extensionOf(uri: android.net.Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.substringAfterLast('.', "")?.lowercase()?.takeIf { it.isNotEmpty() } else null
        }
    } catch (_: Exception) {
        null
    }

    private fun decode(path: String): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 960) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(path, options)?.asImageBitmap()
    }
}

/** Wraps one ExoPlayer and publishes its position about five times a second. */
class ExoHandle(context: Context, source: String) : PlayerHandle {
    val exo: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        setMediaItem(MediaItem.fromUri(source))
        prepare()
    }

    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init {
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = publish()
            override fun onPlaybackStateChanged(playbackState: Int) = publish()
        })
        scope.launch {
            while (isActive) {
                publish()
                delay(200)
            }
        }
    }

    private fun publish() {
        val duration = exo.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
        _state.value = PlaybackState(
            playing = exo.isPlaying,
            positionMs = exo.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
        )
    }

    override fun play() {
        if (exo.playbackState == Player.STATE_ENDED) exo.seekTo(0)
        exo.play()
    }

    override fun pause() = exo.pause()

    override fun seekTo(positionMs: Long) {
        exo.seekTo(positionMs)
        publish()
    }

    override fun release() {
        scope.cancel()
        exo.release()
    }
}
