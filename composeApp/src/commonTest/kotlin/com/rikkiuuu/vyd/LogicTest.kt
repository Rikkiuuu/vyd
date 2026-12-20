package com.rikkiuuu.vyd

import com.rikkiuuu.vyd.engine.ErrorMessages
import com.rikkiuuu.vyd.engine.FailureKind
import com.rikkiuuu.vyd.engine.extractUrl
import com.rikkiuuu.vyd.engine.normalizeUrl
import com.rikkiuuu.vyd.model.AudioFormat
import com.rikkiuuu.vyd.model.DownloadItem
import com.rikkiuuu.vyd.model.DownloadRequest
import com.rikkiuuu.vyd.model.DownloadStatus
import com.rikkiuuu.vyd.model.MediaKind
import com.rikkiuuu.vyd.model.VideoQuality
import com.rikkiuuu.vyd.state.HistoryCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LogicTest {
    @Test
    fun classifiesCommonErrors() {
        assertEquals(FailureKind.OutdatedEngine, ErrorMessages.classify("ERROR: [youtube] abc: Unable to extract nsig function"))
        assertEquals(FailureKind.NoInternet, ErrorMessages.classify("java.net.UnknownHostException: Unable to resolve host \"x.com\""))
        assertEquals(FailureKind.Unsupported, ErrorMessages.classify("ERROR: Unsupported URL: https://example.com"))
        assertEquals(FailureKind.NoSpace, ErrorMessages.classify("OSError: [Errno 28] No space left on device"))
        assertEquals(FailureKind.Unknown, ErrorMessages.classify("something odd"))
    }

    @Test
    fun extractsUrlFromShareText() {
        assertEquals("https://youtu.be/abc", extractUrl("Watch this https://youtu.be/abc, it's great"))
        assertEquals("https://site.com/v/1", extractUrl("site.com/v/1"))
        assertNull(extractUrl("hello there"))
    }

    @Test
    fun cleansYouTubeMusicLinks() {
        assertEquals(
            "https://www.youtube.com/watch?v=abc123",
            normalizeUrl("https://music.youtube.com/watch?v=abc123&list=RDAMVMabc123&si=xyz"),
        )
        assertEquals("https://youtu.be/abc", normalizeUrl("https://youtu.be/abc"))
    }

    @Test
    fun historySurvivesEncodeAndDecode() {
        val tricky = "Song\twith\ttabs, a \\ backslash\nand a new line"
        val item = DownloadItem(
            id = "d7",
            request = DownloadRequest("https://youtu.be/abc", MediaKind.Audio, AudioFormat.Opus, VideoQuality.P720),
            title = tricky,
            status = DownloadStatus.Finished("Music/Vyd/a.opus", "content://media/external/audio/media/9", null),
        )
        val running = item.copy(id = "d8", status = DownloadStatus.Queued)
        val back = HistoryCodec.decode(HistoryCodec.encode(listOf(item, running)))
        assertEquals(listOf(item), back)
        assertEquals(emptyList(), HistoryCodec.decode("garbage line"))
    }
}
