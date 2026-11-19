package mega.privacy.android.feature.cloudexplorer.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.cloudexplorer.ExplorerMode
import mega.privacy.android.domain.entity.document.DocumentEntity
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.cloudexplorer.presentation.copy.CopyViewModel
import mega.privacy.android.feature.cloudexplorer.presentation.move.MoveViewModel
import mega.privacy.android.feature.cloudexplorer.presentation.move.rememberMoveDisabledTargetId
import mega.privacy.android.feature.cloudexplorer.presentation.nodesexplorer.NodesExplorerScreen
import mega.privacy.android.feature.cloudexplorer.presentation.picker.NodePickerScreen
import mega.privacy.android.feature.cloudexplorer.presentation.picker.NodePickerViewModel
import mega.privacy.android.feature.cloudexplorer.presentation.picker.TargetNodePickerScreen
import mega.privacy.android.feature.cloudexplorer.presentation.sharetomega.files.ShareFilesToMegaScreen
import mega.privacy.android.feature.cloudexplorer.presentation.sharetomega.files.ShareFilesToMegaViewModel
import mega.privacy.android.feature.cloudexplorer.presentation.sharetomega.text.CreateTextFileFailedEffect
import mega.privacy.android.feature.cloudexplorer.presentation.sharetomega.text.ShareTextToMegaScreen
import mega.privacy.android.feature.cloudexplorer.presentation.sharetomega.text.ShareTextToMegaUiState
import mega.privacy.android.feature.cloudexplorer.presentation.sharetomega.text.ShareTextToMegaViewModel
import mega.privacy.android.feature.cloudexplorer.presentation.uploadscanneddocument.UploadScannedDocumentScreen
import mega.privacy.android.feature.cloudexplorer.presentation.uploadscanneddocument.UploadScannedDocumentsViewModel
import mega.privacy.android.navigation.contract.FeatureDestination
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.AddVideoToPlaylistNavKey
import mega.privacy.android.navigation.destination.CopyNavKey
import mega.privacy.android.navigation.destination.CopyResult
import mega.privacy.android.navigation.destination.ExplorerNavKey
import mega.privacy.android.navigation.destination.ImportAlbumNavKey
import mega.privacy.android.navigation.destination.ImportNavKey
import mega.privacy.android.navigation.destination.ImportResult
import mega.privacy.android.navigation.destination.MoveNavKey
import mega.privacy.android.navigation.destination.MoveResult
import mega.privacy.android.navigation.destination.NodesExplorerNavKey
import mega.privacy.android.navigation.destination.PinToHomeNavKey
import mega.privacy.android.navigation.destination.SelectCUFolderNavKey
import mega.privacy.android.navigation.destination.SelectProfilePictureNavKey
import mega.privacy.android.navigation.destination.SelectStopBackupDestinationNavKey
import mega.privacy.android.navigation.destination.SelectSyncFolderNavKey
import mega.privacy.android.navigation.destination.SelectZipExtractFolderNavKey
import mega.privacy.android.navigation.destination.ShareFilesToChatNavKey
import mega.privacy.android.navigation.destination.ShareFilesToMegaNavKey
import mega.privacy.android.navigation.destination.ShareTextToMegaNavKey
import mega.privacy.android.navigation.destination.UploadScannedDocumentNavKey

