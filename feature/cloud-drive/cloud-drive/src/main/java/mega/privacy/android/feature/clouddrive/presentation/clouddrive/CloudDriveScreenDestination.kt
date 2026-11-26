package mega.privacy.android.feature.clouddrive.presentation.clouddrive

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.sheet.options.HandleNodeOptionsActionResult
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.FolderBrowserScreen
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.FolderBrowserViewModel
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.contract.metadata.buildMetadata
import mega.privacy.android.navigation.contract.metadata.withMiniAudioPlayer
import mega.privacy.android.navigation.destination.CloudDriveNavKey

/**
 * Entry for Cloud Drive Screen
 * @param navigationHandler Navigation handler to handle navigation actions
 * @param onBack Callback to be invoked when the back button is pressed
 * @param onTransfer Callback to handle transfer events
 * @param setNavigationBarVisibility Optional callback to set the visibility of the bottom navigation bar, used in HomeScreens
 */
fun EntryProviderScope<NavKey>.cloudDriveScreen(
    navigationHandler: NavigationHandler,
    onBack: () -> Unit,
    onTransfer: (TransferTriggerEvent) -> Unit,
    setNavigationBarVisibility: (Boolean) -> Unit = { },
) {
    entry<CloudDriveNavKey>(
        metadata = buildMetadata { withMiniAudioPlayer() }
    ) { key ->
        val nodeOptionsActionViewModel =
            hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                creationCallback = { it.create(key.nodeSourceType) }
            )

        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            onTransfer = onTransfer,
        )

        val navigateToCloudDriveFolder =
            { folder: TypedFolderNode, nodeSourceType: NodeSourceType ->
                navigationHandler.navigate(
                    CloudDriveNavKey(
                        nodeHandle = folder.id.longValue,
                        nodeName = folder.name,
                        nodeSourceType = nodeSourceType,
                    )
                )
            }

        FeatureFlagGate(
            feature = ApiFeatures.NodeListPagination,
            disabled = {
                val viewModel =
                    hiltViewModel<CloudDriveViewModel, CloudDriveViewModel.Factory> { factory ->
                        factory.create(
                            CloudDriveViewModel.Args(
                                currentFolderId = NodeId(key.nodeHandle),
                                title = LocalizedText.Literal(key.nodeName ?: ""),
                                nodeSourceType = key.nodeSourceType,
                                highlightedNodeId = key.highlightedNodeHandle?.let { NodeId(it) },
                                highlightedNodeNames = key.highlightedNodeNames,
                            )
                        )
                    }

                CloudDriveScreen(
                    navigationHandler = navigationHandler,
                    viewModel = viewModel,
                    onBack = onBack,
                    onTransfer = onTransfer,
                    setNavigationBarVisibility = setNavigationBarVisibility,
                    nodeOptionsActionViewModel = nodeOptionsActionViewModel,
                    navigateToCloudDriveFolder = navigateToCloudDriveFolder,
                )
            },
        ) {
            val viewModel =
                hiltViewModel<FolderBrowserViewModel, FolderBrowserViewModel.Factory> { factory ->
                    factory.create(
                        FolderBrowserViewModel.Args(
                            currentFolderId = NodeId(key.nodeHandle),
                            title = LocalizedText.Literal(key.nodeName ?: ""),
                            nodeSourceType = key.nodeSourceType,
                            highlightedNodeId = key.highlightedNodeHandle?.let { NodeId(it) },
                            highlightedNodeNames = key.highlightedNodeNames,
                        )
                    )
                }

            FolderBrowserScreen(
                navigationHandler = navigationHandler,
                viewModel = viewModel,
                onBack = onBack,
                onTransfer = onTransfer,
                setNavigationBarVisibility = setNavigationBarVisibility,
                nodeOptionsActionViewModel = nodeOptionsActionViewModel,
                navigateToCloudDriveFolder = navigateToCloudDriveFolder,
            )
        }
    }
}
