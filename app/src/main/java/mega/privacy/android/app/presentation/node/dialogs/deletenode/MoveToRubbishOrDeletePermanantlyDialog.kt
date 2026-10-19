package mega.privacy.android.app.presentation.node.dialogs.deletenode

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import mega.privacy.android.app.R
import mega.privacy.android.app.utils.AlertsAndWarnings.showOverDiskQuotaPaywallWarning
import mega.privacy.android.core.nodecomponents.dialog.delete.MoveToRubbishOrDeleteNodeDialogViewModel
import mega.privacy.android.shared.original.core.ui.controls.dialogs.MegaAlertDialog
import mega.privacy.android.shared.original.core.ui.preview.BooleanProvider
import mega.privacy.android.shared.original.core.ui.preview.CombinedTextAndThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.resources.R as sharedR


/**
 * Dialog to Move node to rubbish or delete a node
 * @param modifier [Modifier]
 * @param nodesList List of nodes
 * @param isNodeInRubbish is current node is in rubbish
 * @param onDismiss dismiss callback of dialog
 * @param viewModel [MoveToRubbishOrDeleteNodeDialog]
 */
@Composable
fun MoveToRubbishOrDeleteNodeDialog(
    nodesList: List<Long>,
    isNodeInRubbish: Boolean = false,
    viewModel: MoveToRubbishOrDeleteNodeDialogViewModel = hiltViewModel(),
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val message = when {
        isNodeInRubbish -> stringResource(id = R.string.confirmation_delete_from_mega)
        else -> stringResource(id = R.string.confirmation_move_to_rubbish)
    }
    val positiveText = if (isNodeInRubbish) {
        stringResource(id = R.string.rubbish_bin_delete_confirmation_dialog_button_delete)
    } else {
        stringResource(id = R.string.general_move)
    }

    EventEffect(
        event = uiState.moveToRubbishConfirmedEvent,
        onConsumed = viewModel::onMoveToRubbishConfirmedEventConsumed,
        action = onDismiss,
    )

    EventEffect(
        event = uiState.overDiskQuotaPaywallEvent,
        onConsumed = viewModel::onOverDiskQuotaPaywallEventConsumed,
    ) {
        onDismiss()
        showOverDiskQuotaPaywallWarning(context)
    }

    MoveToRubbishOrDeleteNodeDialogBody(
        message = message,
        positiveText = positiveText,
        onPositiveButtonClicked = {
            if (isNodeInRubbish) {
                viewModel.deleteNodes(nodesList)
                onDismiss()
            } else {
                viewModel.moveNodesToRubbishBin(nodesList)
            }
        },
        onNegativeButtonClicked = {
            onDismiss()
        },
    )
}

@Composable
private fun MoveToRubbishOrDeleteNodeDialogBody(
    message: String,
    positiveText: String,
    onPositiveButtonClicked: () -> Unit,
    onNegativeButtonClicked: () -> Unit,
) {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        MegaAlertDialog(
            text = message,
            confirmButtonText = positiveText,
            cancelButtonText = stringResource(id = sharedR.string.general_dialog_cancel_button),
            onConfirm = onPositiveButtonClicked,
            onDismiss = onNegativeButtonClicked
        )
    }
}

@CombinedTextAndThemePreviews
@Composable
private fun MoveToRubbishOrDeleteNodeDialogBodyPreview(
    @PreviewParameter(BooleanProvider::class) isNodeInRubbish: Boolean,
) {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        MoveToRubbishOrDeleteNodeDialogBody(
            message = stringResource(id = R.string.confirmation_delete_from_mega),
            positiveText = stringResource(id = R.string.rubbish_bin_delete_confirmation_dialog_button_delete),
            onPositiveButtonClicked = {},
            onNegativeButtonClicked = {}
        )
    }
}