class CloudExplorerFeatureDestination : FeatureDestination {
    override val navigationGraph: EntryProviderScope<NavKey>.(NavigationHandler, TransferHandler) -> Unit =
        { navigationHandler, transferHandler ->
            shareFilesToMegaDestination(
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                onStartUpload = transferHandler::setTransferEvent,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
            )
            shareTextToMegaDestination(
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                onStartUpload = transferHandler::setTransferEvent,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
            )
            uploadScannedDocumentDestination(
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                onStartUpload = transferHandler::setTransferEvent,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
            )
            val onSelectCUFolder: (NodeId) -> Unit = { nodeId ->
                navigationHandler.returnResult(SelectCUFolderNavKey.RESULT, nodeId)
            }
            nodePickerDestination<SelectCUFolderNavKey>(
                explorerMode = ExplorerMode.SelectCUFolder,
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
                onFolderPicked = { _, nodeId -> onSelectCUFolder(nodeId) },
            )
            val onImportResult: (ImportResult) -> Unit = { result ->
                navigationHandler.returnResult(ImportNavKey.RESULT, result)
            }
            nodePickerDestination<ImportNavKey>(
                explorerMode = ExplorerMode.Import,
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
                onFolderPicked = { key, target ->
                    onImportResult(ImportResult(nodeIds = key.nodeIds, target = target))
                },
            )
            val onImportAlbumFolder: (NodeId) -> Unit = { nodeId ->
                navigationHandler.returnResult(ImportAlbumNavKey.RESULT, nodeId)
            }
            nodePickerDestination<ImportAlbumNavKey>(
                explorerMode = ExplorerMode.AlbumImport,
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
                onFolderPicked = { _, nodeId -> onImportAlbumFolder(nodeId) },
            )
            val onCopyResult: (CopyResult) -> Unit = { result ->
                navigationHandler.returnResult(CopyNavKey.RESULT, result)
            }
            copyDestination(
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
                onCopyResult = onCopyResult,
            )
            val onMoveResult: (MoveResult) -> Unit = { result ->
                navigationHandler.returnResult(MoveNavKey.RESULT, result)
            }
            moveDestination(
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
                onMoveResult = onMoveResult,
            )
            val onFilesPicked: (List<NodeId>) -> Unit = { nodeIds ->
                navigationHandler.returnResult(ShareFilesToChatNavKey.RESULT, nodeIds)
            }
            nodePickerDestination<ShareFilesToChatNavKey>(
                explorerMode = ExplorerMode.ShareFilesToChat,
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
                onFilesPicked = { key, nodeIds ->
                    onFilesPicked(nodeIds)
                    navigationHandler.remove(key)
                },
            )
            val onVideosPicked: (List<NodeId>) -> Unit = { nodeIds ->
                navigationHandler.returnResult(AddVideoToPlaylistNavKey.RESULT, nodeIds)
            }
            nodePickerDestination<AddVideoToPlaylistNavKey>(
                explorerMode = ExplorerMode.AddVideosToPlaylist,
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
                disabledNodeIds = { it.addedVideoIds.toSet() },
                onFilesPicked = { key, nodeIds ->
                    onVideosPicked(nodeIds)
                    navigationHandler.remove(key)
                },
            )
            val onPinnedItemsPicked: (List<NodeId>) -> Unit = { nodeIds ->
                navigationHandler.returnResult(PinToHomeNavKey.RESULT, nodeIds)
            }
            nodePickerDestination<PinToHomeNavKey>(
                explorerMode = ExplorerMode.PinToHome,
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
                disabledNodeIds = { it.pinnedNodeIds.toSet() },
                maxSelectableCount = { PinnedHomeItem.MAX_ITEMS - it.pinnedNodeIds.size },
                onFilesPicked = { key, nodeIds ->
                    onPinnedItemsPicked(nodeIds)
                    navigationHandler.remove(key)
                },
            )
            val onZipExtractFolder: (NodeId) -> Unit = { nodeId ->
                navigationHandler.returnResult(SelectZipExtractFolderNavKey.RESULT, nodeId)
            }
            nodePickerDestination<SelectZipExtractFolderNavKey>(
                explorerMode = ExplorerMode.Import,
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                onFolderPicked = { _, nodeId -> onZipExtractFolder(nodeId) },
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
            )
            val onProfilePicturePicked: (List<NodeId>) -> Unit = { nodeIds ->
                nodeIds.firstOrNull()?.let {
                    navigationHandler.returnResult(SelectProfilePictureNavKey.RESULT, it)
                }
            }
            nodePickerDestination<SelectProfilePictureNavKey>(
                explorerMode = ExplorerMode.SelectProfilePicture,
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
                onFilesPicked = { key, nodeIds ->
                    onProfilePicturePicked(nodeIds)
                    navigationHandler.remove(key)
                },
            )
            nodePickerDestination<SelectSyncFolderNavKey>(
                explorerMode = ExplorerMode.SelectSyncFolder,
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
            )
            nodePickerDestination<SelectStopBackupDestinationNavKey>(
                explorerMode = ExplorerMode.SelectStopBackupDestination,
                onNavigateBack = navigationHandler::remove,
                onNavigate = navigationHandler::navigate,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
            )
            nodeExplorerDestination(
                onCloseExplorerScreen = { navigationHandler.backTo(it, true) },
                onNavigateBack = navigationHandler::remove,
                onNavigateToRoot = { navigationHandler.removeAll(NodesExplorerNavKey::class) },
                onNavigate = navigationHandler::navigate,
                onStartUpload = transferHandler::setTransferEvent,
                onSelectCUFolder = onSelectCUFolder,
                onImportResult = onImportResult,
                onImportAlbumFolder = onImportAlbumFolder,
                onCopyResult = onCopyResult,
                onMoveResult = onMoveResult,
                onFilesPicked = onFilesPicked,
                onVideosPicked = onVideosPicked,
                onZipExtractFolder = onZipExtractFolder,
                onPinnedItemsPicked = onPinnedItemsPicked,
                onProfilePicturePicked = onProfilePicturePicked,
                monitorResult = navigationHandler::monitorResult,
                clearResult = navigationHandler::clearResult,
            )
        }

