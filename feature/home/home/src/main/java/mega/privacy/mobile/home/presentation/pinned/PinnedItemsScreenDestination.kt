package mega.privacy.mobile.home.presentation.pinned

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.core.nodecomponents.action.HandleNodeAction3
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.PinnedItemsScreenNavKey

/**
 * Navigation destination for the full list of pinned Home items.
 */
fun EntryProviderScope<NavKey>.pinnedItemsScreen(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
) {
    entry<PinnedItemsScreenNavKey> {
        val viewModel = hiltViewModel<PinnedItemsListViewModel>()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        var openedFileNode by remember { mutableStateOf<TypedFileNode?>(null) }
        val coroutineScope = rememberCoroutineScope()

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
            onSortOptionSelected = viewModel::updateSortConfiguration,
            onChangeViewTypeClick = viewModel::changeViewType,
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
