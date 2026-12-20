package com.rikkiuuu.vyd

import android.content.Context
import com.rikkiuuu.vyd.engine.DownloadEngine
import com.rikkiuuu.vyd.engine.EngineResult
import com.rikkiuuu.vyd.engine.hostOf
import com.rikkiuuu.vyd.engine.normalizeUrl
import com.rikkiuuu.vyd.model.AudioFormat
import com.rikkiuuu.vyd.model.DownloadRequest
import com.rikkiuuu.vyd.model.EngineStatus
import com.rikkiuuu.vyd.model.MediaInfo
import com.rikkiuuu.vyd.model.MediaKind
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The only file that touches the youtubedl-android library (yt-dlp + ffmpeg bundled for Android).
 * If a newer library version changes a signature, fix it here and nowhere else.
 */
class YtDlpEngine(private val context: Context) : DownloadEngine {

    private val _status = MutableStateFlow(EngineStatus.Preparing)
    override val status: StateFlow<EngineStatus> = _status.asStateFlow()

    override val saveHint: String = "Videos go to Movies/Vyd and audio goes to Music/Vyd."

    private val cancelled = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val paused = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val initLock = Mutex()
    private var ready = false

    override suspend fun prepare() {
        withContext(Dispatchers.IO) {
            // Leftovers from a run that was killed. Paused downloads don't survive a restart.
            File(context.cacheDir, "dl").deleteRecursively()
            File(context.cacheDir, "previews").deleteRecursively()
            initLock.withLock {
                if (!ready) {
                    try {
                        YoutubeDL.getInstance().init(context)
                        FFmpeg.getInstance().init(context)
                        ready = true
                    } catch (e: Exception) {
                        _status.value = EngineStatus.Broken
                    }
                }
            }
        }
        // Auto-update: fetch the newest yt-dlp every time the app opens.
        if (ready) update()
    }

    override suspend fun update() {
        if (!ready) return
        withContext(Dispatchers.IO) {
            _status.value = EngineStatus.Updating
            _status.value = try {
                val result = YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
                if (result == YoutubeDL.UpdateStatus.DONE) EngineStatus.Updated else EngineStatus.UpToDate
            } catch (e: Exception) {
                EngineStatus.UpdateFailed
            }
        }
    }

    override suspend fun download(
        id: String,
        request: DownloadRequest,
        onProgress: (Float, Long?) -> Unit,
    ): EngineResult = withContext(Dispatchers.IO) {
        if (!ready) return@withContext EngineResult.Failure("the downloader is not ready")
        val dir = File(context.cacheDir, "dl/$id")
        cancelled.remove(id)
        paused.remove(id)
        try {
            val url = normalizeUrl(request.url)
            // Not wiped on purpose: after a pause, yt-dlp continues the partial file in here.
            dir.mkdirs()
            try {
                run(id, url, request, dir, simple = false, onProgress)
            } catch (first: CancellationException) {
                throw first
            } catch (first: Exception) {
                if (id in cancelled || id in paused) throw first
                // Second chance with the plainest options: no thumbnail, any format that works.
                dir.deleteRecursively()
                dir.mkdirs()
                try {
                    run(id, url, request, dir, simple = true, onProgress)
                } catch (second: Exception) {
                    if (second is CancellationException) throw second
                    throw first
                }
            }

            val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
            val produced = files
                .filter { it.extension.lowercase() !in nonMedia }
                .maxByOrNull { it.length() }
                ?: return@withContext EngineResult.Failure("no file was produced")
            val saved = MediaSaver.save(context, produced, request.kind)

            // Keep the thumbnail in app storage so the app can show it later.
            val thumbnail = files.firstOrNull { it.extension.lowercase() in imageExtensions }?.let { image ->
                val target = File(context.filesDir, "thumbs/${id}_${System.currentTimeMillis()}.jpg")
                target.parentFile?.mkdirs()
                runCatching { image.copyTo(target, overwrite = true) }.getOrNull()?.absolutePath
            }

            EngineResult.Success(saved.location, saved.uri, thumbnail)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            EngineResult.Failure(e.message ?: e.toString())
        } finally {
            // Also removes partial files after a cancel or failure, but not after a pause.
            if (id !in paused) dir.deleteRecursively()
        }
    }

