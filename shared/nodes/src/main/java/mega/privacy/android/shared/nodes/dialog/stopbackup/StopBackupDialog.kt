package mega.privacy.android.shared.nodes.dialog.stopbackup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.dialogs.BasicDialogButton
import mega.android.core.ui.components.dialogs.VERTICAL
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.shared.resources.R as sharedR

@Composable
internal fun StopBackupDialog(
    navKey: StopBackupDialogNavKey,
    onSelectDestination: (useCloudExplorerPicker: Boolean) -> Unit,
    onDismiss: () -> Unit,
    viewModel: StopBackupDialogViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // The dialog is composed but not resumed while a predictive back gesture previews it under
    // the picker, so the selection must be read only when the dialog is resumed.
    LifecycleResumeEffect(Unit) {
        viewModel.onShown(navKey)
        onPauseOrDispose { }
    }

    EventEffect(
        event = uiState.openPickerEvent,
        onConsumed = viewModel::onOpenPickerEventConsumed,
        action = onSelectDestination,
    )

    EventEffect(
        event = uiState.closeEvent,
        onConsumed = viewModel::onCloseEventConsumed,
        action = onDismiss,
    )

    if (!uiState.isSelectingDestination) {
        StopBackupConfirmationDialogBody(
            isDeconfigured = navKey.syncId == null,
            onMoveClicked = viewModel::onMoveClicked,
            onDeleteClicked = { viewModel.onDeleteClicked(navKey) },
            onDismiss = onDismiss,
        )
    }
}

/**
 * @param isDeconfigured True when no backup uses the folder any more, so that the text does not
 * offer to stop a backup.
 */
@Composable
internal fun StopBackupConfirmationDialogBody(
    onMoveClicked: () -> Unit,
    onDeleteClicked: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isDeconfigured: Boolean = false,
) {
    BasicDialog(
        modifier = modifier.testTag(STOP_BACKUP_CONFIRMATION_DIALOG_BODY_TEST_TAG),
        title = stringResource(
            id = if (isDeconfigured) {
                sharedR.string.sync_remove_backup_folder_confirm_dialog_title
            } else {
                sharedR.string.sync_stop_backup_confirm_dialog_title
            }
        ),
        description = stringResource(
            if (isDeconfigured) {
                sharedR.string.sync_remove_backup_folder_confirm_dialog_text
            } else {
                sharedR.string.sync_stop_backup_confirm_dialog_text
            }
        ),
        buttons = persistentListOf(
            BasicDialogButton(
                text = stringResource(sharedR.string.sync_stop_backup_confirm_dialog_move_cloud_drive),
                onClick = onMoveClicked,
            ),
            BasicDialogButton(
                text = stringResource(sharedR.string.sync_stop_backup_confirm_dialog_delete_permanently),
                onClick = onDeleteClicked,
            ),
            BasicDialogButton(
                text = stringResource(id = sharedR.string.general_dialog_cancel_button),
                onClick = onDismiss,
            ),
        ),
        onDismissRequest = onDismiss,
        buttonDirection = VERTICAL,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MegaText(
                text = stringResource(sharedR.string.sync_stop_backup_confirm_dialog_move_explanation),
                textColor = TextColor.Secondary,
                style = AppTheme.typography.bodyMedium,
            )
            MegaText(
                text = stringResource(sharedR.string.sync_stop_backup_confirm_dialog_delete_explanation),
                textColor = TextColor.Secondary,
                style = AppTheme.typography.bodyMedium,
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun StopBackupConfirmationDialogBodyPreview() {
    AndroidThemeForPreviews {
        StopBackupConfirmationDialogBody(
            onMoveClicked = {},
            onDeleteClicked = {},
            onDismiss = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun DeconfiguredBackupFolderDialogBodyPreview() {
    AndroidThemeForPreviews {
        StopBackupConfirmationDialogBody(
            onMoveClicked = {},
            onDeleteClicked = {},
            onDismiss = {},
            isDeconfigured = true,
        )
    }
}

internal const val STOP_BACKUP_CONFIRMATION_DIALOG_BODY_TEST_TAG =
    "stop_backup_confirmation_dialog:body"
