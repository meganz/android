package mega.privacy.android.feature.zipbrowser.presentation.preview.view

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.dialogs.PasswordInputDialog
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Asks for an archive's password when an entry is opened, never when it is listed: a zip's central
 * directory is readable without one, so prompting on open would be asking for no reason.
 *
 * @param isPasswordIncorrect true after a password was tried and rejected
 */
@Composable
internal fun ZipPasswordDialog(
    onPasswordEntered: (CharArray) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isPasswordIncorrect: Boolean = false,
) {
    var password by rememberSaveable { mutableStateOf("") }

    PasswordInputDialog(
        modifier = modifier
            .excludeWindowFromAutofill()
            .testTag(ZIP_PASSWORD_DIALOG_TAG),
        title = stringResource(sharedR.string.zip_browser_password_dialog_title),
        description = stringResource(sharedR.string.zip_browser_password_dialog_message),
        positiveButtonText = stringResource(sharedR.string.general_ok_only),
        onPositiveButtonClicked = { onPasswordEntered(password.toCharArray()) },
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
        inputValue = password,
        onValueChange = { password = it },
        errorText = stringResource(sharedR.string.zip_browser_password_dialog_error_incorrect)
            .takeIf { isPasswordIncorrect },
    )
}

/**
 * An archive password has nothing to do with the user's MEGA credentials, yet the field declares
 * itself a password, so password managers offer the account password. Compose's own view always
 * reports itself important for autofill, so the dialog's window root is excluded instead; this has
 * to run inside the dialog's composition to reach that window.
 */
private fun Modifier.excludeWindowFromAutofill(): Modifier = this then ExcludeWindowFromAutofillElement

private data object ExcludeWindowFromAutofillElement :
    ModifierNodeElement<ExcludeWindowFromAutofillNode>() {
    override fun create() = ExcludeWindowFromAutofillNode()

    override fun update(node: ExcludeWindowFromAutofillNode) = Unit
}

private class ExcludeWindowFromAutofillNode : Modifier.Node() {
    override fun onAttach() {
        requireView().rootView.importantForAutofill =
            View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
    }
}

internal const val ZIP_PASSWORD_DIALOG_TAG = "zip_entry_preview:password_dialog"
