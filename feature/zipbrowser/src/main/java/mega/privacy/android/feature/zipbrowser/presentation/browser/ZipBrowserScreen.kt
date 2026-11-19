package mega.privacy.android.feature.zipbrowser.presentation.browser

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.StateEventWithContentTriggered
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.indicators.LargeHUD
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserListState
import mega.privacy.android.feature.zipbrowser.model.ZipNotEnoughSpace
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserAction
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserUiState
import mega.privacy.android.core.nodecomponents.action.MultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionModeBottomBar
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.SaveToMegaMenuAction
import mega.privacy.android.feature.zipbrowser.menu.CopyToMegaMenuAction
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFolderNode
import mega.privacy.android.feature.zipbrowser.presentation.browser.view.ZipEntryOpenEffect
import mega.privacy.android.feature.zipbrowser.presentation.browser.view.ZipBatchExtractionEffect
import mega.privacy.android.feature.zipbrowser.presentation.browser.view.ZipBrowserContent
import mega.privacy.android.feature.zipbrowser.presentation.extractall.view.ZipExtractAllMenuAction
import mega.privacy.android.feature.zipbrowser.presentation.browser.view.ZipNotEnoughSpaceDialog
import mega.privacy.android.feature.zipbrowser.presentation.preview.view.ZipPasswordDialog
import mega.privacy.android.shared.nodes.components.NodeSelectionModeAppBar
import mega.privacy.android.shared.nodes.selection.rememberNodeSelection
import mega.privacy.android.shared.resources.R as sharedR

/**
 * One folder of a local archive, on the same scaffold and app bar the Cloud Drive uses.
 */
