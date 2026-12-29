package app.webscreensaver.tv

import java.security.MessageDigest

/** Identifies a page by a hash of its URL, so stored data never contains a URL or token. */
object UrlKey {
    fun of(url: String): String =
        MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
}

/** Where the slideshow starts: after the page shown last time, so every page gets its turn. */
object StartPosition {

    /** The next enabled page after the last shown one (which may be disabled now), or null if there is none. */
    fun next(pages: List<PageEntry>, lastShownKey: String?): PageEntry? {
        val last = pages.indexOfFirst { UrlKey.of(it.url) == lastShownKey }
        val candidates = (pages.drop(last + 1) + pages.take(last + 1)).filter { it.enabled }
        // A page listed twice must not follow itself forever.
        return candidates.firstOrNull { it.url != pages.getOrNull(last)?.url } ?: candidates.firstOrNull()
    }
}
