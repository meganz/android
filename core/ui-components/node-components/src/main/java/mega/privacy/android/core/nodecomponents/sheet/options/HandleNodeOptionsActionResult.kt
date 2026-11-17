package mega.privacy.android.core.nodecomponents.sheet.options

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import mega.android.core.ui.model.SnackbarAttributes
import mega.android.core.ui.model.SnackbarDuration
import mega.privacy.android.core.nodecomponents.action.HandleNodeOptionsActionEvent
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.action.rememberSingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.dialog.sharefolder.ShareFolderDialogNavKey
import mega.privacy.android.core.nodecomponents.dialog.sharefolder.ShareFolderDialogResult
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.queue.snackbar.rememberSnackBarQueue
import mega.privacy.android.navigation.destination.AddContactToShareNavKey
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.CopyNavKey
import mega.privacy.android.navigation.destination.CopyResult
import mega.privacy.android.navigation.destination.ImportNavKey
import mega.privacy.android.navigation.destination.ImportResult
import mega.privacy.android.navigation.destination.MoveNavKey
import mega.privacy.android.navigation.destination.MoveResult
import mega.privacy.android.shared.nodes.namecollision.NameCollisionResultEffect
import mega.privacy.android.shared.resources.R as sharedResR

/**
 * Handler to process results from node options bottom sheet.
 *
 * @param nodeOptionsActionViewModel ViewModel for node actions
 * @param navigationHandler Handler for navigation
 * @param nodeActionHandler Handler for single node actions. To gate [mega.privacy.android.core.nodecomponents.menu.menuaction.DeferrableMenuAction]
 *  actions (e.g. for rewarded ads), pass `onDeferredAction` to [mega.privacy.android.core.nodecomponents.action.rememberSingleNodeActionHandler].
 * @param onTransfer Callback for transfer events
 * @param resultKey The key the sheet this screen opens returns its result under. A screen drawn
 * over another needs a key of its own, because a result reaches every screen collecting its key
 * and both screens are composed; see [DarkNodeOptionsBottomSheetNavKey.RESULT].
 * @param onNavResultConsumed Optional callback invoked after the navigation result is consumed
 */
