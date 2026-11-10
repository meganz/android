package mega.privacy.android.feature.chat.sharedfiles.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Asks the user to confirm the removal of the selected file messages from the chat.
 *
 * @param count Number of messages to remove.
 * @param onConfirm Called when the user confirms the removal.
 * @param onDismiss Called when the dialog is dismissed without removing anything.
 * @param modifier [Modifier]
 */
@Composable
internal fun RemoveSharedFilesDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicDialog(
        modifier = modifier.testTag(REMOVE_SHARED_FILES_DIALOG_TAG),
        description = pluralStringResource(
            sharedR.plurals.chat_shared_files_remove_confirmation,
            count,
            count,
        ),
        positiveButtonText = stringResource(sharedR.string.general_remove),
        onPositiveButtonClicked = onConfirm,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

internal const val REMOVE_SHARED_FILES_DIALOG_TAG = "remove_shared_files_dialog:dialog"

@CombinedThemePreviews
@Composable
private fun RemoveSharedFilesDialogPreview() {
    AndroidThemeForPreviews {
        RemoveSharedFilesDialog(
            count = 3,
            onConfirm = {},
            onDismiss = {},
        )
    }
}
