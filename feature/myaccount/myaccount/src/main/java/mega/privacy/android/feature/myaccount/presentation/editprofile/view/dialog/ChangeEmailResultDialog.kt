package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.exception.ChangeEmailException
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Dialog that shows the result of a request to change the email address of the account.
 *
 * @param result result of the request. On success, the value is the new email address.
 * @param onDismiss
 * @param modifier
 */
@Composable
internal fun ChangeEmailResultDialog(
    result: Result<String>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (title, message) = changeEmailResultTexts(result.exceptionOrNull())
    BasicDialog(
        modifier = modifier.testTag(CHANGE_EMAIL_RESULT_DIALOG_TAG),
        title = stringResource(title),
        description = stringResource(message),
        positiveButtonText = stringResource(sharedR.string.general_ok),
        onPositiveButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

/**
 * Returns the string resource IDs of the title and the message for [exception]. A null
 * [exception] means that the request succeeded.
 */
private fun changeEmailResultTexts(exception: Throwable?): Pair<Int, Int> = when (exception) {
    null -> sharedR.string.edit_profile_email_verification_title to
            sharedR.string.edit_profile_email_verification_message

    is ChangeEmailException.EmailInUse -> sharedR.string.edit_profile_email_verification_title to
            sharedR.string.edit_profile_email_already_in_use_message

    is ChangeEmailException.AlreadyRequested -> sharedR.string.edit_profile_email_verification_title to
            sharedR.string.edit_profile_email_change_already_requested_message

    is ChangeEmailException.TooManyAttemptsException -> sharedR.string.edit_profile_email_verification_title to
            sharedR.string.resend_signup_link_error

    else -> sharedR.string.general_error_word to sharedR.string.general_text_error
}

@CombinedThemePreviews
@Composable
private fun ChangeEmailResultDialogPreview() {
    AndroidThemeForPreviews {
        ChangeEmailResultDialog(result = Result.success("alice@example.com"), onDismiss = {})
    }
}

internal const val CHANGE_EMAIL_RESULT_DIALOG_TAG = "change_email_result_dialog"
