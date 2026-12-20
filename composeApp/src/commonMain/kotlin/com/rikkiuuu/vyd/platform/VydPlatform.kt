package com.rikkiuuu.vyd.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.StateFlow

data class PlaybackState(
    val playing: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
)

interface PlayerHandle {
    val state: StateFlow<PlaybackState>
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun release()
}

data class TrimResult(val location: String, val source: String)

/**
 * Everything the shared UI needs from the operating system: playback, thumbnails,
 * trimming and the back button. Android implements it with Media3; desktop will do its own.
 */
interface VydPlatform {
    fun createPlayer(source: String, isVideo: Boolean): PlayerHandle

    @Composable
    fun VideoSurface(player: PlayerHandle, modifier: Modifier)

    /** Draws the image at [path], or [fallback] when there is none. */
    @Composable
    fun Thumbnail(path: String?, modifier: Modifier, fallback: @Composable () -> Unit)

    @Composable
    fun BackHandler(enabled: Boolean, onBack: () -> Unit)

    /** Opens the system share sheet with the saved file. */
    fun share(source: String, isVideo: Boolean, title: String)

    /** Opens the folder the file was saved in, or the file itself if no file manager takes the folder. */
    fun showInFolder(location: String, source: String, isVideo: Boolean)

    /** Saves the part between [startMs] and [endMs] as a new file. Throws if it fails. */
    suspend fun trim(source: String, isVideo: Boolean, startMs: Long, endMs: Long, title: String): TrimResult
}

val LocalVydPlatform = staticCompositionLocalOf<VydPlatform> {
    error("VydPlatform was not provided")
}
