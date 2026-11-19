package mega.privacy.android.app.presentation.transfers.view.sheet

import android.net.Uri
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mega.privacy.android.app.presentation.transfers.model.completed.CompletedTransferActionsViewModel
import mega.privacy.android.domain.entity.transfer.CompletedTransfer
import mega.privacy.android.navigation.contract.NavigationHandler

/**
 * The Transfers actions sheet for a completed transfer that is not a row of the Transfers table.
 * Clear goes to [onClear], so the caller removes the row from its own list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CompletedTransferActionsSheetHost(
    completedTransfer: CompletedTransfer,
    fileTypeResId: Int?,
    previewUri: Uri?,
    navigationHandler: NavigationHandler?,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val viewModel = hiltViewModel<CompletedTransferActionsViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(completedTransfer.id) {
        // The callers are syncs, whose uploads keep the user's own local file.
        viewModel.checkCompletedTransferActions(completedTransfer, openUploadsFromLocalFile = true)
    }
    CompletedTransferActionsBottomSheet(
        completedTransfer = completedTransfer,
        fileTypeResId = fileTypeResId,
        previewUri = previewUri,
        uiState = uiState,
        navigationHandler = navigationHandler,
        onOpenWith = viewModel::openWith,
        onShareLink = viewModel::shareLink,
        onClearTransfer = { onClear() },
        onViewInFolder = viewModel::onViewInFolder,
        onConsumeOpenWithEvent = viewModel::onConsumeOpenWithEvent,
        onConsumeShareLinkEvent = viewModel::onConsumeShareLinkEvent,
        onConsumeViewInFolder = viewModel::onConsumeViewInFolder,
        onDismissSheet = onDismiss,
        showTransferDirection = true,
    )
}
