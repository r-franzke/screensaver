package app.webscreensaver.tv

import android.app.Activity
import android.app.AlertDialog
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView

/** Dialog to add or edit one page. Nothing changes until "Save" is pressed with valid fields. */
class PageDialog(private val activity: Activity, private val defaultMinutes: Int) {

    private val view = View.inflate(activity, R.layout.dialog_page, null)
    private val urlField: EditText = view.findViewById(R.id.edit_url)
    private val nameField: EditText = view.findViewById(R.id.edit_name)
    private val timeField: EditText = view.findViewById(R.id.edit_time)
    private val reloadBox: CheckBox = view.findViewById(R.id.edit_reload)

    init {
        view.findViewById<TextView>(R.id.edit_time_label).text =
            activity.getString(R.string.page_time, Delay.MIN_MINUTES, Delay.MAX_MINUTES, defaultMinutes)
        view.findViewById<TextView>(R.id.edit_time_error).text =
            activity.getString(R.string.error_time, Delay.MIN_MINUTES, Delay.MAX_MINUTES)
    }

    fun add(onSave: (PageEntry) -> Unit): AlertDialog {
        view.findViewById<View>(R.id.edit_existing).visibility = View.GONE
        return show(R.string.page_add, PageEntry(url = ""), onSave)
    }

    /** [onSave] gets the edited page and its new position. */
    fun edit(
        page: PageEntry,
        index: Int,
        pageCount: Int,
        onSave: (PageEntry, Int) -> Unit,
        onDelete: () -> Unit,
    ): AlertDialog {
        urlField.setText(page.url)
        nameField.setText(page.name)
        timeField.setText(page.minutes?.toString().orEmpty())
        reloadBox.isChecked = page.reloadBeforeShowing

        var position = index
        val positionText = view.findViewById<TextView>(R.id.edit_position)
        val up = view.findViewById<Button>(R.id.edit_move_up)
        val down = view.findViewById<Button>(R.id.edit_move_down)
        fun showPosition() {
            positionText.text = activity.getString(R.string.page_position, position + 1, pageCount)
            // Move the focus before disabling a button, so it does not jump elsewhere.
            up.isEnabled = up.isEnabled || position > 0
            down.isEnabled = down.isEnabled || position < pageCount - 1
            if (position == 0 && up.isFocused) down.requestFocus()
            if (position == pageCount - 1 && down.isFocused) up.requestFocus()
            up.isEnabled = position > 0
            down.isEnabled = position < pageCount - 1
        }
        showPosition()
        up.setOnClickListener { position--; showPosition() }
        down.setOnClickListener { position++; showPosition() }

        val dialog = show(R.string.page_edit, page) { onSave(it, position) }
        var confirmation: AlertDialog? = null
        dialog.setOnDismissListener { confirmation?.dismiss() }
        view.findViewById<Button>(R.id.edit_delete).setOnClickListener {
            confirmation = AlertDialog.Builder(activity)
                .setTitle(R.string.page_delete_confirm)
                .setMessage(page.title)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete) { _, _ ->
                    dialog.dismiss()
                    onDelete()
                }
                .show()
        }
        return dialog
    }

    private fun show(title: Int, original: PageEntry, onSave: (PageEntry) -> Unit): AlertDialog {
        val dialog = AlertDialog.Builder(activity)
            .setTitle(title)
            .setView(view)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save, null)
            .create()
        // Keep "Save" reachable above the on-screen keyboard.
        // When editing, it opens only on request: it would cover the move and delete buttons.
        val keyboard = if (original.url.isEmpty()) 0 else WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or keyboard)
        dialog.show()
        // Set after show(): a listener passed to the builder would always close the dialog.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            validate(original)?.let {
                dialog.dismiss()
                onSave(it)
            }
        }
        return dialog
    }

    /** The page as entered, or null after showing what is wrong. */
    private fun validate(original: PageEntry): PageEntry? {
        val url = urlField.text.toString().trim()
        val timeText = timeField.text.toString()
        val minutes = Delay.parse(timeText)
        val urlOk = WebUrl.isValid(url)
        val timeOk = timeText.isBlank() || minutes != null
        view.findViewById<View>(R.id.edit_url_error).visibility = if (urlOk) View.GONE else View.VISIBLE
        view.findViewById<View>(R.id.edit_time_error).visibility = if (timeOk) View.GONE else View.VISIBLE
        if (!urlOk) urlField.requestFocus() else if (!timeOk) timeField.requestFocus()
        if (!urlOk || !timeOk) return null
        return original.copy(
            url = url,
            name = nameField.text.toString().trim(),
            minutes = minutes,
            reloadBeforeShowing = reloadBox.isChecked,
        )
    }
}
