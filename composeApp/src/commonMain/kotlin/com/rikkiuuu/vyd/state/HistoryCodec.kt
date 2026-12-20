package com.rikkiuuu.vyd.state

import com.rikkiuuu.vyd.model.AudioFormat
import com.rikkiuuu.vyd.model.DownloadItem
import com.rikkiuuu.vyd.model.DownloadRequest
import com.rikkiuuu.vyd.model.DownloadStatus
import com.rikkiuuu.vyd.model.MediaKind
import com.rikkiuuu.vyd.model.VideoQuality

/** Turns the finished downloads into text and back, so they can be kept between launches. */
object HistoryCodec {
    private const val FIELDS = 9

    fun encode(items: List<DownloadItem>): String = items.mapNotNull { item ->
        val done = item.status as? DownloadStatus.Finished ?: return@mapNotNull null
        listOf(
            item.id, item.request.url, item.request.kind.name, item.request.audioFormat.name,
            item.request.quality.name, item.title, done.location, done.source, done.thumbnail.orEmpty(),
        ).joinToString("\t") { escape(it) }
    }.joinToString("\n")

    fun decode(text: String): List<DownloadItem> = text.lineSequence().mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != FIELDS) return@mapNotNull null
        runCatching {
            val f = parts.map { unescape(it) }
            DownloadItem(
                id = f[0],
                request = DownloadRequest(
                    url = f[1],
                    kind = MediaKind.valueOf(f[2]),
                    audioFormat = AudioFormat.valueOf(f[3]),
                    quality = VideoQuality.valueOf(f[4]),
                ),
                title = f[5],
                status = DownloadStatus.Finished(f[6], f[7], f[8].ifEmpty { null }),
            )
        }.getOrNull()
    }.toList()

    private fun escape(s: String): String = buildString {
        for (c in s) when (c) {
            '\\' -> append("\\\\")
            '\t' -> append("\\t")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(c)
        }
    }

    private fun unescape(s: String): String = buildString {
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    't' -> append('\t')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    else -> append(s[i + 1])
                }
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }
}
