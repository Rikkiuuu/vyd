package com.rikkiuuu.vyd

import com.rikkiuuu.vyd.engine.ErrorMessages
import com.rikkiuuu.vyd.engine.FailureKind
import com.rikkiuuu.vyd.engine.extractUrl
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
}
