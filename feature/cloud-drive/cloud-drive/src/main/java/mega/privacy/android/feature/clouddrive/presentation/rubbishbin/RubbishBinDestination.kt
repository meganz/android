package mega.privacy.android.feature.clouddrive.presentation.rubbishbin

import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.sheet.options.HandleNodeOptionsActionResult
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.RubbishBinNavKey

fun EntryProviderScope<NavKey>.rubbishBin(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
) {
    entry<RubbishBinNavKey> { key ->
        val viewModel = hiltViewModel<NewRubbishBinViewModel, NewRubbishBinViewModel.Factory>(
            creationCallback = { factory ->
                factory.create(key)
            }
        )
        val nodeOptionsActionViewModel =
            hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                creationCallback = { it.create(NodeSourceType.RUBBISH_BIN) }
            )

        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            onTransfer = transferHandler::setTransferEvent,
        )

        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        RubbishBinScreen(
            navigationHandler = navigationHandler,
            onTransfer = transferHandler::setTransferEvent,
            uiState = uiState,
            onAction = viewModel::processAction,
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
        )
    }
}