    fun EntryProviderScope<NavKey>.shareFilesToMegaDestination(
        onNavigateBack: (NavKey) -> Unit,
        onNavigate: (NavKey) -> Unit,
        onStartUpload: (TransferTriggerEvent) -> Unit,
        monitorResult: (String) -> Flow<Any?>,
        clearResult: (String) -> Unit,
    ) {
        entry<ShareFilesToMegaNavKey> { key ->
            val viewModel =
                hiltViewModel<ShareFilesToMegaViewModel, ShareFilesToMegaViewModel.Factory> { factory ->
                    factory.create(
                        ShareFilesToMegaViewModel.Args(
                            shareUris = key.shareUris,
                            localPaths = key.localPaths,
                        )
                    )
                }
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            ShareFilesToMegaScreen(
                uiState = uiState,
                startNavKey = key,
                onNavigateBack = { onNavigateBack(key) },
                onStartUpload = onStartUpload,
                onNavigate = onNavigate,
                monitorResult = monitorResult,
                clearResult = clearResult,
            )
        }
    }

    fun EntryProviderScope<NavKey>.uploadScannedDocumentDestination(
        onNavigateBack: (NavKey) -> Unit,
        onNavigate: (NavKey) -> Unit,
        onStartUpload: (TransferTriggerEvent) -> Unit,
        monitorResult: (String) -> Flow<Any?>,
        clearResult: (String) -> Unit,
    ) {
        entry<UploadScannedDocumentNavKey> { key ->
            val viewModel =
                hiltViewModel<UploadScannedDocumentsViewModel, UploadScannedDocumentsViewModel.Factory> { factory ->
                    factory.create(UploadScannedDocumentsViewModel.Args(uriPath = key.uriPath))
                }
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            UploadScannedDocumentScreen(
                uiState = uiState,
                startNavKey = key,
                onNavigateBack = { onNavigateBack(key) },
                onStartUpload = onStartUpload,
                onNavigate = onNavigate,
                monitorResult = monitorResult,
                clearResult = clearResult,
            )
        }
    }

    /**
     * Registers a [NodePickerScreen] destination for a flow that opens at the cloud-drive root and
     * picks either a destination folder ([onFolderPicked]) or a set of files ([onFilesPicked]).
     */
    private inline fun <reified K : ExplorerNavKey> EntryProviderScope<NavKey>.nodePickerDestination(
        explorerMode: ExplorerMode,
        noinline onNavigateBack: (NavKey) -> Unit,
        noinline onNavigate: (NavKey) -> Unit,
        noinline monitorResult: (String) -> Flow<Any?>,
        noinline clearResult: (String) -> Unit,
        crossinline disabledNodeIds: (K) -> Set<NodeId> = { emptySet() },
        crossinline maxSelectableCount: (K) -> Int? = { null },
        crossinline onFolderPicked: (K, NodeId) -> Unit = { _, _ -> },
        crossinline onFilesPicked: (K, List<NodeId>) -> Unit = { _, _ -> },
    ) {
        entry<K> { key ->
            val viewModel = hiltViewModel<NodePickerViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            NodePickerScreen(
                uiState = uiState,
                startNavKey = key,
                explorerMode = explorerMode,
                onNavigateBack = { onNavigateBack(key) },
                onNavigate = onNavigate,
                disabledNodeIds = disabledNodeIds(key),
                maxSelectableCount = maxSelectableCount(key),
                onFolderPicked = { onFolderPicked(key, it) },
                onFilesPicked = { onFilesPicked(key, it) },
                monitorResult = monitorResult,
                clearResult = clearResult,
            )
        }
    }

