package mega.privacy.android.feature.clouddrive.presentation.folderlink

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.button.InlineAnchoredButtonGroup
import mega.android.core.ui.components.surface.BoxSurface
import mega.android.core.ui.components.surface.SurfaceColor
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.android.core.ui.modifiers.applyScrollToHideBehavior
import mega.android.core.ui.modifiers.excludingBottomPadding
import mega.android.core.ui.modifiers.rememberScrollToHideBehavior
import mega.privacy.android.core.nodecomponents.action.HandleNodeAction3
import mega.privacy.android.core.nodecomponents.action.MultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionHandler
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionActionsEffect
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionModeBottomBar
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.SaveToMegaMenuAction
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.core.transfers.widget.TransfersToolbarWidget
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.clouddrive.presentation.clouddrive.view.CloudDriveEmptyView
import mega.privacy.android.feature.clouddrive.presentation.clouddrive.view.trackAnalyticsEvent
import mega.privacy.android.feature.clouddrive.presentation.folderlink.model.FolderLinkAction
import mega.privacy.android.feature.clouddrive.presentation.folderlink.model.FolderLinkContentState
import mega.privacy.android.feature.clouddrive.presentation.folderlink.model.FolderLinkUiState
import mega.privacy.android.feature.clouddrive.presentation.folderlink.view.FolderLinkGuestBanner
import mega.privacy.android.feature.clouddrive.presentation.publiclink.model.PublicLinkShareAction
import mega.privacy.android.feature.clouddrive.presentation.publiclink.model.startPublicLinkShareIntent
import mega.privacy.android.feature.clouddrive.presentation.publiclink.view.DecryptionKeyDialog
import mega.privacy.android.feature.clouddrive.presentation.publiclink.view.ExpiredLinkView
import mega.privacy.android.feature.clouddrive.presentation.publiclink.view.UnavailableLinkView
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.navigation.contract.state.LocalMiniAudioPlayer
import mega.privacy.android.navigation.contract.transition.fadeTransition
import mega.privacy.android.navigation.destination.MediaDiscoveryNavKey
import mega.privacy.android.navigation.destination.SearchNavKey
import mega.privacy.android.navigation.destination.TransfersNavKey
import mega.privacy.android.shared.ads.NewAdsContainer
import mega.privacy.android.shared.ads.rewarded.RewardedAdGateHandler
import mega.privacy.android.shared.nodes.components.NodeSelectionModeAppBar
import mega.privacy.android.shared.nodes.components.NodeSkeletons
import mega.privacy.android.shared.nodes.components.NodesView
import mega.privacy.android.shared.nodes.components.NodesViewSkeleton
import mega.privacy.android.shared.nodes.components.ScrollToHideNodeHeaderItem
import mega.privacy.android.shared.nodes.components.SortBottomSheet
import mega.privacy.android.shared.nodes.components.SortBottomSheetResult
import mega.privacy.android.shared.nodes.components.rememberDynamicSpanCount
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.selection.NodeSelection
import mega.privacy.android.shared.nodes.selection.rememberNodeSelection
import mega.privacy.android.shared.nodes.selection.rememberPagedNodeSelection
import mega.privacy.android.shared.resources.R as sharedR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FolderLinkScreen(
    uiState: FolderLinkUiState,
    onProcessAction: (FolderLinkAction) -> Unit,
    nodeOptionsActionViewModel: NodeOptionsActionViewModel,
    navigationHandler: NavigationHandler,
    singleNodeActionHandler: SingleNodeActionHandler,
    selectionModeActionHandler: MultiNodeActionHandler,
    rewardedAdGate: RewardedAdGateHandler,
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    onTransfer: (TransferTriggerEvent) -> Unit,
    onCreateAccountClicked: () -> Unit,
    onLoginClicked: () -> Unit,
) {
    val nodeOptionsActionUiState by nodeOptionsActionViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isListView = uiState.currentViewType == ViewType.LIST
    val spanCount = rememberDynamicSpanCount(isListView = isListView)
    val sortBottomSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var showSortBottomSheet by rememberSaveable { mutableStateOf(false) }
    val isLoaded = uiState.contentState is FolderLinkContentState.Loaded

    // A paged folder link selects the loaded rows only
    val selection = if (uiState.isPaged) {
        rememberPagedNodeSelection(
            items = uiState.items,
            reconcileVersion = uiState.reconcileVersion,
        )
    } else {
        rememberNodeSelection(items = uiState.items)
    }

    NodeSelectionActionsEffect(
        selection = selection,
        nodeSourceType = NodeSourceType.FOLDER_LINK,
        uiState = nodeOptionsActionUiState,
        onIntent = nodeOptionsActionViewModel::processIntent,
    )

    val scrollToHideBehavior = rememberScrollToHideBehavior()

    // Folders open within this screen, so the new folder starts at the top of an unscrolled list
    LaunchedEffect(uiState.currentFolderNode?.id) {
        scrollToHideBehavior.reset()
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        scrollToHideBehavior = scrollToHideBehavior,
        topBar = {
            if (selection.isInSelectionMode) {
                NodeSelectionModeAppBar(selection = selection, total = uiState.total)
            } else {
                MegaTopAppBar(
                    modifier = Modifier.testTag(FOLDER_LINK_APP_BAR_TAG),
                    title = uiState.title.text,
                    subtitle = uiState.subTitle?.text,
                    navigationType = if (uiState.isRootFolder) {
                        AppBarNavigationType.Close {
                            onProcessAction(FolderLinkAction.BackPressed)
                        }
                    } else {
                        AppBarNavigationType.Back {
                            onProcessAction(FolderLinkAction.BackPressed)
                        }
                    },
                    trailingIcons = {
                        TransfersToolbarWidget {
                            onNavigate(TransfersNavKey())
                        }
                    },
                    actions = buildList {
                        if (isLoaded && uiState.items.isNotEmpty()) {
                            add(MenuActionWithClick(CommonMenuAction.Search) {
                                onNavigate(
                                    SearchNavKey(
                                        nodeSourceType = NodeSourceType.FOLDER_LINK,
                                        parentHandle = uiState.currentFolderNode?.id?.longValue
                                            ?: -1L,
                                        folderLinkUrl = uiState.url,
                                    )
                                )
                            })
                        }
                        if (isLoaded && uiState.isRootFolder) {
                            add(MenuActionWithClick(PublicLinkShareAction) {
                                context.startPublicLinkShareIntent(
                                    link = uiState.shareUrl,
                                    title = uiState.title.get(context)
                                )
                            })
                        }
                    }
                )
            }
        },
        bottomBar = {
            BoxSurface(
                surfaceColor = if (selection.isInSelectionMode) {
                    SurfaceColor.None
                } else {
                    SurfaceColor.Surface1
                }
            ) {
                NewAdsContainer(
                    modifier = Modifier.fillMaxWidth(),
                    onNavigate = navigationHandler::navigate,
                    showAdsForScreen = uiState.shouldShowAdsForLink,
                ) { modifier ->
                    val folderNode = uiState.currentFolderNode
                    val showsFolderActions =
                        folderNode != null && isLoaded && uiState.items.isNotEmpty()
                    // Only the folder action buttons inset themselves from the navigation bar;
                    // without them the mini player is the last thing above the ad slot.
                    val miniPlayerAppliesNavigationBarsPadding = !showsFolderActions
                    Column(modifier = modifier.fillMaxWidth()) {
                        if (!selection.isInSelectionMode) {
                            LocalMiniAudioPlayer.current(
                                Modifier.fillMaxWidth(),
                                miniPlayerAppliesNavigationBarsPadding,
                            )
                        }
                        if (selection.isInSelectionMode) {
                            NodeSelectionModeBottomBar(
                                availableActions = nodeOptionsActionUiState.availableActions,
                                visibleActions = nodeOptionsActionUiState.visibleActions,
                                visible = nodeOptionsActionUiState.visibleActions.isNotEmpty(),
                                multiNodeActionHandler = selectionModeActionHandler,
                                selectedNodes = selection.selectedNodes,
                                isSelecting = false,
                            )
                        } else if (showsFolderActions && folderNode != null) {
                            InlineAnchoredButtonGroup(
                                modifier = Modifier.testTag(FOLDER_LINK_BOTTOM_BAR_TAG),
                                primaryButtonText = stringResource(sharedR.string.node_option_save_to_mega),
                                primaryButtonLeadingIcon = rememberVectorPainter(IconPack.Medium.Thin.Outline.CloudUpload),
                                onPrimaryButtonClick = {
                                    singleNodeActionHandler(SaveToMegaMenuAction(), folderNode)
                                },
                                textOnlyButtonText = stringResource(sharedR.string.general_save_to_device),
                                onTextOnlyButtonClick = {
                                    singleNodeActionHandler(DownloadMenuAction(), folderNode)
                                },
                                applyInsets = true
                            )
                        }
                    }
                }
            }
        },
    ) { contentPadding ->
        FolderLinkContent(
            uiState = uiState,
            selection = selection,
            isListView = isListView,
            spanCount = spanCount,
            onNavigate = onNavigate,
            onAction = { action ->
                // Intercept file clicks
                if (action is FolderLinkAction.ItemClicked && action.node is TypedFileNode) {
                    rewardedAdGate.requestAction { onProcessAction(action) }
                } else {
                    onProcessAction(action)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding.excludingBottomPadding()),
            bottomPadding = contentPadding.calculateBottomPadding(),
            onShowSortBottomSheet = { showSortBottomSheet = true },
            onMediaDiscoveryClicked = {
                selection.deselectAll()
                onNavigate(
                    MediaDiscoveryNavKey(
                        nodeHandle = uiState.currentFolderNode?.id?.longValue ?: -1L,
                        nodeName = uiState.title.get(context),
                        isFromFolderLink = true,
                        folderLinkUrl = uiState.url,
                    )
                )
            },
            onCreateAccountClicked = onCreateAccountClicked,
            onLoginClicked = onLoginClicked,
        )
    }


    val coroutineScope = rememberCoroutineScope()
    uiState.openedFileNode?.let { fileNode ->
        HandleNodeAction3(
            typedFileNode = fileNode,
            nodeSourceData = NodeSourceData.FolderLink(url = uiState.url),
            onNavigate = onNavigate,
            onActionHandled = { onProcessAction(FolderLinkAction.OpenedFileNodeHandled) },
            onDownloadEvent = onTransfer,
            sortOrder = uiState.selectedSortOrder,
            coroutineScope = coroutineScope
        )
    }

    if (showSortBottomSheet) {
        SortBottomSheet(
            title = stringResource(sharedR.string.action_sort_by_header),
            options = uiState.sortOptions,
            sheetState = sortBottomSheetState,
            selectedSort = SortBottomSheetResult(
                sortOptionItem = uiState.selectedSortConfiguration.sortOption,
                sortDirection = uiState.selectedSortConfiguration.sortDirection,
            ),
            onSortOptionSelected = { result ->
                result?.let {
                    onProcessAction(
                        FolderLinkAction.SortOrderChanged(
                            NodeSortConfiguration(
                                sortOption = it.sortOptionItem,
                                sortDirection = it.sortDirection,
                            )
                        )
                    )
                    showSortBottomSheet = false
                    it.sortOptionItem.trackAnalyticsEvent()
                }
            },
            onDismissRequest = { showSortBottomSheet = false },
        )
    }

    BackHandler { onProcessAction(FolderLinkAction.BackPressed) }
    BackHandler(enabled = selection.isInSelectionMode) { selection.deselectAll() }

    EventEffect(
        event = uiState.openDeepLinkedFileEvent,
        onConsumed = { onProcessAction(FolderLinkAction.OpenDeepLinkedFileEventConsumed) },
    ) { fileNode ->
        rewardedAdGate.requestAction { onProcessAction(FolderLinkAction.ItemClicked(fileNode)) }
    }

    EventEffect(
        event = uiState.navigateBackEvent,
        onConsumed = { onProcessAction(FolderLinkAction.NavigateBackEventConsumed) },
        action = onBack,
    )
}

@Composable
internal fun FolderLinkContent(
    uiState: FolderLinkUiState,
    selection: NodeSelection<TypedNode>,
    isListView: Boolean,
    spanCount: Int,
    onNavigate: (NavKey) -> Unit,
    onAction: (FolderLinkAction) -> Unit,
    onMediaDiscoveryClicked: () -> Unit,
    onCreateAccountClicked: () -> Unit,
    onLoginClicked: () -> Unit,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
    onShowSortBottomSheet: () -> Unit = {},
) {
    Column(modifier = modifier) {
        when (val contentState = uiState.contentState) {
            FolderLinkContentState.Loading -> {
                NodesViewSkeleton(
                    modifier = Modifier.testTag(FOLDER_LINK_LOADING_TAG),
                    isListView = isListView,
                    spanCount = spanCount,
                    delay = NodeSkeletons.defaultDelay,
                )
            }

            is FolderLinkContentState.DecryptionKeyRequired -> {
                DecryptionKeyDialog(
                    isKeyIncorrect = contentState.isKeyIncorrect,
                    onDecryptionKeyEntered = { key ->
                        onAction(FolderLinkAction.DecryptionKeyEntered(key))
                    },
                    onDismiss = {
                        onAction(FolderLinkAction.DecryptionKeyDialogDismissed)
                    },
                )
            }

            FolderLinkContentState.Expired ->
                ExpiredLinkView(
                    title = sharedR.string.folder_link_expired_title,
                    modifier = Modifier.testTag(FOLDER_LINK_EXPIRED_TAG),
                )

            FolderLinkContentState.Unavailable ->
                UnavailableLinkView(
                    title = sharedR.string.folder_link_unavailable_title,
                    subtitle = sharedR.string.general_link_unavailable_subtitle,
                    bulletPoints = listOf(
                        sharedR.string.folder_link_unavailable_deleted,
                        sharedR.string.folder_link_unavailable_disabled,
                        sharedR.string.general_link_unavailable_invalid_url,
                        sharedR.string.folder_link_unavailable_tos_violation,
                    ),
                    modifier = Modifier.testTag(FOLDER_LINK_UNAVAILABLE_TAG),
                )

            FolderLinkContentState.Loaded -> {
                if (uiState.items.isNotEmpty()) {
                    if (uiState.showGuestBanner) {
                        FolderLinkGuestBanner(
                            onCreateAccountClicked = onCreateAccountClicked,
                            onLoginClicked = onLoginClicked,
                            onDismissClicked = { onAction(FolderLinkAction.GuestBannerDismissed) },
                            modifier = Modifier
                                .applyScrollToHideBehavior()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }

                    ScrollToHideNodeHeaderItem(
                        onSortOrderClick = onShowSortBottomSheet,
                        onChangeViewTypeClick = {
                            onAction(FolderLinkAction.ChangeViewTypeClicked)
                        },
                        onEnterMediaDiscoveryClick = onMediaDiscoveryClicked,
                        sortConfiguration = uiState.selectedSortConfiguration,
                        isListView = isListView,
                        showMediaDiscoveryButton = uiState.hasMediaItems,
                    )
                }

                AnimatedContent(
                    targetState = uiState.currentFolderNode?.id,
                    transitionSpec = { fadeTransition },
                    label = "folder_nav_fade",
                ) { parentNodeId ->
                    key(parentNodeId) {
                        val listState = rememberLazyListState()
                        val gridState = rememberLazyGridState()

                        if (uiState.items.isEmpty()) {
                            CloudDriveEmptyView(
                                modifier = Modifier
                                    .testTag(FOLDER_LINK_EMPTY_TAG)
                                    .fillMaxSize()
                                    .padding(bottom = 56.dp),
                                isRootCloudDrive = false,
                                showAddItems = false,
                                onAddItemsClicked = {}
                            )
                        } else {
                            NodesView(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .weight(1f),
                                listContentPadding = PaddingValues(
                                    bottom = bottomPadding + 100.dp,
                                ),
                                listState = listState,
                                gridState = gridState,
                                spanCount = spanCount,
                                items = uiState.items,
                                isNextPageLoading = uiState.isNextPageLoading,
                                onRetryLoadMore = if (uiState.isNextPageFailed) {
                                    { onAction(FolderLinkAction.RetryLoadClicked) }
                                } else {
                                    null
                                },
                                onMenuClicked = {
                                    onNavigate(
                                        NodeOptionsBottomSheetNavKey(
                                            nodeHandle = it.id.longValue,
                                            nodeSourceType = NodeSourceType.FOLDER_LINK,
                                            partiallyExpand = false
                                        )
                                    )
                                },
                                onItemClicked = { node ->
                                    if (selection.isInSelectionMode) {
                                        selection.toggle(node.id)
                                    } else {
                                        onAction(FolderLinkAction.ItemClicked(node))
                                    }
                                },
                                onLongClicked = { selection.toggle(it.id) },
                                sortConfiguration = uiState.selectedSortConfiguration,
                                isListView = isListView,
                                showSortOrder = false,
                                showChangeViewType = false,
                                nodeSelectionState = selection.state,
                                onVisibleRangeChanged = if (uiState.isPaged) {
                                    { onAction(FolderLinkAction.VisibleRangeChanged(it)) }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

internal const val FOLDER_LINK_APP_BAR_TAG = "folder_link_screen:main_app_bar"
internal const val FOLDER_LINK_BOTTOM_BAR_TAG = "folder_link_screen:bottom_bar"
internal const val FOLDER_LINK_LOADING_TAG = "folder_link_screen:loading"
internal const val FOLDER_LINK_EXPIRED_TAG = "folder_link_screen:expired"
internal const val FOLDER_LINK_UNAVAILABLE_TAG = "folder_link_screen:unavailable"
internal const val FOLDER_LINK_EMPTY_TAG = "folder_link_screen:empty"
