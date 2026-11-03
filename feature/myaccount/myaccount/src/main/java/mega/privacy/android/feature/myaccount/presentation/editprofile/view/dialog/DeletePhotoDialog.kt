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
 * Dialog that asks the user to confirm the deletion of the profile picture.
 *
 * @param onConfirm
 * @param onDismiss
 * @param modifier
 */
@Composable
internal fun DeletePhotoDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicDialog(
        modifier = modifier.testTag(DELETE_PHOTO_DIALOG_TAG),
        description = stringResource(sharedR.string.edit_profile_delete_photo_message),
        positiveButtonText = stringResource(sharedR.string.edit_profile_delete_photo_button),
        onPositiveButtonClicked = onConfirm,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

@CombinedThemePreviews
@Composable
private fun DeletePhotoDialogPreview() {
    AndroidThemeForPreviews {
        DeletePhotoDialog(onConfirm = {}, onDismiss = {})
    }
}

internal const val DELETE_PHOTO_DIALOG_TAG = "delete_photo_dialog"
