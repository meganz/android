package mega.privacy.android.feature.clouddrive.presentation.audio

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.sheet.options.HandleNodeOptionsActionResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.FolderBrowserViewModel
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.contract.metadata.buildMetadata
import mega.privacy.android.navigation.contract.metadata.withMiniAudioPlayer
import mega.privacy.android.navigation.destination.AudioNavKey

/**
 * Registers the Compose Audio destination for [AudioNavKey].
 */
fun EntryProviderScope<NavKey>.audioScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
) {
    entry<AudioNavKey>(
        metadata = buildMetadata { withMiniAudioPlayer() }
    ) {
        FeatureFlagGate(
            feature = ApiFeatures.CategoryBrowsePagination,
            disabled = {
                val viewModel = hiltViewModel<AudioViewModel>()
                val nodeOptionsActionViewModel =
                    hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                        creationCallback = { it.create(NodeSourceType.CLOUD_DRIVE) }
                    )

                AudioScreen(
                    navigationHandler = navigationHandler,
                    viewModel = viewModel,
                    onTransfer = onTransfer,
                    nodeOptionsActionViewModel = nodeOptionsActionViewModel,
                )

                HandleNodeOptionsActionResult(
                    nodeOptionsActionViewModel = nodeOptionsActionViewModel,
                    navigationHandler = navigationHandler,
                    onTransfer = onTransfer,
                )
            },
        ) {
            val nodeOptionsActionViewModel =
                hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                    creationCallback = { it.create(NodeSourceType.AUDIO) }
                )
            val viewModel =
                hiltViewModel<FolderBrowserViewModel, FolderBrowserViewModel.Factory> { factory ->
                    factory.create(
                        FolderBrowserViewModel.Args(
                            currentFolderId = NodeId.Invalid,
                            title = LocalizedText.Literal(""),
                            nodeSourceType = NodeSourceType.AUDIO,
                            highlightedNodeId = null,
                            highlightedNodeNames = null,
                        )
                    )
                }

            HandleNodeOptionsActionResult(
                nodeOptionsActionViewModel = nodeOptionsActionViewModel,
                navigationHandler = navigationHandler,
                onTransfer = onTransfer,
            )

            AudioBrowserScreen(
                navigationHandler = navigationHandler,
                onTransfer = onTransfer,
                nodeOptionsActionViewModel = nodeOptionsActionViewModel,
                viewModel = viewModel,
            )
        }
    }
}
