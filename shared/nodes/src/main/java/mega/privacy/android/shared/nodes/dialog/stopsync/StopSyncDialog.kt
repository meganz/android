package mega.privacy.android.shared.nodes.dialog.stopsync

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.shared.resources.R as sharedR

@Composable
internal fun StopSyncDialog(
    syncId: Long,
    onDismiss: () -> Unit,
    viewModel: StopSyncDialogViewModel = hiltViewModel(),
) {
    StopSyncConfirmDialog(
        onConfirm = {
            viewModel.stopSync(syncId)
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}

@Composable
internal fun StopSyncConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BasicDialog(
        modifier = Modifier.testTag(STOP_SYNC_CONFIRM_DIALOG_TEST_TAG),
        title = stringResource(id = sharedR.string.sync_stop_sync_confirm_dialog_title),
        description = stringResource(id = sharedR.string.sync_stop_sync_confirm_dialog_message),
        positiveButtonText = stringResource(id = sharedR.string.sync_stop_sync_button),
        onPositiveButtonClicked = onConfirm,
        negativeButtonText = stringResource(id = sharedR.string.general_dialog_cancel_button),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

@CombinedThemePreviews
@Composable
private fun StopSyncConfirmDialogPreview() {
    AndroidThemeForPreviews {
        StopSyncConfirmDialog(
            onConfirm = {},
            onDismiss = {},
        )
    }
}

internal const val STOP_SYNC_CONFIRM_DIALOG_TEST_TAG = "sync:stop_sync:confirm_dialog"