    fun EntryProviderScope<NavKey>.shareTextToMegaDestination(
        onNavigateBack: (NavKey) -> Unit,
        onNavigate: (NavKey) -> Unit,
        onStartUpload: (TransferTriggerEvent) -> Unit,
        monitorResult: (String) -> Flow<Any?>,
        clearResult: (String) -> Unit,
    ) {
        entry<ShareTextToMegaNavKey> { key ->
            val viewModel = hiltViewModel<ShareTextToMegaViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            var isProcessingAction by rememberSaveable { mutableStateOf(false) }

            val textFileState = uiState as? ShareTextToMegaUiState.Data

            rememberNewFileNameResult(
                monitorResult = monitorResult,
                clearResult = clearResult,
                startNavKey = key,
                createTextFile = viewModel::createTextFile,
            )

            CreateTextFileFailedEffect(
                event = textFileState?.createFileFailedEvent ?: consumed,
                onConsumed = viewModel::onCreateFileFailedEventConsumed,
            )

            ShareTextToMegaScreen(
                uiState = uiState,
                startNavKey = key,
                isProcessingAction = isProcessingAction || textFileState?.isCreatingFile == true,
                onStartUpload = onStartUpload,
                onNavigateBack = { onNavigateBack(key) },
                onNavigate = onNavigate,
                onChatsSelected = { isProcessingAction = true },
                onTextFileConsumed = viewModel::onTextFileConsumed,
                monitorResult = monitorResult,
                clearResult = clearResult,
            )
        }
    }

    fun EntryProviderScope<NavKey>.copyDestination(
        onNavigateBack: (NavKey) -> Unit,
        onNavigate: (List<NavKey>) -> Unit,
        onCopyResult: (CopyResult) -> Unit,
        monitorResult: (String) -> Flow<Any?>,
        clearResult: (String) -> Unit,
    ) {
        entry<CopyNavKey> { key ->
            val viewModel = hiltViewModel<CopyViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            TargetNodePickerScreen(
                uiState = uiState,
                startNavKey = key,
                explorerMode = ExplorerMode.Copy,
                onNavigateBack = { onNavigateBack(key) },
                onNavigate = onNavigate,
                onSelectFolder = { target ->
                    onCopyResult(CopyResult(nodeIds = key.nodeIds, target = target))
                },
                monitorResult = monitorResult,
                clearResult = clearResult,
            )
        }
    }

    fun EntryProviderScope<NavKey>.moveDestination(
        onNavigateBack: (NavKey) -> Unit,
        onNavigate: (List<NavKey>) -> Unit,
        onMoveResult: (MoveResult) -> Unit,
        monitorResult: (String) -> Flow<Any?>,
        clearResult: (String) -> Unit,
    ) {
        entry<MoveNavKey> { key ->
            val viewModel = hiltViewModel<MoveViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            TargetNodePickerScreen(
                uiState = uiState,
                startNavKey = key,
                explorerMode = ExplorerMode.Move,
                onNavigateBack = { onNavigateBack(key) },
                onNavigate = onNavigate,
                onSelectFolder = { target ->
                    onMoveResult(MoveResult(nodeIds = key.nodeIds, target = target))
                },
                monitorResult = monitorResult,
                clearResult = clearResult,
                disabledTargetId = key.disabledTargetId,
            )
        }
    }

