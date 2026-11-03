package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Dialog that asks the user to confirm the removal of the phone number that is linked to the
 * account. To modify the phone number, the current phone number is removed first, so the same
 * dialog shows a different title and message.
 *
 * @param isModify true if the user modifies the phone number, false if the user removes it
 * @param onConfirm
 * @param onDismiss
 * @param modifier
 */
@Composable
internal fun RemovePhoneNumberDialog(
    isModify: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicDialog(
        modifier = modifier.testTag(REMOVE_PHONE_NUMBER_DIALOG_TAG),
        title = stringResource(
            if (isModify) sharedR.string.edit_profile_modify_phone_number_title
            else sharedR.string.edit_profile_remove_phone_number_title
        ),
        description = stringResource(
            if (isModify) sharedR.string.edit_profile_modify_phone_number_message
            else sharedR.string.edit_profile_remove_phone_number_message
        ),
        positiveButtonText = stringResource(sharedR.string.general_ok),
        onPositiveButtonClicked = onConfirm,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

@CombinedThemePreviews
@Composable
private fun RemovePhoneNumberDialogPreview() {
    AndroidThemeForPreviews {
        RemovePhoneNumberDialog(isModify = false, onConfirm = {}, onDismiss = {})
    }
}

@CombinedThemePreviews
@Composable
private fun ModifyPhoneNumberDialogPreview() {
    AndroidThemeForPreviews {
        RemovePhoneNumberDialog(isModify = true, onConfirm = {}, onDismiss = {})
    }
}

internal const val REMOVE_PHONE_NUMBER_DIALOG_TAG = "remove_phone_number_dialog"
