package app.webscreensaver.tv

/** Validation of page URLs. Pure Kotlin, no Android types. */
object WebUrl {

    private val schemes = listOf("http://", "https://")

    /** Accepts only absolute http(s) URLs with a host and without whitespace. */
    fun isValid(url: String): Boolean = host(url) != null

    /** The host of an http(s) URL (no credentials, port, path or query), or null if invalid. */
    fun host(url: String): String? {
        val scheme = schemes.firstOrNull { url.startsWith(it, ignoreCase = true) } ?: return null
        if (url.any { it.isWhitespace() }) return null
        val rest = url.substring(scheme.length)
        val authority = rest.takeWhile { it != '/' && it != '?' && it != '#' }
        val hostAndPort = authority.substringAfterLast('@')
        val host = if (hostAndPort.startsWith("[")) {
            hostAndPort.substringAfter('[').substringBefore(']') // IPv6 literal
        } else {
            hostAndPort.substringBefore(':')
        }
        return host.ifEmpty { null }
    }
}
