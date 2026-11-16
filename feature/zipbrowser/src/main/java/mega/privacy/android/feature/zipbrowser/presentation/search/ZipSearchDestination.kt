package mega.privacy.android.feature.zipbrowser.presentation.search

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import de.palm.composestateevents.StateEventWithContentTriggered
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.indicators.LargeHUD
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.android.core.ui.modifiers.calculateSafeBottomPadding
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFolderNode
import mega.privacy.android.core.nodecomponents.sheet.options.HandleNodeOptionsActionResult
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.feature.zipbrowser.model.ZipNotEnoughSpace
import mega.privacy.android.feature.zipbrowser.presentation.browser.rememberZipEntryOpener
import mega.privacy.android.feature.zipbrowser.presentation.browser.view.ZipBrowserErrorView
import mega.privacy.android.feature.zipbrowser.presentation.browser.view.ZipEntryOpenEffect
import mega.privacy.android.feature.zipbrowser.presentation.browser.view.ZipNotEnoughSpaceDialog
import mega.privacy.android.feature.zipbrowser.presentation.preview.view.ZipPasswordDialog
import mega.privacy.android.feature.zipbrowser.presentation.search.model.ZipSearchUiState
import mega.privacy.android.feature.zipbrowser.presentation.search.model.toFilterChips
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import mega.privacy.android.navigation.destination.ZipBrowserNavKey
import mega.privacy.android.navigation.destination.ZipEntryPreviewNavKey
import mega.privacy.android.navigation.destination.ZipSearchNavKey
import mega.privacy.android.navigation.destination.contentKey
import mega.privacy.android.shared.nodes.components.NodesView
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.selection.rememberNodeSelectionState
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.search.presentation.SearchShellScaffold
import mega.privacy.android.shared.search.presentation.model.SearchEmptyContent
import mega.privacy.android.shared.search.presentation.model.SearchFilterOptions
import mega.privacy.android.shared.search.presentation.model.SearchShellState

/**
 * Registers the search over an archive, on the same shell every other search in the app uses.
 */
fun EntryProviderScope<NavKey>.zipSearchScreen(
    navigationHandler: NavigationHandler,
    transferHandler: TransferHandler,
) {
    entry<ZipSearchNavKey>(clazzContentKey = ZipSearchNavKey::contentKey) { key ->
        val viewModel = hiltViewModel<ZipSearchViewModel, ZipSearchViewModel.Factory>(
            creationCallback = { factory ->
                factory.create(
                    ZipSearchViewModel.Args(
                        archivePath = key.zipFilePath,
                        entryPath = key.entryPath,
                        archiveName = key.archiveName,
                    )
                )
            }
        )

        // The options sheet hands the tapped action back to the screen that opened it.
        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel =
                hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                    creationCallback = { factory -> factory.create(NodeSourceType.ZIP_BROWSER) }
                ),
            navigationHandler = navigationHandler,
            onTransfer = transferHandler::setTransferEvent,
        )

        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        ZipSearchScreen(
            uiState = uiState,
            onQueryChanged = viewModel::onQueryChanged,
            onBack = navigationHandler::back,
            filterOptionsProvider = viewModel::filterOptions,
            onFilterOptionSelected = viewModel::onFilterOptionSelected,
            onRetry = viewModel::onRetry,
            onOpenEntry = viewModel::openEntry,
            onEntryOpenEventConsumed = viewModel::onEntryOpenEventConsumed,
            onPasswordEntered = viewModel::onPasswordEntered,
            onPasswordPromptDismissed = viewModel::onPasswordPromptDismissed,
            onEntryMenuClicked = viewModel::onEntryMenuClicked,
            onEntryOptionsEventConsumed = viewModel::onEntryOptionsEventConsumed,
            onOpenFolder = { folder ->
                navigationHandler.navigate(
                    ZipBrowserNavKey(
                        zipFilePath = key.zipFilePath,
                        entryPath = folder.entryPath,
                        archiveName = key.archiveName,
                    )
                )
            },
            onOpenImage = { file ->
                if (!viewModel.rejectIfNameUnreadable(file)) {
                    val previewKey = ZipEntryPreviewNavKey(
                        zipFilePath = file.archivePath,
                        entryPath = file.entryPath,
                    )
                    viewModel.putPreviewSiblings(previewKey)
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
            onOpenEntryOptions = { file ->
                navigationHandler.navigate(
                    NodeOptionsBottomSheetNavKey(
                        nodeHandle = file.id.longValue,
                        nodeSourceType = NodeSourceType.ZIP_BROWSER,
                        zipFilePath = key.zipFilePath,
                        zipEntryPath = file.entryPath,
                    )
                )
            },
        )
    }
}

