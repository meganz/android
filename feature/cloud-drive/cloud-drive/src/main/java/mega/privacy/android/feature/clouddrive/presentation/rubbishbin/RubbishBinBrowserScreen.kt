package mega.privacy.android.feature.clouddrive.presentation.rubbishbin

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.rememberMultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionActionsEffect
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionModeBottomBar
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.clouddrive.presentation.clouddrive.view.TopBarWithNoConnectionPrompt
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.FolderBrowserViewModel
import mega.privacy.android.feature.clouddrive.presentation.folderbrowser.view.FolderBrowserContent
import mega.privacy.android.feature.clouddrive.presentation.rubbishbin.view.ClearRubbishBinDialog
import mega.privacy.android.feature.clouddrive.presentation.rubbishbin.view.RubbishBinAppBarAction
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.state.isMainNavBarRoot
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.RubbishBinNavKey
import mega.privacy.android.navigation.destination.SearchNavKey
import mega.privacy.android.navigation.extensions.rememberMegaNavigator
import mega.privacy.android.shared.nodes.components.NodeSelectionModeAppBar
import mega.privacy.android.shared.nodes.selection.rememberPagedNodeSelection
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The paged rubbish bin: the rubbish bin scaffold around the paged folder content, so the root
 * pages exactly like its folders do. Replaces [RubbishBinScreen] behind
 * [mega.privacy.android.domain.featuretoggle.ApiFeatures.RubbishBinPagination].
 *
 * @param isRootDirectory whether the rubbish bin itself is shown, with its fixed title and the
 * Empty action, rather than one of its folders
 * @param viewModel the folder browser of the rubbish bin folder
 */
