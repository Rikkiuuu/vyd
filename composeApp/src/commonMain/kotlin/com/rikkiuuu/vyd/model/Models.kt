package com.rikkiuuu.vyd.model

enum class MediaKind { Video, Audio }

enum class AudioFormat(val label: String, val extension: String) {
    Mp3("MP3", "mp3"),
    M4a("M4A", "m4a"),
    Opus("Opus", "opus"),
}

enum class VideoQuality(val label: String, val maxHeight: Int?) {
    Best("Best", null),
    P1080("1080p", 1080),
    P720("720p", 720),
    P480("480p", 480),
}

enum class ThemeMode(val label: String) {
    System("System"),
    Light("Light"),
    Dark("Dark"),
}

/** State of the bundled downloader (yt-dlp). */
enum class EngineStatus { Preparing, Updating, UpToDate, Updated, UpdateFailed, Broken }

data class DownloadRequest(
    val url: String,
    val kind: MediaKind,
    val audioFormat: AudioFormat,
    val quality: VideoQuality,
)

data class FriendlyError(val title: String, val body: String, val details: String? = null)

sealed interface DownloadStatus {
    /** progress is null while the size is not known yet. */
    data class Running(val progress: Float?, val etaSeconds: Long?) : DownloadStatus
    data object Updating : DownloadStatus
    data class Finished(val location: String, val source: String, val thumbnail: String?) : DownloadStatus
    data class Failed(val error: FriendlyError) : DownloadStatus
    data object Cancelled : DownloadStatus
}

data class DownloadItem(
    val id: String,
    val request: DownloadRequest,
    val title: String,
    val status: DownloadStatus,
)