    fun EntryProviderScope<NavKey>.nodeExplorerDestination(
        onCloseExplorerScreen: (NavKey) -> Unit,
        onNavigateBack: (NavKey) -> Unit,
        onNavigateToRoot: () -> Unit,
        onNavigate: (NavKey) -> Unit,
        onStartUpload: (TransferTriggerEvent) -> Unit,
        onSelectCUFolder: (NodeId) -> Unit,
        onImportResult: (ImportResult) -> Unit,
        onImportAlbumFolder: (NodeId) -> Unit,
        onCopyResult: (CopyResult) -> Unit,
        onMoveResult: (MoveResult) -> Unit,
        onFilesPicked: (List<NodeId>) -> Unit,
        onVideosPicked: (List<NodeId>) -> Unit,
        onZipExtractFolder: (NodeId) -> Unit,
        onPinnedItemsPicked: (List<NodeId>) -> Unit,
        onProfilePicturePicked: (List<NodeId>) -> Unit,
        monitorResult: (String) -> Flow<Any?>,
        clearResult: (String) -> Unit,
    ) {
        entry<NodesExplorerNavKey> { key ->
            val onFolderSelected: (NodeId) -> Unit = when (val nav = key.startNavKey) {
                is CopyNavKey -> { target ->
                    onCopyResult(CopyResult(nodeIds = nav.nodeIds, target = target))
                }

                is MoveNavKey -> { target ->
                    onMoveResult(MoveResult(nodeIds = nav.nodeIds, target = target))
                }

                is ImportNavKey -> { target ->
                    onImportResult(ImportResult(nodeIds = nav.nodeIds, target = target))
                }

                is ImportAlbumNavKey -> onImportAlbumFolder

                is SelectZipExtractFolderNavKey -> onZipExtractFolder

                else -> onSelectCUFolder
            }
            // Block the source nodes' current parent, and the moved folders with their subfolders,
            // as the move target.
            val disabledTargetId = (key.startNavKey as? MoveNavKey)?.let {
                rememberMoveDisabledTargetId(folderId = key.nodeId, moveNavKey = it)
            }
            // Route picked files to the right result key based on the originating flow.
            val onFilesPickedForKey: (List<NodeId>) -> Unit = when (key.startNavKey) {
                is AddVideoToPlaylistNavKey -> onVideosPicked
                is PinToHomeNavKey -> onPinnedItemsPicked
                SelectProfilePictureNavKey -> onProfilePicturePicked
                else -> onFilesPicked
            }
            val shareTextFile = (key.startNavKey as? ShareTextToMegaNavKey)?.let { startNavKey ->
                val viewModel = hiltViewModel<ShareTextToMegaViewModel>()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val textFileState = uiState as? ShareTextToMegaUiState.Data

                rememberNewFileNameResult(
                    monitorResult = monitorResult,
                    clearResult = clearResult,
                    startNavKey = startNavKey,
                    createTextFile = viewModel::createTextFile,
                )

                CreateTextFileFailedEffect(
                    event = textFileState?.createFileFailedEvent ?: consumed,
                    onConsumed = viewModel::onCreateFileFailedEventConsumed,
                )

                ShareTextFile(
                    event = textFileState?.textFile ?: consumed(),
                    onConsumed = viewModel::onTextFileConsumed,
                    isCreating = textFileState?.isCreatingFile == true,
                )
            }

            NodesExplorerScreen(
                explorerMode = key.explorerMode,
                startNavKey = key.startNavKey,
                nodeExplorerId = key.nodeId,
                nodeSourceType = key.nodeSourceType,
                isProcessingAction = shareTextFile?.isCreating == true,
                shareUris = key.shareUris,
                textFileEvent = shareTextFile?.event ?: consumed(),
                onCloseExplorerScreen = { onCloseExplorerScreen(key.startNavKey) },
                onNavigateBack = { onNavigateBack(key) },
                onNavigate = onNavigate,
                onStartUpload = onStartUpload,
                onTextFileConsumed = shareTextFile?.onConsumed ?: {},
                onSelectFolder = onFolderSelected,
                onFilesPicked = onFilesPickedForKey,
                onNavigateToRoot = onNavigateToRoot,
                disabledTargetId = disabledTargetId,
                disabledNodeIds = key.disabledNodeIds.toSet(),
                maxSelectableCount = key.maxSelectableCount,
                monitorResult = monitorResult,
                clearResult = clearResult,
                localPaths = (key.startNavKey as? ShareFilesToMegaNavKey)?.localPaths.orEmpty(),
            )
        }
    }
}

private class ShareTextFile(
    val event: StateEventWithContent<DocumentEntity>,
    val onConsumed: () -> Unit,
    val isCreating: Boolean,
)