@SuppressLint("ComposeModifierMissing")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RubbishBinBrowserScreen(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
    isRootDirectory: Boolean,
    nodeOptionsActionViewModel: NodeOptionsActionViewModel,
    viewModel: FolderBrowserViewModel,
    rubbishBinActionViewModel: RubbishBinActionViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val rubbishBinActionUiState by rubbishBinActionViewModel.uiState.collectAsStateWithLifecycle()
    val nodeActionState by nodeOptionsActionViewModel.uiState.collectAsStateWithLifecycle()
    val megaNavigator = rememberMegaNavigator()
    val multiNodeActionHandler = rememberMultiNodeActionHandler(
        viewModel = nodeOptionsActionViewModel,
        navigationHandler = navigationHandler,
        megaNavigator = megaNavigator,
    )
    val snackbarHostState = LocalSnackBarHostState.current
    val coroutineScope = rememberCoroutineScope()
    var showClearRubbishBinDialog by rememberSaveable { mutableStateOf(false) }

    val selection = rememberPagedNodeSelection(
        items = uiState.items,
        reconcileVersion = uiState.reconcileVersion,
    )
    NodeSelectionActionsEffect(
        selection = selection,
        nodeSourceType = NodeSourceType.RUBBISH_BIN,
        uiState = nodeActionState,
        onIntent = nodeOptionsActionViewModel::processIntent,
    )

    BackHandler(enabled = selection.isInSelectionMode) {
        selection.deselectAll()
    }

    EventEffect(
        event = rubbishBinActionUiState.messageEvent,
        onConsumed = rubbishBinActionViewModel::onMessageShown,
    ) { message ->
        coroutineScope.launch {
            snackbarHostState?.showSnackbar(message.get(context))
        }
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
        topBar = {
            val folderId = uiState.currentFolderId
            TopBarWithNoConnectionPrompt(isOfflineMode = uiState.isOfflineMode) {
                if (selection.isInSelectionMode) {
                    NodeSelectionModeAppBar(
                        modifier = Modifier.testTag(RUBBISH_BIN_BROWSER_SELECTION_MODE_APP_BAR_TAG),
                        selection = selection,
                        total = uiState.total,
                    )
                } else {
                    MegaTopAppBar(
                        modifier = Modifier.testTag(RUBBISH_BIN_BROWSER_MAIN_APP_BAR_TAG),
                        navigationType = if (isRootDirectory && isMainNavBarRoot(RubbishBinNavKey::class)) {
                            AppBarNavigationType.None
                        } else {
                            AppBarNavigationType.Back(navigationHandler::back)
                        },
                        title = if (isRootDirectory) {
                            stringResource(sharedR.string.general_section_rubbish_bin)
                        } else {
                            uiState.title.text
                        },
                        maxActionsToShow = if (isRootDirectory) 1 else 2,
                        actions = if (folderId != null && uiState.items.isNotEmpty()) {
                            buildList {
                                add(MenuActionWithClick(RubbishBinAppBarAction.Search) {
                                    navigationHandler.navigate(
                                        SearchNavKey(
                                            parentHandle = folderId.longValue,
                                            nodeSourceType = NodeSourceType.RUBBISH_BIN,
                                        )
                                    )
                                })
                                if (isRootDirectory) {
                                    // Emptying the rubbish bin needs the server, so the action
                                    // is not offered without a connection.
                                    if (!uiState.isOfflineMode) {
                                        add(MenuActionWithClick(RubbishBinAppBarAction.Empty) {
                                            showClearRubbishBinDialog = true
                                        })
                                    }
                                } else {
                                    add(MenuActionWithClick(RubbishBinAppBarAction.More) {
                                        navigationHandler.navigate(
                                            NodeOptionsBottomSheetNavKey(
                                                nodeHandle = folderId.longValue,
                                                nodeSourceType = NodeSourceType.RUBBISH_BIN,
                                                partiallyExpand = false,
                                            )
                                        )
                                    })
                                }
                            }
                        } else {
                            emptyList()
                        },
                    )
                }
            }
        },
        bottomBar = {
            @SuppressLint("ComposeViewModelForwarding")
            NodeSelectionModeBottomBar(
                modifier = Modifier.testTag(RUBBISH_BIN_BROWSER_SELECTION_MODE_BOTTOM_BAR_TAG),
                availableActions = nodeActionState.availableActions,
                visibleActions = nodeActionState.visibleActions,
                visible = nodeActionState.visibleActions.isNotEmpty() && selection.isInSelectionMode,
                multiNodeActionHandler = multiNodeActionHandler,
                isSelecting = selection.isSelecting,
                selectedNodes = selection.selectedNodes,
            )
        },
    ) { innerPadding ->
        FolderBrowserContent(
            isTabContent = false,
            navigationHandler = navigationHandler,
            uiState = uiState,
            showUploadOptionsBottomSheet = false,
            onToggleShowUploadOptionsBottomSheet = {},
            contentPadding = innerPadding,
            onAction = viewModel::processAction,
            onNavigateBack = navigationHandler::back,
            onTransfer = onTransfer,
            onSortNodes = viewModel::setCloudSortOrder,
            selection = selection,
            navigateToFolder = { folder, nodeSourceType ->
                navigationHandler.navigate(
                    CloudDriveNavKey(
                        nodeHandle = folder.id.longValue,
                        nodeName = folder.name,
                        nodeSourceType = nodeSourceType,
                    )
                )
            },
            emptyContent = { modifier ->
                EmptyStateView(
                    modifier = modifier.testTag(NODES_EMPTY_VIEW_VISIBLE),
                    imagePainter = painterResource(
                        if (isRootDirectory) {
                            iconPackR.drawable.ic_empty_trash_glass
                        } else {
                            iconPackR.drawable.ic_empty_folder_glass
                        }
                    ),
                    title = stringResource(
                        if (isRootDirectory) {
                            sharedR.string.annotated_empty_rubbish_bin_menu
                        } else {
                            sharedR.string.annotated_empty_folder
                        }
                    ),
                )
            },
        )
    }

    if (showClearRubbishBinDialog) {
        ClearRubbishBinDialog(
            onDismiss = { showClearRubbishBinDialog = false },
            onClearRubbishBin = rubbishBinActionViewModel::clearRubbishBin,
        )
    }
}

internal const val RUBBISH_BIN_BROWSER_MAIN_APP_BAR_TAG = "rubbish_bin_browser_screen:main_app_bar"
internal const val RUBBISH_BIN_BROWSER_SELECTION_MODE_APP_BAR_TAG =
    "rubbish_bin_browser_screen:selection_mode_app_bar"
internal const val RUBBISH_BIN_BROWSER_SELECTION_MODE_BOTTOM_BAR_TAG =
    "rubbish_bin_browser_screen:selection_mode_bottom_bar"
