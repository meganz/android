package mega.privacy.android.feature.zipbrowser.presentation.browser

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.triggered
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.action.rememberSingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.SaveToMegaMenuAction
import mega.privacy.android.core.nodecomponents.sheet.options.HandleNodeOptionsActionResult
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserListState
import mega.privacy.android.feature.zipbrowser.presentation.extractall.view.ZipExtractAllHost
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFolderNode
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import mega.privacy.android.navigation.destination.SelectZipExtractFolderNavKey
import mega.privacy.android.navigation.destination.ShareFilesToMegaNavKey
import mega.privacy.android.navigation.destination.ZipBrowserNavKey
import mega.privacy.android.navigation.destination.contentKey
import mega.privacy.android.navigation.destination.ZipEntryPreviewNavKey
import mega.privacy.android.navigation.destination.ZipSearchNavKey

/**
 * Registers the archive listing. Folders and nested archives are pushed onto the same back stack,
 * so leaving a folder returns to its parent instead of leaving the archive.
 */
fun EntryProviderScope<NavKey>.zipBrowserScreen(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
) {
    entry<ZipBrowserNavKey>(clazzContentKey = ZipBrowserNavKey::contentKey) { key ->
        val viewModel = hiltViewModel<ZipBrowserViewModel, ZipBrowserViewModel.Factory>(
            creationCallback = { factory ->
                factory.create(
                    ZipBrowserViewModel.Args(
                        archivePath = key.zipFilePath,
                        entryPath = key.entryPath,
                        archiveName = key.archiveName,
                    )
                )
            }
        )

        // The options sheet does not run the action it was tapped for; it hands it back to the
        // screen that opened it, which is what turns it into a download or an upload.
        val nodeOptionsActionViewModel =
            hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                creationCallback = { factory -> factory.create(NodeSourceType.ZIP_BROWSER) }
            )
        val defaultNodeActionHandler = rememberSingleNodeActionHandler(
            viewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
        )
        // The single-entry actions only know how to take out one file, so a folder goes through
        // the same batch the selection uses, which expands it to every file below it.
        val nodeActionHandler = remember(defaultNodeActionHandler, viewModel) {
            SingleNodeActionHandler { action, node ->
                if (node is ZipEntryTypedFolderNode) {
                    val entryPaths = listOf(node.entryPath)
                    when (action) {
                        is DownloadMenuAction -> viewModel.saveSelection(entryPaths)
                        is SaveToMegaMenuAction -> viewModel.uploadSelection(entryPaths)
                        else -> defaultNodeActionHandler(action, node)
                    }
                } else {
                    defaultNodeActionHandler(action, node)
                }
            }
        }
        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            nodeActionHandler = nodeActionHandler,
            onTransfer = transferHandler::setTransferEvent,
        )

        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val extractAllInfo = (uiState.listState as? ZipBrowserListState.Data)?.extractAll
        var showExtractAllSheet by rememberSaveable { mutableStateOf(false) }

        LifecycleStartEffect(viewModel) {
            viewModel.onScreenShown()
            onStopOrDispose { viewModel.onScreenHidden() }
        }

        val pickedCloudFolder by navigationHandler
            .monitorResult<NodeId>(SelectZipExtractFolderNavKey.RESULT)
            .collectAsStateWithLifecycle(null)
        LaunchedEffect(pickedCloudFolder) {
            // Every browser on the back stack collects the result, so the browser takes it with
            // takeResult and only one browser starts the extraction.
            if (pickedCloudFolder != null) {
                navigationHandler.takeResult<NodeId>(SelectZipExtractFolderNavKey.RESULT)
                    ?.let(viewModel::extractAllToCloudDrive)
            }
        }

        val snackbarHostState = LocalSnackBarHostState.current
        ZipExtractAllHost(
            info = extractAllInfo,
            showSheet = showExtractAllSheet,
            onSheetDismissed = { showExtractAllSheet = false },
            isStarted = uiState.extractAllStartedEvent == triggered,
            isAlreadyRunning = uiState.extractAllAlreadyRunningEvent == triggered,
            result = uiState.extractAllResult,
            onExtractToDevice = viewModel::extractAllToDevice,
            onExtractToCloudDrive = { navigationHandler.navigate(SelectZipExtractFolderNavKey) },
            onStartedHandled = viewModel::onExtractAllStartedEventConsumed,
            onAlreadyRunningHandled = viewModel::onExtractAllAlreadyRunningEventConsumed,
            onResultHandled = viewModel::onExtractAllResultHandled,
            onViewCloudDriveFolder = { folderId ->
                navigationHandler.navigate(CloudDriveNavKey(nodeHandle = folderId.longValue))
            },
            showMessage = { message -> snackbarHostState?.showAutoDurationSnackbar(message) },
        )

        EventEffect(
            event = uiState.extractAllSheetEvent,
            onConsumed = viewModel::onExtractAllSheetEventConsumed,
        ) { showExtractAllSheet = true }

        EventEffect(
            event = uiState.entryOptionsEvent,
            onConsumed = viewModel::onEntryOptionsEventConsumed,
        ) { node ->
            navigationHandler.navigate(
                NodeOptionsBottomSheetNavKey(
                    nodeHandle = node.id.longValue,
                    nodeSourceType = NodeSourceType.ZIP_BROWSER,
                    zipFilePath = key.zipFilePath,
                    zipEntryPath = (node as? ZipEntryTypedFileNode)?.entryPath
                        ?: (node as? ZipEntryTypedFolderNode)?.entryPath,
                )
            )
        }

        ZipBrowserScreen(
            uiState = uiState,
            onPasswordEntered = viewModel::onPasswordEntered,
            onPasswordPromptDismissed = viewModel::onPasswordPromptDismissed,
            onAction = viewModel::processAction,
            onSaveSelection = viewModel::saveSelection,
            onUploadSelection = viewModel::uploadSelection,
            // The explorer uploads each root as one item, so a folder keeps its structure. It also
            // resolves the name collisions in the destination folder.
            onExtractedForUpload = { rootPaths ->
                navigationHandler.navigate(ShareFilesToMegaNavKey(localPaths = rootPaths))
            },
            onFolderPickerLaunched = viewModel::onFolderPickerLaunched,
            onDestinationPicked = viewModel::onDestinationPicked,
            onDestinationPickerDismissed = viewModel::onDestinationPickerDismissed,
            onBatchFinishedEventConsumed = viewModel::onBatchFinishedEventConsumed,
            onEntryOpenEventConsumed = viewModel::onEntryOpenEventConsumed,
            onOpenEntry = viewModel::openEntry,
            onBack = navigationHandler::back,
            onOpenFolder = { folder ->
                navigationHandler.navigate(
                    ZipBrowserNavKey(
                        zipFilePath = key.zipFilePath,
                        entryPath = folder.entryPath,
                        archiveName = key.archiveName,
                    )
                )
            },
            onOpenFile = { file ->
                if (!viewModel.rejectIfNameUnreadable(file)) {
                    val previewKey = ZipEntryPreviewNavKey(
                        zipFilePath = file.archivePath,
                        entryPath = file.entryPath,
                    )
                    viewModel.putPreviewSiblings(previewKey, file)
                    navigationHandler.navigate(previewKey)
                }
            },
            onOpenNestedArchive = { archivePath, name ->
                navigationHandler.navigate(
                    ZipBrowserNavKey(zipFilePath = archivePath, archiveName = name)
                )
            },
            onOpenPdf = { contentUri, title ->
                navigationHandler.navigate(
                    PdfViewerNavKey(
                        contentUri = contentUri,
                        isLocalContent = true,
                        isFromZip = true,
                        title = title,
                    )
                )
            },
            onSearch = {
                navigationHandler.navigate(
                    ZipSearchNavKey(
                        zipFilePath = key.zipFilePath,
                        entryPath = key.entryPath,
                        archiveName = key.archiveName,
                    )
                )
            },
            onEntryMenuClicked = viewModel::onEntryMenuClicked,
            onExtractAll = extractAllInfo?.let { viewModel::onExtractAllClicked },
        )
    }
}
