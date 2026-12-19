package com.rikkiuuu.vyd.state

import com.rikkiuuu.vyd.engine.DownloadEngine
import com.rikkiuuu.vyd.engine.EngineResult
import com.rikkiuuu.vyd.engine.ErrorMessages
import com.rikkiuuu.vyd.engine.FailureKind
import com.rikkiuuu.vyd.engine.extractUrl
import com.rikkiuuu.vyd.engine.hostOf
import com.rikkiuuu.vyd.model.AudioFormat
import com.rikkiuuu.vyd.model.DownloadItem
import com.rikkiuuu.vyd.model.DownloadRequest
import com.rikkiuuu.vyd.model.DownloadStatus
import com.rikkiuuu.vyd.model.EngineStatus
import com.rikkiuuu.vyd.model.MediaKind
import com.rikkiuuu.vyd.model.ThemeMode
import com.rikkiuuu.vyd.model.VideoQuality
import com.rikkiuuu.vyd.platform.BackgroundWork
import com.rikkiuuu.vyd.platform.NoBackgroundWork
import com.rikkiuuu.vyd.platform.TrimResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VydState(
    val input: String = "",
    val inputError: String? = null,
    val kind: MediaKind = MediaKind.Video,
    val audioFormat: AudioFormat = AudioFormat.Mp3,
    val quality: VideoQuality = VideoQuality.Best,
    val items: List<DownloadItem> = emptyList(),
    val engine: EngineStatus = EngineStatus.Preparing,
    val themeMode: ThemeMode = ThemeMode.System,
)

/**
 * Holds all app state and runs downloads. Lives for the whole app process, so downloads
 * keep going when the screen rotates or the activity is recreated.
 */
