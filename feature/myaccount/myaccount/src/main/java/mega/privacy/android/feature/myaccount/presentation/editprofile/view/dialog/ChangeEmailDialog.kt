package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import android.util.Patterns
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import mega.android.core.ui.components.dialogs.BasicInputDialog
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.sharedcomponents.text.TextChangeEffect
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Dialog to change the email address of the account.
 *
 * The dialog shows an error when the new email address is empty, is the same as [email] or does
 * not have a valid format. It calls [onConfirm] only for a valid new email address. The caller
 * must dismiss the dialog after [onConfirm].
 *
 * @param email current email address, set and selected in the field when the dialog opens.
 * @param onConfirm invoked with the new email address.
 * @param onDismiss invoked when the dialog is cancelled or dismissed.
 * @param modifier
 */
@Composable
internal fun ChangeEmailDialog(
    email: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberTextFieldState(email, TextRange(0, email.length))
    var error by rememberSaveable { mutableStateOf<Int?>(null) }

    TextChangeEffect(state) {
        if (it.length > MAX_EMAIL_LENGTH) {
            state.edit { replace(MAX_EMAIL_LENGTH, length, "") }
        }
        error = null
    }

    BasicInputDialog(
        modifier = modifier.testTag(CHANGE_EMAIL_DIALOG_TAG),
        title = stringResource(sharedR.string.general_change_email_address),
        state = state,
        inputLabel = stringResource(sharedR.string.email_text),
        errorText = error?.let { stringResource(it) },
        keyboardType = KeyboardType.Email,
        capitalization = KeyboardCapitalization.None,
        positiveButtonText = stringResource(sharedR.string.general_action_save),
        onPositiveButtonClicked = {
            val newEmail = state.text.toString()
            error = when {
                newEmail.isEmpty() -> sharedR.string.edit_profile_enter_email_error
                newEmail == email -> sharedR.string.edit_profile_same_email_error
                !Patterns.EMAIL_ADDRESS.matcher(newEmail).matches() ->
                    sharedR.string.edit_profile_invalid_email_error

                else -> null
            }
            if (error == null) onConfirm(newEmail)
        },
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

@CombinedThemePreviews
@Composable
private fun ChangeEmailDialogPreview() {
    AndroidThemeForPreviews {
        ChangeEmailDialog(
            email = "alice@example.com",
            onConfirm = {},
            onDismiss = {},
        )
    }
}

/**
 * Maximum length of the email address, in characters
 */
internal const val MAX_EMAIL_LENGTH = 190

internal const val CHANGE_EMAIL_DIALOG_TAG = "change_email_dialog"
