package app.webscreensaver.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class PageListTest {

    private val a = PageEntry("https://a.example/")
    private val b = PageEntry("https://b.example/?t=1", reloadBeforeShowing = true)
    private val c = PageEntry("http://c.example", name = "Wetter \"heute\"\n☀", enabled = false, minutes = 10)

    @Test
    fun `serialize and deserialize keep every setting of every page`() {
        val pages = listOf(a, b, c)
        assertEquals(pages, PageList.deserialize(PageList.serialize(pages)))
        assertEquals(emptyList<PageEntry>(), PageList.deserialize(PageList.serialize(emptyList())))
    }

    @Test
    fun `only the url is required, everything else has a default`() {
        assertEquals(listOf(a), PageList.deserialize("""[{"url":"https://a.example/"}]"""))
    }

    @Test
    fun `damaged stored data never crashes and keeps the readable pages`() {
        assertEquals(emptyList<PageEntry>(), PageList.deserialize("garbage"))
        assertEquals(
            listOf(a),
            PageList.deserialize("""[7, {"name":"no url"}, {"url":"ftp://x"}, {"url":"https://a.example/","minutes":999}]"""),
        )
    }

    @Test
    fun `migrates the old one-url-per-line format`() {
        val old = "! https://b.example/?t=1\nhttps://a.example/\n\n!https://d.example/ \r\nnonsense\n"
        assertEquals(
            listOf(
                PageEntry("https://b.example/?t=1", reloadBeforeShowing = true, enabled = true, minutes = null),
                a,
                PageEntry("https://d.example/", reloadBeforeShowing = true),
            ),
            PageList.fromLegacyText(old),
        )
        assertEquals(emptyList<PageEntry>(), PageList.fromLegacyText(""))
    }

    @Test
    fun `replacing a page can move it and stays inside the list`() {
        val edited = b.copy(name = "B")
        assertEquals(listOf(a, edited, c), PageList.replace(listOf(a, b, c), 1, edited, newIndex = 1))
        assertEquals(listOf(edited, a, c), PageList.replace(listOf(a, b, c), 1, edited, newIndex = 0))
        assertEquals(listOf(a, c, edited), PageList.replace(listOf(a, b, c), 1, edited, newIndex = 9))
    }

    @Test
    fun `title is the name, or the url without one`() {
        assertEquals("https://a.example/", a.title)
        assertEquals("Weather", a.copy(name = "Weather").title)
    }

    @Test
    fun `each page is shown for its own time or the default`() {
        val settings = SlideshowSettings(listOf(a, c), defaultMinutes = 7)
        assertEquals(7, settings.minutesFor(a))
        assertEquals(10, settings.minutesFor(c))
    }
}
