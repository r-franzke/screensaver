package app.webscreensaver.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FailureLogTest {

    private val pages = listOf(
        PageEntry("https://a.example/dash?token=secret"),
        PageEntry("https://user:pw@b.example:8443/x?token=secret", reloadBeforeShowing = true),
        PageEntry("http://192.168.1.5/"),
    )

    private fun FailureLog.failures() = pages.map { failureFor(it.url) }

    @Test
    fun `recorded failure is found for its page only`() {
        val log = FailureLog()
        val failure = PageFailure(FailureKind.HTTP, httpStatus = 503, atMillis = 1_000)
        log.record(pages[1].url, failure)
        assertEquals(listOf(null, failure, null), log.failures())
    }

    @Test
    fun `successful load clears the entry and reports a change only if there was one`() {
        val log = FailureLog()
        log.record(pages[0].url, PageFailure(FailureKind.CONNECTION, atMillis = 5))
        assertTrue(log.clear(pages[0].url))
        assertFalse(log.clear(pages[0].url))
        assertEquals(listOf(null, null, null), log.failures())
    }

    @Test
    fun `survives saving and restoring without storing urls`() {
        val log = FailureLog()
        val certificate = PageFailure(FailureKind.CERTIFICATE, atMillis = 1_700_000_000_000)
        val http = PageFailure(FailureKind.HTTP, httpStatus = 404, atMillis = 42)
        log.record(pages[0].url, certificate)
        log.record(pages[2].url, http)
        val stored = log.serialize()
        assertFalse(stored.contains("example"))
        assertFalse(stored.contains("secret"))
        assertFalse(stored.contains("192.168"))
        assertEquals(listOf(certificate, null, http), FailureLog.deserialize(stored).failures())
    }

    @Test
    fun `corrupt or missing stored data gives an empty log`() {
        assertEquals("", FailureLog.deserialize(null).serialize())
        assertEquals("", FailureLog.deserialize("garbage\nmore;garbage").serialize())
    }

    @Test
    fun `entries of pages no longer in the list are dropped`() {
        val log = FailureLog()
        val failure = PageFailure(FailureKind.OTHER, atMillis = 2)
        log.record(pages[0].url, PageFailure(FailureKind.OTHER, atMillis = 1))
        log.record(pages[1].url, failure)
        assertTrue(log.retainOnly(listOf(pages[1])))
        assertEquals(listOf(null, failure, null), log.failures())
    }

    @Test
    fun `webview error codes map to error types`() {
        // Values as documented for android.webkit.WebViewClient.ERROR_*.
        assertEquals(FailureKind.CONNECTION, FailureKind.fromWebViewError(-2)) // HOST_LOOKUP
        assertEquals(FailureKind.CONNECTION, FailureKind.fromWebViewError(-6)) // CONNECT
        assertEquals(FailureKind.CONNECTION, FailureKind.fromWebViewError(-8)) // TIMEOUT
        assertEquals(FailureKind.CERTIFICATE, FailureKind.fromWebViewError(-11)) // FAILED_SSL_HANDSHAKE
        assertEquals(FailureKind.OTHER, FailureKind.fromWebViewError(-14)) // FILE_NOT_FOUND
        assertEquals(FailureKind.OTHER, FailureKind.fromWebViewError(-1)) // UNKNOWN
    }
}