    private fun run(
        id: String,
        url: String,
        request: DownloadRequest,
        dir: File,
        simple: Boolean,
        onProgress: (Float, Long?) -> Unit,
    ) {
        val yt = YoutubeDLRequest(url)
        yt.addOption("--no-playlist")
        if (!simple) {
            // A JPEG next to the media file, used for the card and the player cover.
            yt.addOption("--write-thumbnail")
            yt.addOption("--convert-thumbnails", "jpg")
        }
        yt.addOption("--no-mtime")
        yt.addOption("-o", "${dir.absolutePath}/%(title).100B.%(ext)s")
        when (request.kind) {
            MediaKind.Video -> {
                val h = request.quality.maxHeight
                val cap = if (h != null) "[height<=$h]" else ""
                val format = if (simple) "b$cap/bv*$cap+ba/b" else "bv*$cap[ext=mp4]+ba[ext=m4a]/b$cap[ext=mp4]/bv*$cap+ba/b$cap/b"
                yt.addOption("-f", format)
                yt.addOption("--merge-output-format", "mp4")
            }
            MediaKind.Audio -> {
                // YouTube Music has audio-only streams, so plain bestaudio is the right pick.
                yt.addOption("-f", if (simple) "ba/b" else "bestaudio[ext=m4a]/bestaudio/best")
                yt.addOption("-x")
                yt.addOption("--audio-format", audioArg(request.audioFormat))
                yt.addOption("--audio-quality", "0")
            }
        }
        YoutubeDL.getInstance().execute(yt, id) { progress, eta, _ ->
            onProgress((progress / 100f).coerceIn(0f, 1f), eta.takeIf { it >= 0 })
        }
    }

    override fun pause(id: String) {
        paused.add(id)
        try {
            YoutubeDL.getInstance().destroyProcessById(id)
        } catch (_: Exception) {
        }
    }

    override fun cancel(id: String) {
        cancelled.add(id)
        paused.remove(id)
        try {
            YoutubeDL.getInstance().destroyProcessById(id)
        } catch (_: Exception) {
        }
        // A paused download has no running process to clean up after itself.
        File(context.cacheDir, "dl/$id").deleteRecursively()
    }

    override fun exists(source: String): Boolean = try {
        context.contentResolver.openFileDescriptor(android.net.Uri.parse(source), "r")?.use { true } ?: false
    } catch (_: Exception) {
        false
    }

    override suspend fun info(url: String): MediaInfo = withContext(Dispatchers.IO) {
        check(ready) { "the downloader is not ready" }
        val request = YoutubeDLRequest(normalizeUrl(url))
        request.addOption("--no-playlist")
        val info = YoutubeDL.getInstance().getInfo(request)
        val formats = info.formats.orEmpty()
        val video = formats.filter { it.vcodec != null && it.vcodec != "none" && it.height > 0 }
        val sizes = video.groupBy { it.height }
            .mapValues { (_, list) -> list.maxOf { maxOf(it.fileSize, it.fileSizeApproximate) } }
            .filterValues { it > 0 }
        val audio = formats.filter { it.vcodec == null || it.vcodec == "none" }
            .maxOfOrNull { maxOf(it.fileSize, it.fileSizeApproximate) }
            ?.takeIf { it > 0 }
        MediaInfo(
            title = info.title?.takeIf { it.isNotBlank() } ?: hostOf(url),
            uploader = info.uploader,
            durationSeconds = runCatching { info.duration.toLong() }.getOrNull()?.takeIf { it > 0 },
            maxHeight = video.maxOfOrNull { it.height },
            videoSizes = sizes,
            audioSize = audio,
            thumbnail = info.thumbnail?.let { fetchThumbnail(it) },
        )
    }

    /** Small download of the preview picture into the cache. Failing just means no picture. */
    private fun fetchThumbnail(address: String): String? = runCatching {
        val target = File(context.cacheDir, "previews/${address.hashCode()}.img")
        target.parentFile?.mkdirs()
        val connection = java.net.URL(address).openConnection().apply {
            connectTimeout = 8000
            readTimeout = 8000
        }
        connection.getInputStream().use { input -> target.outputStream().use { input.copyTo(it) } }
        target.absolutePath
    }.getOrNull()

    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp")
    private val nonMedia = imageExtensions + setOf("part", "ytdl", "temp", "json", "vtt", "srt")

    private fun audioArg(format: AudioFormat) = when (format) {
        AudioFormat.Mp3 -> "mp3"
        AudioFormat.M4a -> "m4a"
        AudioFormat.Opus -> "opus"
    }
}
