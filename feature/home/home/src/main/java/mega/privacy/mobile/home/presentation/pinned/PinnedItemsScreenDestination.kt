package mega.privacy.mobile.home.presentation.pinned

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.launch
import mega.android.core.ui.model.SnackbarAttributes
import mega.privacy.android.core.nodecomponents.action.HandleNodeAction3
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.metadata.buildMetadata
import mega.privacy.android.navigation.contract.metadata.withMiniAudioPlayer
import mega.privacy.android.navigation.contract.queue.snackbar.rememberSnackBarQueue
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.PinToHomeNavKey
import mega.privacy.android.navigation.destination.PinnedItemsScreenNavKey
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Navigation destination for the full list of pinned Home items.
 */
fun EntryProviderScope<NavKey>.pinnedItemsScreen(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
) {
    entry<PinnedItemsScreenNavKey>(
        metadata = buildMetadata { withMiniAudioPlayer() }
    ) {
        val viewModel = hiltViewModel<PinnedItemsListViewModel>()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        var openedFileNode by remember { mutableStateOf<TypedFileNode?>(null) }
        val coroutineScope = rememberCoroutineScope()
        val snackbarEventQueue = rememberSnackBarQueue()
        val resources = LocalResources.current

        val pickedNodeIds by navigationHandler
            .monitorResult<List<NodeId>>(PinToHomeNavKey.RESULT)
            .collectAsStateWithLifecycle(null)

        LaunchedEffect(pickedNodeIds) {
            pickedNodeIds?.let {
                viewModel.onItemsPicked(it)
                navigationHandler.clearResult(PinToHomeNavKey.RESULT)
            }
        }

        EventEffect(
            event = uiState.itemsPinnedEvent,
            onConsumed = viewModel::onItemsPinnedEventConsumed,
        ) { count ->
            snackbarEventQueue.queueMessage(
                resources.getQuantityString(sharedR.plurals.home_pinned_items_pinned, count, count)
            )
        }

        EventEffect(
            event = uiState.itemUnpinnedEvent,
            onConsumed = viewModel::onItemUnpinnedEventConsumed,
        ) { unpinned ->
            snackbarEventQueue.queueMessage(
                SnackbarAttributes(
                    message = resources.getQuantityString(sharedR.plurals.home_pinned_items_unpinned, 1, 1),
                    action = resources.getString(sharedR.string.general_undo),
                    actionClick = { viewModel.undoUnpin(unpinned) },
                )
            )
        }

        EventEffect(
            event = uiState.reorderFailedEvent,
            onConsumed = viewModel::onReorderFailedEventConsumed,
        ) {
            snackbarEventQueue.queueMessage(sharedR.string.general_request_failed_message)
        }

        PinnedItemsScreen(
            uiState = uiState,
            onItemClicked = { item ->
                when (val node = item.node) {
                    is TypedFolderNode -> navigationHandler.navigate(
                        CloudDriveNavKey(nodeHandle = node.id.longValue, nodeName = node.name)
                    )

                    is TypedFileNode -> openedFileNode = node
                    else -> Unit
                }
            },
            onAddPinClicked = {
                if (uiState.isPinLimitReached) {
                    coroutineScope.launch {
                        snackbarEventQueue.queueMessage(
                            sharedR.string.home_pinned_limit_reached,
                            PinnedHomeItem.MAX_ITEMS,
                        )
                    }
                } else {
                    navigationHandler.navigate(PinToHomeNavKey(uiState.pinnedNodeIds))
                }
            },
            onEnterEditMode = viewModel::enterEditMode,
            onExitEditMode = viewModel::exitEditMode,
            onReorder = viewModel::reorder,
            onUnpin = viewModel::unpin,
            onBack = navigationHandler::back,
        )

        openedFileNode?.let { node ->
            HandleNodeAction3(
                typedFileNode = node,
                onActionHandled = { openedFileNode = null },
                nodeSourceData = NodeSourceData.Default(NodeSourceType.CLOUD_DRIVE),
                onDownloadEvent = transferHandler::setTransferEvent,
                onNavigate = navigationHandler::navigate,
                coroutineScope = coroutineScope,
            )
        }
    }
}
