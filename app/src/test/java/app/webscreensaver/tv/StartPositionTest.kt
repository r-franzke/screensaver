package app.webscreensaver.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StartPositionTest {

    private val a = PageEntry("https://a.example/")
    private val b = PageEntry("https://b.example/?token=x")
    private val c = PageEntry("https://c.example/")
    private val pages = listOf(a, b, c)

    private fun PageEntry.off() = copy(enabled = false)

    @Test
    fun `continues with the page after the last shown one and wraps around`() {
        assertEquals(c, StartPosition.next(pages, lastShownKey = UrlKey.of(b.url)))
        assertEquals(a, StartPosition.next(pages, lastShownKey = UrlKey.of(c.url)))
    }

    @Test
    fun `starts at the first page when nothing was shown yet or the page was removed`() {
        assertEquals(a, StartPosition.next(pages, lastShownKey = null))
        assertEquals(a, StartPosition.next(pages, lastShownKey = UrlKey.of("https://removed.example/")))
    }

    @Test
    fun `follows the page, not its position, when the list was reordered`() {
        assertEquals(b, StartPosition.next(listOf(c, a, b), lastShownKey = UrlKey.of(a.url)))
    }

    @Test
    fun `skips disabled pages`() {
        assertEquals(b, StartPosition.next(listOf(a.off(), b, c), lastShownKey = null))
        assertEquals(a, StartPosition.next(listOf(a, b, c.off()), lastShownKey = UrlKey.of(b.url)))
    }

    @Test
    fun `continues after the last shown page even if it is disabled now`() {
        assertEquals(c, StartPosition.next(listOf(a, b.off(), c), lastShownKey = UrlKey.of(b.url)))
    }

    @Test
    fun `the only enabled page follows itself`() {
        assertEquals(b, StartPosition.next(listOf(a.off(), b, c.off()), lastShownKey = UrlKey.of(b.url)))
    }

    @Test
    fun `a page listed twice does not keep the others from being shown`() {
        val lastA = UrlKey.of(a.url)
        assertEquals(b, StartPosition.next(listOf(a, a, b), lastA))
        assertEquals(b, StartPosition.next(listOf(a.off(), a, b), lastA))
        assertEquals(b, StartPosition.next(listOf(a, b, a), lastA))
    }

    @Test
    fun `nothing to show when there are no pages or all are disabled`() {
        assertNull(StartPosition.next(emptyList(), lastShownKey = UrlKey.of(a.url)))
        assertNull(StartPosition.next(pages.map { it.off() }, lastShownKey = null))
    }
}
