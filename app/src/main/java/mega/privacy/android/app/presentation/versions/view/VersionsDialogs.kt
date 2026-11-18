package mega.privacy.android.app.presentation.versions.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.app.R
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Confirmation dialog to delete one or more previous versions of a file
 *
 * @param count Number of versions to delete
 * @param onConfirmClicked Called when the Delete button is clicked
 * @param onDismissRequest Called when the Cancel button is clicked or the dialog is dismissed
 * @param modifier [Modifier]
 */
@Composable
fun DeleteVersionsDialog(
    count: Int,
    onConfirmClicked: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicDialog(
        modifier = modifier.testTag(DELETE_VERSIONS_DIALOG_TAG),
        title = pluralStringResource(R.plurals.title_dialog_delete_version, count),
        description = if (count == 1) {
            stringResource(R.string.content_dialog_delete_version)
        } else {
            stringResource(R.string.content_dialog_delete_multiple_version, count)
        },
        positiveButtonText = stringResource(R.string.context_delete),
        onPositiveButtonClicked = onConfirmClicked,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismissRequest,
        onDismiss = onDismissRequest,
    )
}

/**
 * Dialog that tells the user that their access permission on the file is not sufficient to revert
 * a version, so the version can only be restored as a new file. Back press and a tap outside do not
 * dismiss it.
 *
 * @param onConfirmClicked Called when the Create new file button is clicked
 * @param onDismissRequest Called when the Cancel button is clicked
 * @param modifier [Modifier]
 */
@Composable
fun RevertVersionPermissionDialog(
    onConfirmClicked: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicDialog(
        modifier = modifier.testTag(REVERT_VERSION_PERMISSION_DIALOG_TAG),
        title = stringResource(R.string.permissions_error_label),
        description = stringResource(R.string.alert_not_enough_permissions_revert),
        positiveButtonText = stringResource(R.string.create_new_file_action),
        onPositiveButtonClicked = onConfirmClicked,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismissRequest,
        dismissOnClickOutside = false,
        dismissOnBackPress = false,
        onDismiss = onDismissRequest,
    )
}

/**
 * Confirmation dialog to delete all previous versions of a file
 *
 * @param onConfirmClicked Called when the Delete button is clicked
 * @param onDismissRequest Called when the Cancel button is clicked or the dialog is dismissed
 * @param modifier [Modifier]
 */
@Composable
fun DeleteVersionHistoryDialog(
    onConfirmClicked: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicDialog(
        modifier = modifier.testTag(DELETE_VERSION_HISTORY_DIALOG_TAG),
        title = stringResource(R.string.title_delete_version_history),
        description = stringResource(R.string.text_delete_version_history),
        positiveButtonText = stringResource(R.string.context_delete),
        onPositiveButtonClicked = onConfirmClicked,
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismissRequest,
        onDismiss = onDismissRequest,
    )
}

@CombinedThemePreviews
@Composable
private fun DeleteVersionsDialogSinglePreview() {
    AndroidThemeForPreviews {
        DeleteVersionsDialog(count = 1, onConfirmClicked = {}, onDismissRequest = {})
    }
}

@CombinedThemePreviews
@Composable
private fun DeleteVersionsDialogMultiplePreview() {
    AndroidThemeForPreviews {
        DeleteVersionsDialog(count = 3, onConfirmClicked = {}, onDismissRequest = {})
    }
}

@CombinedThemePreviews
@Composable
private fun RevertVersionPermissionDialogPreview() {
    AndroidThemeForPreviews {
        RevertVersionPermissionDialog(onConfirmClicked = {}, onDismissRequest = {})
    }
}

@CombinedThemePreviews
@Composable
private fun DeleteVersionHistoryDialogPreview() {
    AndroidThemeForPreviews {
        DeleteVersionHistoryDialog(onConfirmClicked = {}, onDismissRequest = {})
    }
}

internal const val DELETE_VERSIONS_DIALOG_TAG = "versions_dialogs:delete_versions"
internal const val REVERT_VERSION_PERMISSION_DIALOG_TAG = "versions_dialogs:revert_permission"
internal const val DELETE_VERSION_HISTORY_DIALOG_TAG = "versions_dialogs:delete_version_history"
