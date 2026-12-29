package app.webscreensaver.tv

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.text.format.DateUtils
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import java.util.Locale

/**
 * Settings: page list, default time and updates. Every change is saved immediately.
 * Also opened from the system screensaver settings.
 */
class SettingsActivity : Activity() {

    private lateinit var store: SettingsStore
    private lateinit var settings: SlideshowSettings
    private lateinit var pageRows: LinearLayout
    private lateinit var delayField: EditText
    private lateinit var delayError: TextView
    private lateinit var failureStore: FailureStore
    private lateinit var updateText: TextView
    private var pageDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        store = SettingsStore(this)
        settings = store.load()
        pageRows = findViewById(R.id.pages)
        delayField = findViewById(R.id.delay)
        delayError = findViewById(R.id.delay_error)
        failureStore = FailureStore(this)
        updateText = findViewById(R.id.update_status)

        findViewById<TextView>(R.id.delay_label).text =
            getString(R.string.delay_label, Delay.MIN_MINUTES, Delay.MAX_MINUTES)
        showDefaultTime()
        delayField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable) = checkDefaultTime()
        })
        delayField.setOnFocusChangeListener { _, focused -> if (!focused) saveDefaultTime() }

        findViewById<Button>(R.id.add_page).setOnClickListener { addPage() }
        showPages()

        val checkButton = findViewById<Button>(R.id.check_updates)
        if (Updater.isAvailable) {
            checkButton.setOnClickListener {
                checkButton.isEnabled = false
                updateText.setText(R.string.update_checking)
                Updater.checkNow(this) {
                    checkButton.isEnabled = true
                    showUpdateStatus()
                }
            }
        } else {
            checkButton.visibility = View.GONE
        }

        findViewById<Button>(R.id.start_slideshow).setOnClickListener {
            startActivity(
                Intent(this, SlideshowActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }
    }

    override fun onResume() {
        super.onResume()
        reloadSettings()
        showPages() // load errors may have changed
        showUpdateStatus()
    }

    override fun onPause() {
        saveDefaultTime()
        super.onPause()
    }

    /** The system screensaver settings can open a second instance of this screen: never save over its changes. */
    private fun reloadSettings() {
        val stored = store.load()
        if (stored != settings) {
            pageDialog?.dismiss() // it refers to a position in the old list
            settings = stored
        }
        if (Delay.parse(delayField.text.toString()) != settings.defaultMinutes) showDefaultTime()
    }

    private fun showDefaultTime() = delayField.setText(String.format(Locale.ROOT, "%d", settings.defaultMinutes))

    override fun onDestroy() {
        pageDialog?.dismiss()
        super.onDestroy()
    }

    private fun showUpdateStatus() {
        val installed = getString(R.string.update_installed, BuildConfig.VERSION_NAME)
        if (!Updater.isAvailable) {
            updateText.text = getString(R.string.update_line, installed, getString(R.string.update_unavailable))
            return
        }
        val status = Updater.status(this)
        val time = formatTime(status.lastCheckMillis)
        val detail = when (status.state) {
            Updater.State.NEVER_CHECKED -> getString(R.string.update_never_checked)
            Updater.State.UP_TO_DATE -> getString(R.string.update_up_to_date, time)
            Updater.State.DOWNLOADED -> getString(R.string.update_downloaded, status.version)
            Updater.State.FAILED -> getString(R.string.update_failed, time)
        }
        updateText.text = getString(R.string.update_line, installed, detail)
    }

    private fun formatTime(millis: Long): String = DateUtils.formatDateTime(
        this,
        millis,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL,
    )

    // --- Pages --------------------------------------------------------------------------------

    private fun savePages(pages: List<PageEntry>) {
        settings = settings.copy(pages = pages)
        store.save(settings)
        failureStore.retainOnly(pages)
        showPages()
    }

    private fun addPage() {
        saveDefaultTime()
        pageDialog = PageDialog(this, settings.defaultMinutes).add { page ->
            savePages(settings.pages + page)
            focusPage(settings.pages.lastIndex)
        }
    }

    private fun editPage(index: Int) {
        saveDefaultTime()
        pageDialog = PageDialog(this, settings.defaultMinutes).edit(
            settings.pages[index],
            index,
            settings.pages.size,
            onSave = { page, newIndex ->
                savePages(PageList.replace(settings.pages, index, page, newIndex))
                focusPage(newIndex)
            },
            onDelete = {
                savePages(settings.pages.filterIndexed { i, _ -> i != index })
                focusPage(index.coerceAtMost(settings.pages.lastIndex))
            },
        )
    }

    private fun focusPage(index: Int) {
        val target = pageRows.getChildAt(index)?.findViewById<View>(R.id.page_edit) ?: findViewById(R.id.add_page)
        target.requestFocus()
    }

    /** Updates the existing rows in place, so the focus stays where it is. */
    private fun showPages() {
        val pages = settings.pages
        while (pageRows.childCount > pages.size) pageRows.removeViewAt(pageRows.childCount - 1)
        while (pageRows.childCount < pages.size) layoutInflater.inflate(R.layout.row_page, pageRows)
        val failures = failureStore.load()
        pages.forEachIndexed { index, page ->
            showPage(pageRows.getChildAt(index), index, page, failures.failureFor(page.url))
        }
        findViewById<View>(R.id.pages_none).visibility = if (pages.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun showPage(row: View, index: Int, page: PageEntry, failure: PageFailure?) {
        val edit = row.findViewById<View>(R.id.page_edit)
        edit.alpha = if (page.enabled) 1f else DISABLED_ALPHA
        edit.setOnClickListener { editPage(index) }

        row.findViewById<TextView>(R.id.page_title).text = page.title
        val time = if (page.minutes == null) {
            getString(R.string.page_minutes_default, settings.defaultMinutes)
        } else {
            getString(R.string.page_minutes, page.minutes)
        }
        row.findViewById<TextView>(R.id.page_detail).text =
            if (page.reloadBeforeShowing) getString(R.string.page_detail_reloads, time) else time

        val failureText = row.findViewById<TextView>(R.id.page_failure)
        if (failure != null && page.enabled) {
            failureText.text = getString(R.string.page_failure, describe(failure), formatTime(failure.atMillis))
            failureText.visibility = View.VISIBLE
        } else {
            failureText.visibility = View.GONE
        }

        val switch = row.findViewById<Switch>(R.id.page_enabled)
        switch.setOnCheckedChangeListener(null)
        switch.isChecked = page.enabled
        switch.contentDescription = getString(R.string.page_enabled, page.title)
        switch.setOnCheckedChangeListener { _, checked ->
            savePages(PageList.replace(settings.pages, index, page.copy(enabled = checked)))
        }
    }

    private fun describe(failure: PageFailure): String = when (failure.kind) {
        FailureKind.CONNECTION -> getString(R.string.status_connection)
        FailureKind.HTTP -> getString(R.string.status_http, failure.httpStatus)
        FailureKind.CERTIFICATE -> getString(R.string.status_certificate)
        FailureKind.OTHER -> getString(R.string.status_other)
    }

    // --- Default time -------------------------------------------------------------------------

    /** Shows an error while the field is invalid; the last valid time stays in use. */
    private fun checkDefaultTime() {
        delayError.text =
            getString(R.string.error_delay, Delay.MIN_MINUTES, Delay.MAX_MINUTES, settings.defaultMinutes)
        val valid = Delay.parse(delayField.text.toString()) != null
        delayError.visibility = if (valid) View.GONE else View.VISIBLE
    }

    /** Called when leaving the field or the screen, not while typing: "15" may be a half-typed "150". */
    private fun saveDefaultTime() {
        val minutes = Delay.parse(delayField.text.toString()) ?: return
        if (minutes == settings.defaultMinutes) return
        settings = settings.copy(defaultMinutes = minutes)
        store.save(settings)
        showPages()
    }

    private companion object {
        const val DISABLED_ALPHA = 0.5f
    }
}
