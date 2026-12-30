package grocery.shopping.data

import android.content.Context
import android.view.LayoutInflater
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import grocery.shopping.R
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

// Universal Material 3 naming dialog used across shopping lists and recipes
suspend fun showNameInputDialog(
    context: Context,
    title: String,
    hint: String,
    defaultName: String,
    initialName: String = ""
): String = suspendCancellableCoroutine { continuation ->
    val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_name_input, null)
    val inputLayout = dialogView.findViewById<TextInputLayout>(R.id.name_input_layout)
    val inputField = dialogView.findViewById<TextInputEditText>(R.id.name_input_edit_text)

    inputLayout.hint = hint
    if (initialName.isNotBlank()) {
        inputField.setText(initialName)
        inputField.setSelection(initialName.length)
    }

    var resumed = false
    fun resumeOnce(value: String) {
        if (!resumed && continuation.isActive) {
            resumed = true
            continuation.resume(value)
        }
    }

    val dialog = MaterialAlertDialogBuilder(context)
        .setTitle(title)
        .setView(dialogView)
        .setPositiveButton(context.getString(R.string.save_button_text)) { _, _ ->
            val name = inputField.text?.toString()?.trim().orEmpty()
            resumeOnce(name.ifBlank { defaultName })
        }
        .setNegativeButton(context.getString(R.string.cancel)) { d, _ ->
            resumeOnce(UNNAMED_LIST)
            d.dismiss()
        }
        .setOnCancelListener {
            resumeOnce(UNNAMED_LIST)
        }
        .create()

    inputField.setOnEditorActionListener { _, actionId, _ ->
        if (actionId == EditorInfo.IME_ACTION_DONE) {
            val name = inputField.text?.toString()?.trim().orEmpty()
            resumeOnce(name.ifBlank { defaultName })
            dialog.dismiss()
            true
        } else {
            false
        }
    }

    dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)

    continuation.invokeOnCancellation {
        if (dialog.isShowing) {
            dialog.dismiss()
        }
    }

    dialog.show()
    inputField.requestFocus()
}

// Shopping list naming dialog
suspend fun choosingListNameInDialog(
    context: Context,
    initialName: String = ""
): String = showNameInputDialog(
    context = context,
    title = context.getString(R.string.dialog_list_name_title),
    hint = context.getString(R.string.dialog_list_name_hint),
    defaultName = context.getString(R.string.default_list_name),
    initialName = initialName
)

// Recipe naming dialog (and customizable for creating a new list from a recipe)
suspend fun choosingRecipeNameInDialog(
    context: Context,
    initialName: String = "",
    title: String = context.getString(R.string.dialog_recipe_name_title),
    hint: String = context.getString(R.string.dialog_recipe_name_hint),
    defaultName: String = context.getString(R.string.default_recipe_name)
): String = showNameInputDialog(
    context = context,
    title = title,
    hint = hint,
    defaultName = defaultName,
    initialName = initialName
)