@SuppressLint("ComposeModifierMissing")
@Composable
private fun ZipSearchScreen(
    uiState: ZipSearchUiState,
    onQueryChanged: (String) -> Unit,
    onBack: () -> Unit,
    filterOptionsProvider: (filterId: String) -> SearchFilterOptions?,
    onFilterOptionSelected: (filterId: String, optionId: String?) -> Unit,
    onRetry: () -> Unit,
    onOpenEntry: (ZipEntryTypedFileNode) -> Unit,
    onEntryOpenEventConsumed: () -> Unit,
    onPasswordEntered: (CharArray) -> Unit,
    onPasswordPromptDismissed: () -> Unit,
    onEntryMenuClicked: (ZipEntryTypedFileNode) -> Unit,
    onEntryOptionsEventConsumed: () -> Unit,
    onOpenFolder: (ZipEntryTypedFolderNode) -> Unit,
    onOpenImage: (ZipEntryTypedFileNode) -> Unit,
    onOpenNestedArchive: (archivePath: String, name: String) -> Unit,
    onOpenPdf: (contentUri: String, title: String) -> Unit,
    onOpenEntryOptions: (ZipEntryTypedFileNode) -> Unit,
) {
    val snackbarHostState = LocalSnackBarHostState.current
    val showMessage: suspend (String) -> Unit = { message ->
        snackbarHostState?.showAutoDurationSnackbar(message)
    }
    var notEnoughSpace by remember { mutableStateOf<ZipNotEnoughSpace?>(null) }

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
        resources = LocalResources.current,
    )

    notEnoughSpace?.let { space ->
        ZipNotEnoughSpaceDialog(
            fileName = space.fileName,
            bytesToFree = space.bytesToFree,
            onDismiss = { notEnoughSpace = null },
        )
    }

    EventEffect(
        event = uiState.entryOptionsEvent,
        onConsumed = onEntryOptionsEventConsumed,
        action = onOpenEntryOptions,
    )

    (uiState.passwordPromptEvent as? StateEventWithContentTriggered<Boolean>)?.let { prompt ->
        ZipPasswordDialog(
            onPasswordEntered = onPasswordEntered,
            onDismiss = onPasswordPromptDismissed,
            isPasswordIncorrect = prompt.content,
        )
    }

    ZipSearchContent(
        uiState = uiState,
        onQueryChanged = onQueryChanged,
        onBack = onBack,
        filterOptionsProvider = filterOptionsProvider,
        onFilterOptionSelected = onFilterOptionSelected,
        onRetry = onRetry,
        onOpenFolder = onOpenFolder,
        onOpenImage = onOpenImage,
        onOpenEntry = onOpenEntry,
        onEntryMenuClicked = onEntryMenuClicked,
    )
}

/**
 * The search bar, the filter chips and the results, without the viewers and dialogs that the
 * results open.
 */
