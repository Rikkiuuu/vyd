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
import com.rikkiuuu.vyd.model.PreviewState
import com.rikkiuuu.vyd.model.ThemeMode
import com.rikkiuuu.vyd.model.VideoQuality
import com.rikkiuuu.vyd.platform.AlwaysOnline
import com.rikkiuuu.vyd.platform.BackgroundWork
import com.rikkiuuu.vyd.platform.NetworkMonitor
import com.rikkiuuu.vyd.platform.NoBackgroundWork
import com.rikkiuuu.vyd.platform.TrimResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    /** How many downloads run at the same time. The rest wait in line. */
    val parallel: Int = 2,
    /** Show title, length and quality of a link before downloading it. */
    val previewFirst: Boolean = true,
    val preview: PreviewState? = null,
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
    private val network: NetworkMonitor = AlwaysOnline,
) {
    private val history = HistoryCodec.decode(prefs.getString(KEY_HISTORY).orEmpty())
    private val _state = MutableStateFlow(loadInitial(history))
    val state: StateFlow<VydState> = _state.asStateFlow()

    val saveHint: String get() = engine.saveHint

    private var counter = history.maxOfOrNull { it.id.removePrefix("d").toIntOrNull() ?: 0 } ?: 0
    private var previewJob: Job? = null

    fun start() {
        scope.launch { engine.status.collect { s -> _state.update { it.copy(engine = s) } } }
        scope.launch { engine.prepare() }

        // Tell the platform how much is running so it can keep the app alive in the background.
        scope.launch {
            _state.map { s ->
                val active = s.items.filter { it.status.isActive() }
                val known = active.mapNotNull { (it.status as? DownloadStatus.Running)?.progress }
                val percent = if (active.isNotEmpty() && known.size == active.size) (known.average() * 100).toInt() else null
                active.size to percent
            }.distinctUntilChanged().collect { (n, p) -> background.update(n, p) }
        }

        // Keep the finished downloads between launches.
        scope.launch {
            _state.map { s -> s.items.filter { it.status is DownloadStatus.Finished } }
                .distinctUntilChanged()
                .collect { prefs.putString(KEY_HISTORY, HistoryCodec.encode(it.take(MAX_HISTORY))) }
        }

        // Drop entries whose file the person has deleted since.
        scope.launch {
            val gone = _state.value.items
                .filter { item -> (item.status as? DownloadStatus.Finished)?.let { !engine.exists(it.source) } == true }
                .map { it.id }
                .toSet()
            if (gone.isNotEmpty()) _state.update { s -> s.copy(items = s.items.filterNot { it.id in gone }) }
        }

        // When the connection comes back, downloads that were waiting for it go again.
        scope.launch {
            network.online.collect { online -> if (online) requeueWaiting() }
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

    fun setParallel(count: Int) {
        val n = count.coerceIn(1, MAX_PARALLEL)
        prefs.putString(KEY_PARALLEL, n.toString())
        _state.update { it.copy(parallel = n) }
        pump()
    }

    fun setPreviewFirst(enabled: Boolean) {
        prefs.putString(KEY_PREVIEW, enabled.toString())
        _state.update { it.copy(previewFirst = enabled) }
    }

    // ---- starting a download ----

    fun startDownload() {
        val url = extractUrl(_state.value.input)
        if (url == null) {
            _state.update {
                it.copy(inputError = "That doesn't look like a link. Paste the full address of the video.")
            }
            return
        }
        _state.update { it.copy(input = "", inputError = null) }
        begin(url)
    }

    /** Called when another app shares a link to Vyd. */
    fun onSharedText(text: String) {
        val url = extractUrl(text)
        if (url == null) {
            _state.update { it.copy(input = text.trim(), inputError = "Vyd couldn't find a link in what was shared.") }
            return
        }
        begin(url)
    }

    private fun begin(url: String) {
        if (_state.value.previewFirst) loadPreview(url) else enqueue(url, null)
    }

    // ---- preview before downloading ----

    private fun loadPreview(url: String) {
        previewJob?.cancel()
        _state.update { it.copy(preview = PreviewState.Loading(url)) }
        previewJob = scope.launch {
            try {
                val info = engine.info(url)
                _state.update { s -> if (s.preview?.url == url) s.copy(preview = PreviewState.Ready(url, info)) else s }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val raw = e.message ?: e.toString()
                val error = ErrorMessages.friendly(ErrorMessages.classify(raw)).copy(details = raw.trim().takeLast(500))
                _state.update { s -> if (s.preview?.url == url) s.copy(preview = PreviewState.Failed(url, error)) else s }
            }
        }
    }

    /** "Download" on the preview card. */
    fun confirmPreview() {
        val ready = _state.value.preview as? PreviewState.Ready ?: return
        _state.update { it.copy(preview = null) }
        enqueue(ready.url, ready.info.title)
    }

    /** "Download anyway" when the preview failed: the download has its own update-and-retry. */
    fun downloadWithoutPreview() {
        val url = _state.value.preview?.url ?: return
        _state.update { it.copy(preview = null) }
        enqueue(url, null)
    }

    fun dismissPreview() {
        previewJob?.cancel()
        _state.update { it.copy(preview = null) }
    }

    // ---- controlling downloads ----

    fun cancel(id: String) {
        mutate(id) { it.copy(status = DownloadStatus.Cancelled) }
        engine.cancel(id)
        pump()
    }

    fun pause(id: String) {
        val item = item(id) ?: return
        val progress = (item.status as? DownloadStatus.Running)?.progress
        when (item.status) {
            is DownloadStatus.Running, DownloadStatus.Queued, DownloadStatus.Waiting -> {
                mutate(id) { it.copy(status = DownloadStatus.Paused(progress)) }
                engine.pause(id)
                pump()
            }
            else -> {}
        }
    }

    fun resume(id: String) {
        if (item(id)?.status !is DownloadStatus.Paused) return
        mutate(id) { it.copy(status = DownloadStatus.Queued) }
        pump()
    }

    fun retry(id: String) {
        mutate(id) { it.copy(status = DownloadStatus.Queued, attempts = 0) }
        pump()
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

    // ---- the queue ----

    private fun enqueue(url: String, title: String?) {
        val s = _state.value
        val request = DownloadRequest(url, s.kind, s.audioFormat, s.quality)
        val id = "d${++counter}"
        val item = DownloadItem(id, request, title ?: hostOf(url), DownloadStatus.Queued)
        _state.update { it.copy(items = listOf(item) + it.items) }
        pump()
    }

    /** Starts waiting downloads, oldest first, while there are free slots. */
    private fun pump() {
        val started = mutableListOf<DownloadItem>()
        _state.update { s ->
            started.clear()
            val running = s.items.count { it.status is DownloadStatus.Running || it.status is DownloadStatus.Updating }
            var slots = (s.parallel - running).coerceAtLeast(0)
            val items = s.items.reversed().map { item ->
                if (slots > 0 && item.status is DownloadStatus.Queued) {
                    slots--
                    item.copy(status = DownloadStatus.Running(null, null), run = item.run + 1).also { started.add(it) }
                } else item
            }.reversed()
            s.copy(items = items)
        }
        started.forEach { item ->
            scope.launch {
                try {
                    run(item.id, item.run, item.request, mayUpdateAndRetry = true)
                } finally {
                    pump()
                }
            }
        }
    }

    private fun requeueWaiting() {
        _state.update { s ->
            s.copy(items = s.items.map { if (it.status is DownloadStatus.Waiting) it.copy(status = DownloadStatus.Queued) else it })
        }
        pump()
    }

    private suspend fun run(id: String, token: Int, request: DownloadRequest, mayUpdateAndRetry: Boolean) {
        val result = engine.download(id, request) { progress, eta ->
            mutateRun(id, token) { it.copy(status = DownloadStatus.Running(progress, eta)) }
        }
        // Paused, cancelled or restarted meanwhile: this run's result no longer counts.
        if (!isCurrent(id, token)) return
        when (result) {
            is EngineResult.Success -> {
                // The saved file name is the video title.
                val title = result.location.substringAfterLast('/').substringBeforeLast('.')
                mutateRun(id, token) {
                    it.copy(
                        title = title.ifBlank { it.title },
                        status = DownloadStatus.Finished(result.location, result.source, result.thumbnail),
                    )
                }
            }
            is EngineResult.Failure -> {
                val kind = ErrorMessages.classify(result.rawMessage)
                val attempts = item(id)?.attempts ?: 0
                val offline = !network.online.value
                if (kind == FailureKind.NoInternet && (offline || attempts < MAX_NETWORK_RETRIES)) {
                    // Wait for the connection instead of giving up.
                    mutateRun(id, token) {
                        it.copy(status = DownloadStatus.Waiting, attempts = if (offline) it.attempts else it.attempts + 1)
                    }
                    if (!offline) {
                        scope.launch {
                            delay(RETRY_DELAY_MS * (attempts + 1))
                            if (network.online.value && item(id)?.status is DownloadStatus.Waiting) requeueOne(id)
                        }
                    }
                } else if (kind == FailureKind.OutdatedEngine && mayUpdateAndRetry) {
                    // The most common breakage: the site changed. Update yt-dlp, then retry once.
                    mutateRun(id, token) { it.copy(status = DownloadStatus.Updating) }
                    engine.update()
                    if (!isCurrent(id, token)) return
                    mutateRun(id, token) { it.copy(status = DownloadStatus.Running(null, null)) }
                    run(id, token, request, mayUpdateAndRetry = false)
                } else {
                    val error = ErrorMessages.friendly(kind, afterUpdate = !mayUpdateAndRetry)
                        .copy(details = result.rawMessage.trim().takeLast(500))
                    mutateRun(id, token) { it.copy(status = DownloadStatus.Failed(error)) }
                }
            }
        }
    }

    private fun requeueOne(id: String) {
        mutate(id) { if (it.status is DownloadStatus.Waiting) it.copy(status = DownloadStatus.Queued) else it }
        pump()
    }

    // ---- internals ----

    private fun item(id: String): DownloadItem? = _state.value.items.firstOrNull { it.id == id }

    /** True while this exact run is still the one the item is waiting on. */
    private fun isCurrent(id: String, token: Int): Boolean {
        val item = item(id) ?: return false
        return item.run == token && (item.status is DownloadStatus.Running || item.status is DownloadStatus.Updating)
    }

    private fun mutateRun(id: String, token: Int, change: (DownloadItem) -> DownloadItem) {
        _state.update { s ->
            s.copy(items = s.items.map { item ->
                val live = item.status is DownloadStatus.Running || item.status is DownloadStatus.Updating
                if (item.id == id && item.run == token && live) change(item) else item
            })
        }
    }

    /** Change one item. Does nothing if it was removed or cancelled in the meantime. */
    private fun mutate(id: String, change: (DownloadItem) -> DownloadItem) {
        _state.update { s ->
            s.copy(items = s.items.map { item ->
                if (item.id == id && item.status !is DownloadStatus.Cancelled) change(item) else item
            })
        }
    }

    private fun DownloadStatus.isActive() =
        this is DownloadStatus.Running || this is DownloadStatus.Updating ||
            this is DownloadStatus.Queued || this is DownloadStatus.Waiting

    private fun loadInitial(saved: List<DownloadItem>): VydState = VydState(
        kind = pick(KEY_KIND, MediaKind.entries, MediaKind.Video),
        audioFormat = pick(KEY_AUDIO, AudioFormat.entries, AudioFormat.Mp3),
        quality = pick(KEY_QUALITY, VideoQuality.entries, VideoQuality.Best),
        themeMode = pick(KEY_THEME, ThemeMode.entries, ThemeMode.System),
        parallel = prefs.getString(KEY_PARALLEL)?.toIntOrNull()?.coerceIn(1, MAX_PARALLEL) ?: 2,
        previewFirst = prefs.getString(KEY_PREVIEW) != "false",
        items = saved,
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
        const val KEY_PARALLEL = "parallel"
        const val KEY_PREVIEW = "preview_first"
        const val KEY_HISTORY = "history"
        const val MAX_HISTORY = 200
        const val MAX_PARALLEL = 3
        const val MAX_NETWORK_RETRIES = 3
        const val RETRY_DELAY_MS = 20_000L
    }
}