class VydController(
    private val engine: DownloadEngine,
    private val prefs: Prefs,
    private val scope: CoroutineScope,
    val appVersion: String,
    private val background: BackgroundWork = NoBackgroundWork,
) {
    private val _state = MutableStateFlow(loadInitial())
    val state: StateFlow<VydState> = _state.asStateFlow()

    val saveHint: String get() = engine.saveHint

    private var counter = 0

    fun start() {
        scope.launch { engine.status.collect { s -> _state.update { it.copy(engine = s) } } }
        scope.launch { engine.prepare() }
        // Tell the platform how much is running so it can keep the app alive in the background.
        scope.launch {
            _state.map { s ->
                val running = s.items.filter { it.status is DownloadStatus.Running || it.status is DownloadStatus.Updating }
                val known = running.mapNotNull { (it.status as? DownloadStatus.Running)?.progress }
                val percent = if (known.size == running.size && known.isNotEmpty()) (known.average() * 100).toInt() else null
                running.size to percent
            }.distinctUntilChanged().collect { (n, p) -> background.update(n, p) }
        }
    }

    // ---- input and options ----

    fun setInput(text: String) = _state.update { it.copy(input = text, inputError = null) }

    fun setKind(kind: MediaKind) {
        prefs.putString(KEY_KIND, kind.name)
        _state.update { it.copy(kind = kind) }
    }

    fun setAudioFormat(format: AudioFormat) {
        prefs.putString(KEY_AUDIO, format.name)
        _state.update { it.copy(audioFormat = format) }
    }

    fun setQuality(quality: VideoQuality) {
        prefs.putString(KEY_QUALITY, quality.name)
        _state.update { it.copy(quality = quality) }
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.putString(KEY_THEME, mode.name)
        _state.update { it.copy(themeMode = mode) }
    }

    // ---- downloads ----

    fun startDownload() {
        val url = extractUrl(_state.value.input)
        if (url == null) {
            _state.update {
                it.copy(inputError = "That doesn't look like a link. Paste the full address of the video.")
            }
            return
        }
        _state.update { it.copy(input = "", inputError = null) }
        enqueue(url)
    }

    /** Called when another app shares a link to Vyd. Starts right away. */
    fun onSharedText(text: String) {
        val url = extractUrl(text)
        if (url == null) {
            _state.update { it.copy(input = text.trim(), inputError = "Vyd couldn't find a link in what was shared.") }
            return
        }
        enqueue(url)
    }

    fun cancel(id: String) {
        mutate(id) { it.copy(status = DownloadStatus.Cancelled) }
        engine.cancel(id)
    }

    fun retry(id: String) {
        val item = _state.value.items.firstOrNull { it.id == id } ?: return
        mutate(id) { it.copy(status = DownloadStatus.Running(null, null)) }
        scope.launch { run(id, item.request, mayUpdateAndRetry = true) }
    }

    fun remove(id: String) = _state.update { s -> s.copy(items = s.items.filterNot { it.id == id }) }

    /** Used by pull-to-refresh: checks for a newer yt-dlp and waits for the result. */
    suspend fun refreshEngine() = engine.update()

    /** A trimmed copy made in the player shows up as its own finished item. */
    fun addClip(parent: DownloadItem, clip: TrimResult) {
        val thumbnail = (parent.status as? DownloadStatus.Finished)?.thumbnail
        val id = "d${++counter}"
        val item = DownloadItem(
            id, parent.request, "${parent.title} (clip)",
            DownloadStatus.Finished(clip.location, clip.source, thumbnail),
        )
        _state.update { it.copy(items = listOf(item) + it.items) }
    }

    fun checkForUpdates() {
        scope.launch { engine.update() }
    }

    // ---- internals ----

    private fun enqueue(url: String) {
        val s = _state.value
        val request = DownloadRequest(url, s.kind, s.audioFormat, s.quality)
        val id = "d${++counter}"
        val item = DownloadItem(id, request, hostOf(url), DownloadStatus.Running(null, null))
        _state.update { it.copy(items = listOf(item) + it.items) }
        scope.launch { run(id, request, mayUpdateAndRetry = true) }
    }

    private suspend fun run(id: String, request: DownloadRequest, mayUpdateAndRetry: Boolean) {
        val result = engine.download(id, request) { progress, eta ->
            mutate(id) { it.copy(status = DownloadStatus.Running(progress, eta)) }
        }
        if (isCancelled(id)) return
        when (result) {
            is EngineResult.Success -> {
                // The saved file name is the video title.
                val title = result.location.substringAfterLast('/').substringBeforeLast('.')
                mutate(id) { it.copy(title = title.ifBlank { it.title }, status = DownloadStatus.Finished(result.location, result.source, result.thumbnail)) }
            }
            is EngineResult.Failure -> {
                val kind = ErrorMessages.classify(result.rawMessage)
                if (kind == FailureKind.OutdatedEngine && mayUpdateAndRetry) {
                    // The most common breakage: the site changed. Update yt-dlp, then retry once.
                    mutate(id) { it.copy(status = DownloadStatus.Updating) }
                    engine.update()
                    if (isCancelled(id)) return
                    mutate(id) { it.copy(status = DownloadStatus.Running(null, null)) }
                    run(id, request, mayUpdateAndRetry = false)
                } else {
                    val error = ErrorMessages.friendly(kind, afterUpdate = !mayUpdateAndRetry)
                        .copy(details = result.rawMessage.trim().takeLast(500))
                    mutate(id) { it.copy(status = DownloadStatus.Failed(error)) }
                }
            }
        }
    }

    private fun isCancelled(id: String): Boolean =
        _state.value.items.firstOrNull { it.id == id }?.status is DownloadStatus.Cancelled

    /** Change one item. Does nothing if it was removed or cancelled in the meantime. */
    private fun mutate(id: String, change: (DownloadItem) -> DownloadItem) {
        _state.update { s ->
            s.copy(items = s.items.map { item ->
                if (item.id == id && item.status !is DownloadStatus.Cancelled) change(item) else item
            })
        }
    }

    private fun loadInitial(): VydState = VydState(
        kind = pick(KEY_KIND, MediaKind.entries, MediaKind.Video),
        audioFormat = pick(KEY_AUDIO, AudioFormat.entries, AudioFormat.Mp3),
        quality = pick(KEY_QUALITY, VideoQuality.entries, VideoQuality.Best),
        themeMode = pick(KEY_THEME, ThemeMode.entries, ThemeMode.System),
    )

    private fun <T : Enum<T>> pick(key: String, all: List<T>, default: T): T {
        val saved = prefs.getString(key)
        return all.firstOrNull { it.name == saved } ?: default
    }

    private companion object {
        const val KEY_KIND = "kind"
        const val KEY_AUDIO = "audio_format"
        const val KEY_QUALITY = "quality"
        const val KEY_THEME = "theme"
    }
}