@Composable
internal fun ZipSearchContent(
    uiState: ZipSearchUiState,
    onQueryChanged: (String) -> Unit,
    onBack: () -> Unit,
    filterOptionsProvider: (filterId: String) -> SearchFilterOptions?,
    onFilterOptionSelected: (filterId: String, optionId: String?) -> Unit,
    onRetry: () -> Unit,
    onOpenFolder: (ZipEntryTypedFolderNode) -> Unit,
    onOpenImage: (ZipEntryTypedFileNode) -> Unit,
    onOpenEntry: (ZipEntryTypedFileNode) -> Unit,
    onEntryMenuClicked: (ZipEntryTypedFileNode) -> Unit,
    modifier: Modifier = Modifier,
) {
    SearchShellScaffold(
        modifier = modifier,
        state = SearchShellState(
            searchText = uiState.query,
            searchedQuery = uiState.query,
            placeholder = LocalizedText.StringRes(
                resId = sharedR.string.search_placeholder_folder,
                formatArgs = listOf(uiState.scopeName),
            ),
            // The results slot also shows the load error, so the shell must reach it whatever
            // was typed.
            isPreSearch = uiState.isPreSearch && uiState.loadError == null,
            isEmpty = uiState.isEmpty && uiState.loadError == null,
            isRecentSearchesLoading = false,
            filters = uiState.toFilterChips(),
        ),
        landingContent = SearchEmptyContent(
            title = LocalizedText.StringRes(sharedR.string.search_landing_title),
            description = LocalizedText.StringRes(sharedR.string.search_landing_subtitle),
            image = iconPackR.drawable.ic_search_02,
        ),
        emptyContent = SearchEmptyContent(
            title = LocalizedText.StringRes(sharedR.string.photos_search_empty_state_title),
            description = LocalizedText.StringRes(
                sharedR.string.photos_search_empty_state_description
            ),
            image = iconPackR.drawable.ic_search_02,
        ),
        onSearchTextChange = onQueryChanged,
        onBack = onBack,
        onRecentSearchSelected = onQueryChanged,
        onClearRecentSearches = {},
        filterOptionsProvider = filterOptionsProvider,
        onFilterOptionSelected = onFilterOptionSelected,
        // The shell has already placed the results below the search bar, so only the bottom inset
        // is left for the list; applying the whole padding again leaves a top-bar-high gap.
        resultsContent = { contentPadding ->
            val loadError = uiState.loadError
            if (loadError != null) {
                ZipBrowserErrorView(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(ZIP_SEARCH_ERROR_TAG),
                    cause = loadError,
                    archiveName = uiState.archiveName,
                    onRetry = onRetry,
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    NodesView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(ZIP_SEARCH_RESULTS_TAG),
                        listContentPadding = PaddingValues(
                            bottom = contentPadding.calculateSafeBottomPadding()
                        ),
                        listState = rememberLazyListState(),
                        gridState = rememberLazyGridState(),
                        items = uiState.results,
                        highlightText = uiState.query,
                        // The options sheet can only take a single file out of the archive, so
                        // a folder result offers no options here.
                        hasMenu = { node -> node is ZipEntryTypedFileNode },
                        onMenuClicked = { node ->
                            (node as? ZipEntryTypedFileNode)?.let(onEntryMenuClicked)
                        },
                        onItemClicked = { node ->
                            when (node) {
                                is ZipEntryTypedFolderNode -> onOpenFolder(node)
                                is ZipEntryTypedFileNode ->
                                    // Only an image stays in the browser, where the pager can
                                    // swipe between the image results. Everything else needs
                                    // its bytes on disk first.
                                    if (node.type is ImageFileTypeInfo && !node.isNestedArchive) {
                                        onOpenImage(node)
                                    } else {
                                        onOpenEntry(node)
                                    }
                            }
                        },
                        onLongClicked = {},
                        sortConfiguration = NodeSortConfiguration.default,
                        isListView = true,
                        showSortOrder = false,
                        showChangeViewType = false,
                        showLinkIcon = false,
                        nodeSelectionState = rememberNodeSelectionState(),
                    )
                    uiState.extractingEntry?.let { extracting ->
                        val announcement = stringResource(
                            sharedR.string.zip_browser_opening_entry,
                            extracting.name,
                        )
                        LargeHUD(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .testTag(ZIP_SEARCH_ENTRY_OPEN_PROGRESS_TAG)
                                .semantics {
                                    contentDescription = announcement
                                    liveRegion = LiveRegionMode.Polite
                                }
                        )
                    }
                }
            }
        },
    )
}

@CombinedThemePreviews
@Composable
private fun ZipSearchContentPreview() {
    AndroidThemeForPreviews {
        ZipSearchContent(
            uiState = ZipSearchUiState(
                scopeName = "archive.zip",
                archiveName = "archive.zip",
                isPreSearch = false,
                dateModifiedFilter = DateFilterOption.Last7Days,
            ),
            onQueryChanged = {},
            onBack = {},
            filterOptionsProvider = { null },
            onFilterOptionSelected = { _, _ -> },
            onRetry = {},
            onOpenFolder = {},
            onOpenImage = {},
            onOpenEntry = {},
            onEntryMenuClicked = {},
        )
    }
}

internal const val ZIP_SEARCH_RESULTS_TAG = "zip_search:results"
internal const val ZIP_SEARCH_ENTRY_OPEN_PROGRESS_TAG = "zip_search:entry_open_progress"
internal const val ZIP_SEARCH_ERROR_TAG = "zip_search:error"
