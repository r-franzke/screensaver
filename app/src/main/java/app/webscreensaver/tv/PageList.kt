package app.webscreensaver.tv

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** One configured page. */
data class PageEntry(
    val url: String,
    /** Load the page fresh before each showing instead of keeping it running in the background. */
    val reloadBeforeShowing: Boolean = false,
    /** Optional; empty if the user gave none. */
    val name: String = "",
    /** Disabled pages keep their settings but are never loaded or shown. */
    val enabled: Boolean = true,
    /** Time on screen, or null for the default time. */
    val minutes: Int? = null,
) {
    /** What the settings call this page. */
    val title: String get() = name.ifEmpty { url }
}

/** Storage format and editing of the page list. */
object PageList {

    private const val URL = "url"
    private const val RELOAD = "reload"
    private const val NAME = "name"
    private const val ENABLED = "enabled"
    private const val MINUTES = "minutes"

    fun serialize(pages: List<PageEntry>): String {
        val array = JSONArray()
        pages.forEach { page ->
            val json = JSONObject()
                .put(URL, page.url)
                .put(RELOAD, page.reloadBeforeShowing)
                .put(NAME, page.name)
                .put(ENABLED, page.enabled)
            page.minutes?.let { json.put(MINUTES, it) }
            array.put(json)
        }
        return array.toString()
    }

    /** Reads back what [serialize] stored; skips anything unreadable instead of failing. */
    fun deserialize(stored: String): List<PageEntry> {
        val array = try {
            JSONArray(stored)
        } catch (e: JSONException) {
            return emptyList()
        }
        return (0 until array.length()).mapNotNull { index ->
            val json = array.optJSONObject(index) ?: return@mapNotNull null
            val url = json.optString(URL)
            if (!WebUrl.isValid(url)) return@mapNotNull null
            PageEntry(
                url = url,
                reloadBeforeShowing = json.optBoolean(RELOAD, false),
                name = json.optString(NAME),
                enabled = json.optBoolean(ENABLED, true),
                minutes = json.optInt(MINUTES).takeIf { Delay.isValid(it) },
            )
        }
    }

    /** The format of versions up to 1.1 with a text field: one URL per line, `!` in front means reload. */
    fun fromLegacyText(text: String): List<PageEntry> = text.lines().mapNotNull { rawLine ->
        val line = rawLine.trim()
        val url = line.removePrefix("!").trim()
        if (WebUrl.isValid(url)) PageEntry(url, reloadBeforeShowing = line.startsWith("!")) else null
    }

    /** Replaces the page at [index] by [page], optionally moving it to [newIndex]. */
    fun replace(pages: List<PageEntry>, index: Int, page: PageEntry, newIndex: Int = index): List<PageEntry> {
        val others = pages.toMutableList().apply { removeAt(index) }
        others.add(newIndex.coerceIn(0, others.size), page)
        return others
    }
}
