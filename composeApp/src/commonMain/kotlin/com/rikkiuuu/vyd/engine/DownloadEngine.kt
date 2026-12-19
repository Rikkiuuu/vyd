package com.rikkiuuu.vyd.engine

import com.rikkiuuu.vyd.model.DownloadRequest
import com.rikkiuuu.vyd.model.EngineStatus
import kotlinx.coroutines.flow.StateFlow

sealed interface EngineResult {
    /**
     * location: readable path such as Movies/Vyd/name.mp4. source: what the player opens.
     * thumbnail: path of a JPEG in app storage, or null.
     */
    data class Success(val location: String, val source: String, val thumbnail: String?) : EngineResult

    /** rawMessage is the technical error text; ErrorMessages turns it into plain language. */
    data class Failure(val rawMessage: String) : EngineResult
}

/**
 * Everything that talks to yt-dlp lives behind this interface.
 * Android implements it with youtubedl-android; desktop will run the yt-dlp binary.
 */
interface DownloadEngine {
    val status: StateFlow<EngineStatus>

    /** Where finished files end up, in words a person understands. */
    val saveHint: String

    /** Set up yt-dlp and ffmpeg, then check for a newer yt-dlp. Safe to call once at launch. */
    suspend fun prepare()

    /** Download the newest yt-dlp now. Updates [status]. */
    suspend fun update()

    /** Download, then save to the phone. Blocks until done. progress is 0..1. */
    suspend fun download(
        id: String,
        request: DownloadRequest,
        onProgress: (progress: Float, etaSeconds: Long?) -> Unit,
    ): EngineResult

    fun cancel(id: String)
}