@SuppressLint("ComposeModifierMissing")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ZipBrowserScreen(
    uiState: ZipBrowserUiState,
    onPasswordEntered: (CharArray) -> Unit,
    onPasswordPromptDismissed: () -> Unit,
    onAction: (ZipBrowserAction) -> Unit,
    onSaveSelection: (List<String>) -> Unit,
    onUploadSelection: (List<String>) -> Unit,
    onExtractedForUpload: (rootPaths: List<String>) -> Unit,
    onFolderPickerLaunched: () -> Unit,
    onDestinationPicked: (String) -> Unit,
    onDestinationPickerDismissed: () -> Unit,
    onBatchFinishedEventConsumed: () -> Unit,
    onEntryOpenEventConsumed: () -> Unit,
    onOpenEntry: (ZipEntryTypedFileNode) -> Unit,
    onBack: () -> Unit,
    onOpenFolder: (ZipEntryTypedFolderNode) -> Unit,
    onOpenFile: (ZipEntryTypedFileNode) -> Unit,
    onOpenNestedArchive: (archivePath: String, name: String) -> Unit,
    onOpenPdf: (contentUri: String, title: String) -> Unit,
    onEntryMenuClicked: (TypedNode) -> Unit,
    onSearch: () -> Unit,
    onExtractAll: (() -> Unit)? = null,
) {
    val listState = uiState.listState
    val items = (listState as? ZipBrowserListState.Data)?.items.orEmpty()
    val selection = rememberNodeSelection<TypedNode>(items = items)
    val snackbarHostState = LocalSnackBarHostState.current
    val resources = LocalResources.current
    val showMessage: suspend (String) -> Unit = remember(snackbarHostState) {
        { message -> snackbarHostState?.showAutoDurationSnackbar(message) }
    }
    var notEnoughSpace by remember { mutableStateOf<ZipNotEnoughSpace?>(null) }

    val selectionActionHandler =
        remember(onSaveSelection, onUploadSelection, selection) {
            MultiNodeActionHandler { action, nodes ->
                val entryPaths = nodes.mapNotNull { it.entryPath }
                when (action) {
                    is DownloadMenuAction -> onSaveSelection(entryPaths)
                    is SaveToMegaMenuAction -> onUploadSelection(entryPaths)
                }
                selection.deselectAll()
            }
        }

    val context = LocalContext.current
    val destinationPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri == null) {
            onDestinationPickerDismissed()
        } else {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            onDestinationPicked(uri.toString())
        }
    }
    EventEffect(event = uiState.folderPickerEvent, onConsumed = onFolderPickerLaunched) {
        destinationPicker.launch(null)
    }

    ZipBatchExtractionEffect(
        event = uiState.batchFinishedEvent,
        onConsumed = onBatchFinishedEventConsumed,
        onExtractedForUpload = onExtractedForUpload,
        showMessage = showMessage,
        resources = resources,
    )

    ZipEntryOpenEffect(
        event = uiState.entryOpenEvent,
        onConsumed = onEntryOpenEventConsumed,
        onOpen = rememberZipEntryOpener(
            onOpenArchive = onOpenNestedArchive,
            onOpenPdf = onOpenPdf,
            showMessage = showMessage,
        ),
        onNotEnoughSpace = { notEnoughSpace = it },
        showMessage = showMessage,
        resources = resources,
    )

    notEnoughSpace?.let { space ->
        ZipNotEnoughSpaceDialog(
            fileName = space.fileName,
            bytesToFree = space.bytesToFree,
            onDismiss = { notEnoughSpace = null },
        )
    }

    (uiState.passwordPromptEvent as? StateEventWithContentTriggered<Boolean>)?.let { prompt ->
        ZipPasswordDialog(
            onPasswordEntered = onPasswordEntered,
            onDismiss = onPasswordPromptDismissed,
            isPasswordIncorrect = prompt.content,
        )
    }

    BackHandler(enabled = selection.isInSelectionMode) {
        selection.deselectAll()
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        topBar = {
            if (selection.isInSelectionMode) {
                NodeSelectionModeAppBar(
                    modifier = Modifier.testTag(ZIP_BROWSER_SELECTION_MODE_APP_BAR_TAG),
                    selection = selection,
                )
            } else {
                MegaTopAppBar(
                    modifier = Modifier.testTag(ZIP_BROWSER_APP_BAR_TAG),
                    title = listState.title,
                    navigationType = AppBarNavigationType.Back(onBack),
                    actions = buildList {
                        if (items.isNotEmpty()) {
                            add(MenuActionWithClick(CommonMenuAction.Search) { onSearch() })
                        }
                        if (onExtractAll != null) {
                            add(MenuActionWithClick(ZipExtractAllMenuAction) { onExtractAll() })
                        }
                    },
                )
            }
        },
        bottomBar = {
            NodeSelectionModeBottomBar(
                modifier = Modifier.testTag(ZIP_BROWSER_SELECTION_MODE_BOTTOM_BAR_TAG),
                availableActions = SELECTION_ACTIONS,
                visible = selection.isInSelectionMode,
                multiNodeActionHandler = selectionActionHandler,
                selectedNodes = selection.selectedNodes,
                isSelecting = selection.isSelecting,
            )
        },
        content = { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                ZipBrowserContent(
                    listState = listState,
                    selection = selection,
                    onAction = onAction,
                    onOpenFolder = onOpenFolder,
                    // Only an image stays in the browser, where the pager can swipe between the
                    // images of the folder. Everything else needs its bytes on disk first.
                    onOpenFile = { file ->
                        if (file.type is ImageFileTypeInfo && !file.isNestedArchive) {
                            onOpenFile(file)
                        } else {
                            onOpenEntry(file)
                        }
                    },
                    onEntryMenuClicked = onEntryMenuClicked,
                    contentPadding = innerPadding,
                )
                uiState.extractingEntry?.let { extracting ->
                    val announcement = stringResource(
                        sharedR.string.zip_browser_opening_entry,
                        extracting.name,
                    )
                    LargeHUD(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag(ZIP_BROWSER_ENTRY_OPEN_PROGRESS_TAG)
                            .semantics {
                                contentDescription = announcement
                                liveRegion = LiveRegionMode.Polite
                            }
                    )
                }
            }
        },
    )
}

private val SELECTION_ACTIONS = listOf(DownloadMenuAction(), CopyToMegaMenuAction())

private val TypedNode.entryPath: String?
    get() = (this as? ZipEntryTypedFileNode)?.entryPath
        ?: (this as? ZipEntryTypedFolderNode)?.entryPath

internal const val ZIP_BROWSER_APP_BAR_TAG = "zip_browser_screen:app_bar"
internal const val ZIP_BROWSER_SELECTION_MODE_APP_BAR_TAG =
    "zip_browser_screen:selection_mode_app_bar"
internal const val ZIP_BROWSER_SELECTION_MODE_BOTTOM_BAR_TAG =
    "zip_browser_screen:selection_mode_bottom_bar"
internal const val ZIP_BROWSER_ENTRY_OPEN_PROGRESS_TAG =
    "zip_browser_screen:entry_open_progress"