@Composable
fun HandleNodeOptionsActionResult(
    nodeOptionsActionViewModel: NodeOptionsActionViewModel,
    navigationHandler: NavigationHandler,
    nodeActionHandler: SingleNodeActionHandler = rememberSingleNodeActionHandler(
        viewModel = nodeOptionsActionViewModel,
        navigationHandler = navigationHandler,
    ),
    onTransfer: (TransferTriggerEvent) -> Unit,
    resultKey: String = NodeOptionsBottomSheetNavKey.RESULT,
    onNavResultConsumed: ((NodeOptionsBottomSheetResult) -> Unit)? = null,
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarQueue = rememberSnackBarQueue()
    val localResources = LocalResources.current
    val nodeActionState by nodeOptionsActionViewModel.uiState.collectAsStateWithLifecycle()

    // Monitor share folder dialog result (moved from bottom sheet)
    val shareFolderDialogResult by navigationHandler
        .monitorResult<ShareFolderDialogResult?>(ShareFolderDialogNavKey.RESULT)
        .collectAsStateWithLifecycle(null)

    LaunchedEffect(shareFolderDialogResult) {
        shareFolderDialogResult?.let { result ->
            val handles = result.nodes.map { it.id.longValue }
            nodeOptionsActionViewModel.triggerShareFolderFromDialogResult(handles)
            navigationHandler.clearResult(ShareFolderDialogNavKey.RESULT)
        }
    }

    // Monitor the add-contacts picker result for the folder share flow. The picker
    // returns the selected emails; the target handles were retained when the share
    // was triggered.
    val shareFolderContactsResult by navigationHandler
        .monitorResult<List<String>?>(AddContactToShareNavKey.KEY)
        .collectAsStateWithLifecycle(null)

    LaunchedEffect(shareFolderContactsResult) {
        shareFolderContactsResult?.let { emails ->
            nodeOptionsActionViewModel.contactSelectedForShareFolder(emails)
            navigationHandler.clearResult(AddContactToShareNavKey.KEY)
        }
    }

    // Monitor the copy destination-folder picker result (single-activity copy flow)
    val copyResult by navigationHandler
        .monitorResult<CopyResult?>(CopyNavKey.RESULT)
        .collectAsStateWithLifecycle(null)

    LaunchedEffect(copyResult) {
        copyResult?.let { result ->
            nodeOptionsActionViewModel.checkCopyNameCollision(
                nodeIds = result.nodeIds,
                target = result.target,
            )
            navigationHandler.clearResult(CopyNavKey.RESULT)
        }
    }

    // Monitor the move destination-folder picker result (single-activity move flow).
    val moveResult by navigationHandler
        .monitorResult<MoveResult?>(MoveNavKey.RESULT)
        .collectAsStateWithLifecycle(null)

    LaunchedEffect(moveResult) {
        moveResult?.let { result ->
            nodeOptionsActionViewModel.checkMoveNameCollision(
                nodeIds = result.nodeIds,
                target = result.target,
            )
            navigationHandler.clearResult(MoveNavKey.RESULT)
        }
    }

    // Monitor the import destination-folder picker result (single-activity public-link import flow,
    // for both file and folder links).
    val importResult by navigationHandler
        .monitorResult<ImportResult?>(ImportNavKey.RESULT)
        .collectAsStateWithLifecycle(null)

    LaunchedEffect(importResult) {
        importResult?.let { result ->
            nodeOptionsActionViewModel.checkImportNameCollision(
                nodeIds = result.nodeIds,
                target = result.target,
            )
            navigationHandler.clearResult(ImportNavKey.RESULT)
        }
    }

    NameCollisionResultEffect(
        monitorResult = navigationHandler::monitorResult,
        clearResult = navigationHandler::clearResult,
        onOutcome = nodeOptionsActionViewModel::onNameCollisionOutcome,
    )

    HandleNodeOptionsActionEvent(
        nodeActionState = nodeActionState,
        onCopyNodes = nodeOptionsActionViewModel::copyNodes,
        onMoveNodes = nodeOptionsActionViewModel::moveNodes,
        onRestoreNodes = nodeOptionsActionViewModel::restoreNodes,
        onCopyPublicLinkFiles = nodeOptionsActionViewModel::copyPublicLinkFile,
        onTransfer = onTransfer,
        onNavigate = navigationHandler::navigate,
        onShareHiddenNodeWarningConfirmed = nodeOptionsActionViewModel::onShareHiddenNodeWarningConfirmed,
        consumeNameCollisionResult = nodeOptionsActionViewModel::markHandleNodeNameCollisionResult,
        consumePublicCopyCollisionResult = nodeOptionsActionViewModel::markHandlePublicCopyCollisionResult,
        consumeInfoToShow = nodeOptionsActionViewModel::onInfoToShowEventConsumed,
        consumeForeignNodeDialog = nodeOptionsActionViewModel::markForeignNodeDialogShown,
        consumeQuotaDialog = nodeOptionsActionViewModel::markQuotaDialogShown,
        consumeDownloadEvent = nodeOptionsActionViewModel::markDownloadEventConsumed,
        consumeRenameNodeRequest = nodeOptionsActionViewModel::resetRenameNodeRequest,
        consumeNavigationEvent = nodeOptionsActionViewModel::resetNavigationEvent,
        consumeDismissEvent = nodeOptionsActionViewModel::resetDismiss,
        consumeAccessDialogShown = nodeOptionsActionViewModel::markShareFolderAccessDialogShown,
        consumeShareFolderEvent = nodeOptionsActionViewModel::resetShareFolderEvent,
        consumeShareFolderDialogEvent = nodeOptionsActionViewModel::resetShareFolderDialogEvent,
        consumeShareHiddenNodeWarningEvent = nodeOptionsActionViewModel::resetShareHiddenNodeWarningEvent,
        onActionTriggered = { nodeOptionsActionViewModel.onActionTriggered() },
        onRestoreSuccess = { data ->
            val locateActionLabel = localResources.getString(
                sharedResR.string.transfers_notification_location_action
            )
            coroutineScope.launch {
                snackbarQueue.queueMessage(
                    SnackbarAttributes(
                        message = data.message,
                        duration = SnackbarDuration.Long,
                        action = locateActionLabel,
                        actionClick = {
                            navigationHandler.navigate(
                                CloudDriveNavKey(
                                    nodeHandle = data.parentHandle,
                                    highlightedNodeHandle = data.restoredNodeHandle
                                )
                            )
                        }
                    )
                )
            }
        },
        consumeRestoreSuccess = nodeOptionsActionViewModel::resetRestoreSuccessEvent,
    )

    // Claimed rather than read from the collected copy, so that the action runs once even if two
    // screens were to share a key.
    //
    // The result is collected here rather than used as the effect key, because claiming clears
    // the flow: keyed on the result, the effect would restart on that clear and cancel the action
    // it had just started. Keyed on the handler, the collector outlives the clear and the action
    // may suspend.
    LaunchedEffect(nodeActionHandler, onNavResultConsumed, resultKey) {
        navigationHandler
            .monitorResult<NodeOptionsBottomSheetResult?>(resultKey)
            .filterNotNull()
            .collect {
                val result = navigationHandler
                    .takeResult<NodeOptionsBottomSheetResult>(resultKey)
                    ?: return@collect
                nodeOptionsActionViewModel.trackBottomSheetAction(result.action)
                nodeActionHandler(result.action, result.node)
                onNavResultConsumed?.invoke(result)
            }
    }
}
