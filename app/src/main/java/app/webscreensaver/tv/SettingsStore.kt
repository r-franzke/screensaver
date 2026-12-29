package app.webscreensaver.tv

import android.content.Context

data class SlideshowSettings(
    val pages: List<PageEntry>,
    /** Time on screen for pages without their own time. */
    val defaultMinutes: Int,
) {
    fun minutesFor(page: PageEntry): Int = page.minutes ?: defaultMinutes
}

/** Remembers which page was shown last (as a URL hash), so the next start continues after it. */
class LastShownStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("position", Context.MODE_PRIVATE)

    fun load(): String? = prefs.getString(KEY, null)

    fun save(url: String) {
        val key = UrlKey.of(url)
        if (key != load()) prefs.edit().putString(KEY, key).apply()
    }

    private companion object {
        const val KEY = "last_shown"
    }
}

/** SharedPreferences-backed settings. The URLs may contain private tokens: never log them. */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SlideshowSettings = SlideshowSettings(
        pages = loadPages(),
        defaultMinutes = Delay.sanitize(prefs.getInt(KEY_DELAY, Delay.DEFAULT_MINUTES)),
    )

    fun save(settings: SlideshowSettings) {
        prefs.edit()
            .putString(KEY_PAGES, PageList.serialize(settings.pages))
            .putInt(KEY_DELAY, Delay.sanitize(settings.defaultMinutes))
            .apply()
    }

    private fun loadPages(): List<PageEntry> {
        prefs.getString(KEY_PAGES, null)?.let { return PageList.deserialize(it) }
        // First start after updating from a version that stored one URL per line: convert once.
        val legacy = prefs.getString(KEY_LEGACY_URLS, null) ?: return emptyList()
        val pages = PageList.fromLegacyText(legacy)
        prefs.edit().putString(KEY_PAGES, PageList.serialize(pages)).remove(KEY_LEGACY_URLS).apply()
        return pages
    }

    private companion object {
        const val PREFS_NAME = "settings"
        const val KEY_PAGES = "pages"
        const val KEY_LEGACY_URLS = "urls"
        const val KEY_DELAY = "delay_minutes"
    }
}
