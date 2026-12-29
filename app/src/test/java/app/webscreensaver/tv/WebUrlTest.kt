package app.webscreensaver.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebUrlTest {

    @Test
    fun `accepts http and https in any letter case, with port, credentials and ip`() {
        listOf(
            "HTTPS://EXAMPLE.COM",
            "http://localhost:8080/dash",
            "https://user:pass@host.example/",
            "http://192.168.1.10/",
            "https://[::1]:8443/",
            "https://host.example?token=abc",
        ).forEach { assertTrue(it, WebUrl.isValid(it)) }
    }

    @Test
    fun `rejects other schemes, missing host and whitespace`() {
        listOf(
            "file:///sdcard/x.html",
            "about:blank",
            "https:/missing-slash.example",
            "https:///path",
            "http://?q",
            "https://exa mple.com",
            "https://a.example\nhttps://b.example",
            "www.example.com",
            "",
        ).forEach { assertFalse(it, WebUrl.isValid(it)) }
    }

    @Test
    fun `host leaves out credentials, port, path and query`() {
        assertEquals("b.example", WebUrl.host("https://user:pw@b.example:8443/x?token=secret"))
        assertNull(WebUrl.host("ftp://b.example"))
    }
}
