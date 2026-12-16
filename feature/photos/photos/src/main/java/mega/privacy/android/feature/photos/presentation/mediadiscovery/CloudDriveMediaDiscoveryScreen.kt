package mega.privacy.android.feature.photos.presentation.mediadiscovery

import MediaGridViewItem
import android.annotation.SuppressLint
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.dropdown.DropDownItem
import mega.android.core.ui.components.dropdown.MegaDropDownMenu
import mega.android.core.ui.components.scrollbar.fastscroll.FastScrollLazyVerticalGrid
import mega.android.core.ui.components.snackbar.MegaSnackbar
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.android.core.ui.modifiers.applyScrollToHideBehavior
import mega.android.core.ui.modifiers.applyScrollToHideFabBehavior
import mega.android.core.ui.modifiers.conditional
import mega.android.core.ui.modifiers.excludingBottomPadding
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.spacing.LocalSpacing
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.nodecomponents.action.MultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.rememberMultiNodeActionHandler
import mega.privacy.android.core.nodecomponents.components.AddContentFab
import mega.privacy.android.core.nodecomponents.components.selectionmode.NodeSelectionModeBottomBar
import mega.privacy.android.core.nodecomponents.model.NodeActionState
import mega.privacy.android.core.nodecomponents.sheet.upload.UploadOptionsBottomSheet
import mega.privacy.android.core.nodecomponents.upload.ScanDocumentHandler
import mega.privacy.android.core.nodecomponents.upload.ScanDocumentViewModel
import mega.privacy.android.core.nodecomponents.upload.rememberCaptureHandler
import mega.privacy.android.core.nodecomponents.upload.rememberUploadHandler
import mega.privacy.android.core.transfers.widget.TransfersToolbarWidget
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.domain.entity.photos.DateCard
import mega.privacy.android.domain.entity.photos.FilterMediaType
import mega.privacy.android.domain.entity.photos.MediaListItem
import mega.privacy.android.domain.entity.photos.Photo
import mega.privacy.android.domain.entity.photos.Sort
import mega.privacy.android.domain.entity.photos.ZoomLevel
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.transfer.event.TransferTriggerEvent
import mega.privacy.android.feature.photos.R
import mega.privacy.android.feature.photos.extensions.photosZoomGestureDetector
import mega.privacy.android.feature.photos.presentation.component.MediaTimePeriodSelector
import mega.privacy.android.feature.photos.presentation.mediadiscovery.component.MediaDiscoveryFilterDialog
import mega.privacy.android.feature.photos.presentation.mediadiscovery.component.MediaDiscoverySortDialog
import mega.privacy.android.feature.photos.presentation.mediadiscovery.view.MediaDiscoveryCardListView
import mega.privacy.android.feature.photos.presentation.mediadiscovery.view.MediaDiscoveryLoadingView
import mega.privacy.android.feature.photos.presentation.timeline.model.MediaTimePeriod
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.LegacyImageViewerNavKey
import mega.privacy.android.navigation.destination.NewFolderDialogNavKey
import mega.privacy.android.navigation.destination.NewTextFileDialogNavKey
import mega.privacy.android.navigation.destination.OpenLinkDialogNavKey
import mega.privacy.android.navigation.destination.TransfersNavKey
import mega.privacy.android.navigation.extensions.rememberMegaNavigator
import mega.privacy.android.navigation.extensions.rememberMegaResultContract
import mega.privacy.android.shared.nodes.components.NodeHeaderItem
import mega.privacy.android.shared.nodes.components.NodeSelectionModeAppBar
import mega.privacy.android.shared.nodes.dialog.TakeDownDialog
import mega.privacy.android.shared.nodes.dialog.newfolder.NewFolderResultEffect
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt
import mega.privacy.android.shared.nodes.namecollision.rememberNameCollisionLauncher
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.transfers.components.UploadingFiles
import mega.privacy.android.shared.transfers.components.rememberUploadUrisEventState
import mega.privacy.mobile.analytics.event.CloudDriveFABPressedEvent
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale

@Composable
fun CloudDriveMediaDiscoveryRoute(
    navigationHandler: NavigationHandler,
    onTransfer: (TransferTriggerEvent) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CloudDriveMediaDiscoveryViewModel = hiltViewModel<CloudDriveMediaDiscoveryViewModel, CloudDriveMediaDiscoveryViewModel.Factory>(
        creationCallback = { it.create() }
    ),
    nodeOptionsActionViewModel: NodeOptionsActionViewModel =
        hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
            creationCallback = { it.create(null) }
        ),
    scanDocumentViewModel: ScanDocumentViewModel = hiltViewModel(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    folderLinkUrl: String? = null,
    onMoreOptionsClicked: () -> Unit = {},
) {
    val multiNodeActionHandler = rememberMultiNodeActionHandler(
        viewModel = nodeOptionsActionViewModel,
        navigationHandler = navigationHandler
    )
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val actionUiState by nodeOptionsActionViewModel.uiState.collectAsStateWithLifecycle()
    val megaNavigator = rememberMegaNavigator()
    val megaResultContract = rememberMegaResultContract()

    var showUploadOptionsBottomSheet by rememberSaveable { mutableStateOf(false) }
    var pitagTrigger by rememberSaveable { mutableStateOf(PitagTrigger.NotApplicable) }
    val uploadUrisEventState = rememberUploadUrisEventState()
    val parentId = NodeId(viewModel.folderId)

    NewFolderResultEffect(
        monitorResult = navigationHandler::monitorResult,
        clearResult = navigationHandler::clearResult,
        onFolderCreated = { folderId ->
            navigationHandler.navigate(
                CloudDriveNavKey(
                    nodeHandle = folderId.longValue,
                    nodeSourceType = uiState.nodeSourceType
                )
            )
        },
    )
    val uploadHandler = rememberUploadHandler(
        parentId = parentId,
        onFilesSelected = { uris ->
            pitagTrigger = PitagTrigger.Picker
            uploadUrisEventState.trigger(uris)
        },
        megaNavigator = megaNavigator,
        megaResultContract = megaResultContract
    )

    val captureHandler = rememberCaptureHandler(
        onPhotoCaptured = { uri ->
            pitagTrigger = PitagTrigger.CameraCapture
            uploadUrisEventState.trigger(listOf(uri))
        },
        megaResultContract = megaResultContract
    )

    val nameCollisionLauncher = rememberNameCollisionLauncher(navigate = navigationHandler::navigate)

    LaunchedEffect(uiState.selectedPhotosCount) {
        nodeOptionsActionViewModel.updateSelectionModeAvailableActions(
            selectedNodes = uiState.selectedNodes,
            nodeSourceType = uiState.nodeSourceType
        )
    }

    EventEffect(
        event = actionUiState.actionTriggeredEvent,
        onConsumed = nodeOptionsActionViewModel::resetActionTriggered
    ) {
        viewModel.clearSelectedPhotos()
    }

    EventEffect(
        event = actionUiState.dismissEvent,
        onConsumed = nodeOptionsActionViewModel::resetDismiss,
    ) {
        viewModel.clearSelectedPhotos()
    }

    @SuppressLint("ComposeViewModelForwarding")
    CloudDriveMediaDiscoveryScreen(
        uiState = uiState,
        actionUiState = actionUiState,
        multiNodeActionHandler = multiNodeActionHandler,
        showUploadOptionsBottomSheet = showUploadOptionsBottomSheet,
        onBack = navigationHandler::back,
        onItemClicked = { photo ->
            if (uiState.isInSelectionMode) {
                viewModel.selectPhoto(photo)
            } else {
                navigationHandler.navigate(
                    mediaDiscoveryImageViewerNavKey(
                        nodeHandle = photo.id,
                        folderId = viewModel.folderId,
                        fromFolderLink = uiState.fromFolderLink,
                        folderLinkUrl = folderLinkUrl,
                        displayedMediaIds = uiState.displayedMediaIds,
                    )
                )
            }
        },
        onItemLongPressed = viewModel::selectPhoto,
        onPeriodSelected = viewModel::updatePeriod,
        selectAllItems = viewModel::selectAllPhotos,
        deselectAllItems = viewModel::clearSelectedPhotos,
        onCardClick = viewModel::selectPeriod,
        onMoreOptionsClicked = onMoreOptionsClicked,
        onFabClicked = {
            Analytics.tracker.trackEvent(CloudDriveFABPressedEvent)
            showUploadOptionsBottomSheet = true
        },
        onUploadFilesClicked = { uploadHandler.onUploadFilesClicked() },
        onUploadFolderClicked = { uploadHandler.onUploadFolderClicked() },
        onScanDocumentClicked = { scanDocumentViewModel.prepareDocumentScanner() },
        onCaptureClicked = { captureHandler.onCaptureClicked() },
        onNewFolderClicked = {
            navigationHandler.navigate(NewFolderDialogNavKey(parentNodeId = parentId))
        },
        onNewTextFileClicked = {
            navigationHandler.navigate(NewTextFileDialogNavKey(parentNodeId = parentId))
        },
        onOpenLinkClicked = {
            navigationHandler.navigate(OpenLinkDialogNavKey())
        },
        onDismissUploadSheet = { showUploadOptionsBottomSheet = false },
        onTransfersClicked = { navigationHandler.navigate(TransfersNavKey()) },
        onClickZoomIn = viewModel::zoomIn,
        onClickZoomOut = viewModel::zoomOut,
        onSetCurrentSort = viewModel::setCurrentSort,
        onSetCurrentMediaType = viewModel::setCurrentMediaType,
        modifier = modifier,
        contentPadding = contentPadding,
    )

    BackHandler(enabled = uiState.isInSelectionMode) {
        viewModel.clearSelectedPhotos()
    }

    UploadingFiles(
        onNameCollisions = nameCollisionLauncher::launch,
        parentNodeId = parentId,
        urisEvent = uploadUrisEventState.event,
        onUrisConsumed = uploadUrisEventState::consume,
        pitagTrigger = pitagTrigger,
        onStartUpload = { transferTriggerEvent ->
            onTransfer(transferTriggerEvent)
            pitagTrigger = PitagTrigger.NotApplicable
        },
    )


    @SuppressLint("ComposeViewModelForwarding")
    ScanDocumentHandler(
        parentNodeId = parentId,
        navigate = navigationHandler::navigate,
        viewModel = scanDocumentViewModel
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CloudDriveMediaDiscoveryScreen(
    uiState: CloudDriveMediaDiscoveryUiState,
    actionUiState: NodeActionState,
    multiNodeActionHandler: MultiNodeActionHandler,
    showUploadOptionsBottomSheet: Boolean,
    onBack: () -> Unit,
    onItemClicked: (Photo) -> Unit,
    onItemLongPressed: (Photo) -> Unit,
    selectAllItems: () -> Unit,
    deselectAllItems: () -> Unit,
    onMoreOptionsClicked: () -> Unit,
    onPeriodSelected: (MediaTimePeriod) -> Unit,
    onCardClick: (DateCard) -> Unit,
    onFabClicked: () -> Unit,
    onUploadFilesClicked: () -> Unit,
    onUploadFolderClicked: () -> Unit,
    onScanDocumentClicked: () -> Unit,
    onCaptureClicked: () -> Unit,
    onNewFolderClicked: () -> Unit,
    onNewTextFileClicked: () -> Unit,
    onOpenLinkClicked: () -> Unit,
    onDismissUploadSheet: () -> Unit,
    onTransfersClicked: () -> Unit,
    onClickZoomIn: () -> Unit,
    onClickZoomOut: () -> Unit,
    onSetCurrentSort: (Sort) -> Unit,
    onSetCurrentMediaType: (FilterMediaType) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    var isPeriodVisible by remember { mutableStateOf(true) }
    var isDropdownVisible by remember { mutableStateOf(false) }
    var showSortByDialog by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showTakenDownDialog by rememberSaveable { mutableStateOf(false) }
    var periodSelectorHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val spacing = LocalSpacing.current
    // The scaffold lifts the snackbar only above its bottom bar and FAB, so it must also clear
    // the period selector, which is placed at the bottom of the scaffold content.
    val snackbarPeriodSelectorClearance by animateDpAsState(
        targetValue = if (uiState.isInSelectionMode) 0.dp else periodSelectorHeight,
        label = "snackbarPeriodSelectorClearance",
    )

    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { snackbarHostState ->
            MegaSnackbar(
                snackBarHostState = snackbarHostState,
                safeAreaPadding = PaddingValues(
                    start = spacing.x8,
                    end = spacing.x8,
                    bottom = spacing.x12 + snackbarPeriodSelectorClearance,
                ),
            )
        },
        floatingActionButton = {
            AddContentFab(
                modifier = Modifier
                    .testTag(MEDIA_DISCOVERY_FAB_TAG)
                    .applyScrollToHideFabBehavior(),
                visible = uiState.isUploadAllowed && uiState.loadPhotosDone,
                onClick = onFabClicked
            )
        },
        topBar = {
            if (uiState.isInSelectionMode) {
                NodeSelectionModeAppBar(
                    count = uiState.selectedPhotosCount,
                    isAllSelected = uiState.isAllSelected,
                    isSelecting = false,
                    onSelectAllClicked = selectAllItems,
                    onCancelSelectionClicked = deselectAllItems
                )
            } else {
                MegaTopAppBar(
                    title = uiState.folderName,
                    navigationType = AppBarNavigationType.Back(onBack),
                    trailingIcons = {
                        TransfersToolbarWidget(
                            onClick = {
                                onTransfersClicked()
                            }
                        )
                    },
                    actions = listOf(
                        MenuActionWithClick(
                            menuAction = object : MenuActionWithIcon {
                                @Composable
                                override fun getIconPainter(): Painter =
                                    rememberVectorPainter(IconPack.Medium.Thin.Outline.SlidersVertical02)

                                override val testTag: String =
                                    "CloudDriveMediaDiscoveryScreen:top_app_bar_filter"

                                @Composable
                                override fun getDescription(): String =
                                    stringResource(sharedR.string.general_action_filter)
                            },
                            onClick = {
                                isDropdownVisible = true
                            }
                        ),
                        MenuActionWithClick(CommonMenuAction.More) {
                            onMoreOptionsClicked()
                        }
                    )
                )
            }
        },
        bottomBar = {
            NodeSelectionModeBottomBar(
                availableActions = actionUiState.availableActions,
                visibleActions = actionUiState.visibleActions,
                visible = actionUiState.visibleActions.isNotEmpty() && uiState.isInSelectionMode,
                multiNodeActionHandler = multiNodeActionHandler,
                selectedNodes = uiState.selectedNodes.toList(),
                isSelecting = false,
            )
        }
    ) { containerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(containerPadding.excludingBottomPadding())
        ) {
            val hasPhotos = uiState.sourcePhotos.isNotEmpty()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentSize(Alignment.TopEnd)
                    .padding(end = 58.dp)
            ) {
                MegaDropDownMenu(
                    modifier = Modifier.width(173.dp),
                    expanded = isDropdownVisible,
                    onDismissRequest = { isDropdownVisible = false },
                    onItemClick = { item ->
                        isDropdownVisible = false
                        when (item.id) {
                            MediaDiscoveryDropDownAction.Filter.ordinal -> showFilterDialog = true
                            MediaDiscoveryDropDownAction.SortBy.ordinal -> showSortByDialog = true
                            MediaDiscoveryDropDownAction.ZoomIn.ordinal -> onClickZoomIn()
                            MediaDiscoveryDropDownAction.ZoomOut.ordinal -> onClickZoomOut()
                        }
                    },
                    dropdownItems = MediaDiscoveryDropDownAction.entries.map { action ->
                        DropDownItem(
                            id = action.ordinal,
                            text = stringResource(action.textRes),
                            enabled = when (action) {
                                MediaDiscoveryDropDownAction.Filter -> true
                                MediaDiscoveryDropDownAction.SortBy -> hasPhotos
                                MediaDiscoveryDropDownAction.ZoomIn ->
                                    uiState.currentZoomLevel != ZoomLevel.Grid_1 && hasPhotos

                                MediaDiscoveryDropDownAction.ZoomOut ->
                                    uiState.currentZoomLevel != ZoomLevel.Grid_5 && hasPhotos
                            },
                        )
                    },
                )
            }

            when {
                !uiState.loadPhotosDone -> {
                    MediaDiscoveryLoadingView(
                        modifier = Modifier.fillMaxSize(),
                        onChangeViewType = onBack
                    )
                }

                uiState.mediaListItemList.isEmpty() -> {
                    EmptyStateView(
                        modifier = Modifier.fillMaxSize(),
                        imagePainter = painterResource(id = R.drawable.il_glass_image),
                        title = stringResource(sharedR.string.timeline_tab_empty_body_no_media_found),
                    )
                }

                else -> {
                    when (uiState.selectedPeriod) {
                        MediaTimePeriod.All -> {
                            MediaDiscoveryGridView(
                                uiState = uiState,
                                onBack = onBack,
                                contentPadding = contentPadding,
                                onScrollingListener = { isScrolling ->
                                    isPeriodVisible = !isScrolling
                                },
                                onItemClicked = { photo ->
                                    // Taken-down items must not be previewed; show the dispute
                                    // dialog instead, mirroring the node lists and timeline.
                                    if (photo.shouldDisputeTakenDownOnClick(uiState.isInSelectionMode)) {
                                        showTakenDownDialog = true
                                    } else {
                                        onItemClicked(photo)
                                    }
                                },
                                onItemLongPressed = { photo ->
                                    // Taken-down items must not be selectable for bulk actions
                                    // either; show the dispute dialog instead of selecting.
                                    if (photo.isTakenDown) {
                                        showTakenDownDialog = true
                                    } else {
                                        onItemLongPressed(photo)
                                    }
                                },
                                zoomIn = onClickZoomIn,
                                zoomOut = onClickZoomOut,
                            )
                        }

                        else -> {
                            val dateCards = when (uiState.selectedPeriod) {
                                MediaTimePeriod.Years -> uiState.yearsCardList
                                MediaTimePeriod.Months -> uiState.monthsCardList
                                MediaTimePeriod.Days -> uiState.daysCardList
                                else -> uiState.daysCardList
                            }
                            MediaDiscoveryCardListView(
                                dateCards = dateCards,
                                onCardClick = onCardClick,
                                fromFolderLink = uiState.fromFolderLink,
                                shouldApplySensitiveMode = uiState.isHiddenNodesEnabled &&
                                        uiState.accountType?.isPaid == true &&
                                        !uiState.isBusinessAccountExpired,
                            )
                        }
                    }
                }
            }

            MediaTimePeriodSelector(
                selectedTimePeriod = uiState.selectedPeriod,
                onMediaTimePeriodSelected = onPeriodSelected,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = if (uiState.isUploadAllowed) 76.dp else 0.dp)
                    // Measured inside the bottom padding, because the scaffold already lifts
                    // the snackbar above the navigation bar and the FAB that this padding clears.
                    .onSizeChanged {
                        periodSelectorHeight = with(density) { it.height.toDp() }
                    }
                    .align(Alignment.BottomCenter)
                    .applyScrollToHideFabBehavior(),
                isVisible = isPeriodVisible
                        && uiState.mediaListItemList.isNotEmpty()
                        && !uiState.isInSelectionMode
            )
        }

        if (showUploadOptionsBottomSheet) {
            UploadOptionsBottomSheet(
                onUploadFilesClicked = onUploadFilesClicked,
                onUploadFolderClicked = onUploadFolderClicked,
                onScanDocumentClicked = onScanDocumentClicked,
                onCaptureClicked = onCaptureClicked,
                onNewFolderClicked = onNewFolderClicked,
                onNewTextFileClicked = onNewTextFileClicked,
                onOpenLinkClicked = onOpenLinkClicked,
                onDismissSheet = onDismissUploadSheet,
            )
        }
    }

    if (showSortByDialog) {
        MediaDiscoverySortDialog(
            selectedOrder = uiState.currentSort.ordinal,
            onDismissRequest = { showSortByDialog = false },
            onOptionSelected = { sort ->
                onSetCurrentSort(Sort.entries[sort])
                showSortByDialog = false
            },
        )
    }

    if (showFilterDialog) {
        MediaDiscoveryFilterDialog(
            selectedOrder = uiState.currentMediaType.ordinal,
            onDismissRequest = { showFilterDialog = false },
            onOptionSelected = { ordinal ->
                onSetCurrentMediaType(FilterMediaType.entries[ordinal])
                showFilterDialog = false
            },
        )
    }

    if (showTakenDownDialog) {
        TakeDownDialog(
            isFolder = false,
            onDismiss = { showTakenDownDialog = false },
        )
    }
}

internal const val MEDIA_DISCOVERY_FAB_TAG = "media_discovery_screen:add_content_fab"

/**
 * Whether tapping this photo should open the taken-down dispute dialog instead of the viewer.
 *
 * Only applies outside selection mode (in selection mode a tap toggles selection). Photos and
 * videos are always files, so there is no folder case to exclude, mirroring how the node lists and
 * the timeline handle taken-down nodes.
 */
internal fun Photo.shouldDisputeTakenDownOnClick(isInSelectionMode: Boolean): Boolean =
    !isInSelectionMode && isTakenDown

/**
 * Key that opens the image viewer on [nodeHandle], with the media in [displayedMediaIds] in grid
 * order.
 *
 * Folder link nodes are not in the logged-in session, so the viewer must read them through the
 * folder link API. The folder link source type and the parent [folderId] tell the viewer to do so.
 * The viewer gives [folderLinkUrl] to the video player, which needs it to open the link again
 * after a logged-out user logs in.
 */
internal fun mediaDiscoveryImageViewerNavKey(
    nodeHandle: Long,
    folderId: Long,
    fromFolderLink: Boolean,
    folderLinkUrl: String?,
    displayedMediaIds: List<Long>,
): LegacyImageViewerNavKey = if (fromFolderLink) {
    LegacyImageViewerNavKey(
        nodeHandle = nodeHandle,
        parentNodeHandle = folderId,
        nodeSourceType = NodeSourceTypeInt.FOLDER_LINK_ADAPTER,
        nodeIds = displayedMediaIds,
        url = folderLinkUrl,
        preserveNodeIdsOrder = true,
    )
} else {
    LegacyImageViewerNavKey(
        nodeHandle = nodeHandle,
        parentNodeHandle = -1L,
        nodeIds = displayedMediaIds,
        preserveNodeIdsOrder = true,
    )
}

@Composable
private fun MediaDiscoveryGridView(
    uiState: CloudDriveMediaDiscoveryUiState,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    onScrollingListener: (Boolean) -> Unit,
    onItemClicked: (Photo) -> Unit,
    onItemLongPressed: (Photo) -> Unit,
    zoomIn: () -> Unit,
    zoomOut: () -> Unit,
) {
    val fileTypeIconMapper = remember { FileTypeIconMapper() }
    val gridCells = remember(uiState.currentZoomLevel) {
        when (uiState.currentZoomLevel) {
            ZoomLevel.Grid_1 -> GridCells.Fixed(1)
            ZoomLevel.Grid_3 -> GridCells.Fixed(3)
            ZoomLevel.Grid_5 -> GridCells.Fixed(5)
        }
    }
    // Land on the date separator that precedes the item, so its date stays visible
    val separatorIndex = (uiState.scrollStartIndex - 1).coerceAtLeast(0)
    val lazyGridState = rememberSaveable(
        uiState.scrollStartIndex,
        uiState.scrollStartOffset,
        saver = LazyGridState.Saver,
    ) {
        LazyGridState(
            separatorIndex,
            uiState.scrollStartOffset,
        )
    }

    LaunchedEffect(uiState.scrollStartIndex) {
        if (uiState.scrollStartIndex > 0) {
            val startIndex = if (uiState.selectedPeriod == MediaTimePeriod.All) {
                separatorIndex
            } else {
                // Since CardListView has two headers, the index needs to be incremented by 2.
                uiState.scrollStartIndex + 2
            }
            lazyGridState.animateScrollToItem(startIndex)
        }
    }

    LaunchedEffect(lazyGridState.isScrollInProgress) {
        onScrollingListener(lazyGridState.isScrollInProgress)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NodeHeaderItem(
            modifier = Modifier
                .applyScrollToHideBehavior()
                .padding(horizontal = 8.dp),
            onSortOrderClick = {},
            onChangeViewTypeClick = onBack,
            onEnterMediaDiscoveryClick = {},
            sortConfiguration = NodeSortConfiguration.default,
            isListView = false,
            showSortOrder = false,
            showChangeViewType = true,
            showMediaDiscoveryButton = false,
        )

        MediaDiscoveryGrid(
            uiState = uiState,
            lazyGridState = lazyGridState,
            gridCells = gridCells,
            fileTypeIconMapper = fileTypeIconMapper,
            contentPadding = contentPadding,
            onItemClicked = onItemClicked,
            onItemLongPressed = onItemLongPressed,
            zoomIn = zoomIn,
            zoomOut = zoomOut,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}

@Composable
private fun MediaDiscoveryGrid(
    uiState: CloudDriveMediaDiscoveryUiState,
    lazyGridState: LazyGridState,
    gridCells: GridCells,
    fileTypeIconMapper: FileTypeIconMapper,
    contentPadding: PaddingValues,
    onItemClicked: (Photo) -> Unit,
    onItemLongPressed: (Photo) -> Unit,
    zoomIn: () -> Unit,
    zoomOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FastScrollLazyVerticalGrid(
        modifier = modifier
            .photosZoomGestureDetector(
                onZoomIn = zoomIn,
                onZoomOut = zoomOut,
            ),
        state = lazyGridState,
        totalItems = uiState.mediaListItemList.size,
        columns = gridCells,
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
        contentPadding = contentPadding
    ) {
        items(
            key = { uiState.mediaListItemList[it].key },
            count = uiState.mediaListItemList.size,
            span = { index ->
                val item = uiState.mediaListItemList[index]
                if (item is MediaListItem.Separator) {
                    GridItemSpan(maxLineSpan)
                } else {
                    GridItemSpan(1)
                }
            }
        ) {
            when (val item = uiState.mediaListItemList[it]) {
                is MediaListItem.PhotoItem -> {
                    val photo = item.photo
                    val isSensitive = uiState.isHiddenNodesEnabled &&
                            uiState.showHiddenNodes &&
                            (photo.isSensitive || photo.isSensitiveInherited)

                    MediaGridViewItem(
                        // Taken-down nodes must not show their original thumbnail; passing null
                        // data falls back to the generic file-type icon, mirroring the node lists.
                        thumbnailData = ThumbnailRequest(
                            id = NodeId(photo.id),
                            isPublicNode = uiState.fromFolderLink,
                        ).takeIf { !photo.isTakenDown },
                        defaultImage = fileTypeIconMapper(
                            photo.name.substringAfterLast('.', ""),
                        ),
                        isSensitive = isSensitive,
                        showBlurEffect = isSensitive,
                        showFavourite = photo.isFavourite,
                        isSelected = photo.id in uiState.selectedPhotoIds,
                        onClick = { onItemClicked(photo) },
                        onLongClick = { onItemLongPressed(photo) },
                    )
                }

                is MediaListItem.VideoItem -> {
                    val video = item.video
                    val isSensitive = uiState.isHiddenNodesEnabled &&
                            uiState.showHiddenNodes &&
                            (video.isSensitive || video.isSensitiveInherited)
                    MediaGridViewItem(
                        // Taken-down nodes must not show their original thumbnail; passing null
                        // data falls back to the generic file-type icon, mirroring the node lists.
                        thumbnailData = ThumbnailRequest(
                            id = NodeId(video.id),
                            isPublicNode = uiState.fromFolderLink,
                        ).takeIf { !video.isTakenDown },
                        defaultImage = fileTypeIconMapper(
                            video.name.substringAfterLast('.', ""),
                        ),
                        duration = item.duration,
                        isSensitive = isSensitive,
                        showBlurEffect = isSensitive,
                        showFavourite = video.isFavourite,
                        isSelected = video.id in uiState.selectedPhotoIds,
                        onClick = { onItemClicked(video) },
                        onLongClick = { onItemLongPressed(video) },
                    )
                }

                is MediaListItem.Separator -> {
                    MediaDiscoverySeparator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .conditional(it == 0) {
                                padding(bottom = 12.dp)
                            }
                            .conditional(it > 0) {
                                padding(vertical = 12.dp)
                            },
                        currentZoomLevel = uiState.currentZoomLevel,
                        modificationTime = item.modificationTime,
                    )
                }
            }
        }

        // Bottom spacer so content is not hidden behind TimeSwitchBar
        item(
            key = "bottom_spacer",
            span = { GridItemSpan(maxLineSpan) }
        ) {
            Spacer(modifier = Modifier.height(56.dp))
        }
    }
}

@SuppressLint("LocalContextConfigurationRead")
@Composable
private fun MediaDiscoverySeparator(
    currentZoomLevel: ZoomLevel,
    modificationTime: LocalDateTime,
    modifier: Modifier = Modifier,
) {
    val locale = LocalContext.current.resources.configuration.locales[0]
    val dateText = remember(modificationTime, currentZoomLevel, locale) {
        formatSeparatorDate(
            currentZoomLevel = currentZoomLevel,
            modificationTime = modificationTime,
            locale = locale,
        )
    }

    MegaText(
        text = dateText,
        textAlign = TextAlign.Start,
        modifier = modifier
    )
}

private fun formatSeparatorDate(
    currentZoomLevel: ZoomLevel,
    modificationTime: LocalDateTime,
    locale: Locale,
): String {
    val datePattern = if (currentZoomLevel == ZoomLevel.Grid_1) {
        if (modificationTime.year == LocalDateTime.now().year) {
            DateFormat.getBestDateTimePattern(
                locale, "dd MMMM"
            )
        } else {
            DateFormat.getBestDateTimePattern(
                locale, "dd MMMM yyyy"
            )
        }
    } else {
        if (modificationTime.year == LocalDateTime.now().year) {
            DateFormat.getBestDateTimePattern(locale, "LLLL")
        } else {
            DateFormat.getBestDateTimePattern(locale, "LLLL yyyy")
        }
    }
    return SimpleDateFormat(datePattern, locale).format(
        Date.from(
            modificationTime
                .toLocalDate()
                .atStartOfDay()
                .atZone(ZoneId.systemDefault())
                .toInstant()
        )
    )
}

private enum class MediaDiscoveryDropDownAction(@StringRes val textRes: Int) {
    Filter(sharedR.string.general_action_filter),
    SortBy(sharedR.string.action_sort_by_header),
    ZoomIn(sharedR.string.media_discovery_screen_dropdown_action_zoom_in),
    ZoomOut(sharedR.string.media_discovery_screen_dropdown_action_zoom_out),
}

@CombinedThemePreviews
@Composable
private fun CloudDriveMediaDiscoveryLoadingPreview() {
    AndroidThemeForPreviews {
        CloudDriveMediaDiscoveryScreen(
            uiState = CloudDriveMediaDiscoveryUiState(loadPhotosDone = false),
            actionUiState = NodeActionState(),
            multiNodeActionHandler = MultiNodeActionHandler { _, _ -> },
            showUploadOptionsBottomSheet = false,
            onBack = {},
            onItemClicked = {},
            onItemLongPressed = {},
            selectAllItems = {},
            deselectAllItems = {},
            onMoreOptionsClicked = {},
            onPeriodSelected = {},
            onCardClick = {},
            onFabClicked = {},
            onUploadFilesClicked = {},
            onUploadFolderClicked = {},
            onScanDocumentClicked = {},
            onCaptureClicked = {},
            onNewFolderClicked = {},
            onNewTextFileClicked = {},
            onDismissUploadSheet = {},
            onTransfersClicked = {},
            onClickZoomIn = {},
            onClickZoomOut = {},
            onSetCurrentSort = {},
            onSetCurrentMediaType = {},
            onOpenLinkClicked = {}
        )
    }
}

@CombinedThemePreviews
@Composable
private fun CloudDriveMediaDiscoveryEmptyPreview() {
    AndroidThemeForPreviews {
        CloudDriveMediaDiscoveryScreen(
            uiState = CloudDriveMediaDiscoveryUiState(loadPhotosDone = true),
            actionUiState = NodeActionState(),
            multiNodeActionHandler = MultiNodeActionHandler { _, _ -> },
            showUploadOptionsBottomSheet = false,
            onBack = {},
            onItemClicked = {},
            onItemLongPressed = {},
            selectAllItems = {},
            deselectAllItems = {},
            onMoreOptionsClicked = {},
            onPeriodSelected = {},
            onCardClick = {},
            onFabClicked = {},
            onUploadFilesClicked = {},
            onUploadFolderClicked = {},
            onScanDocumentClicked = {},
            onCaptureClicked = {},
            onNewFolderClicked = {},
            onNewTextFileClicked = {},
            onDismissUploadSheet = {},
            onTransfersClicked = {},
            onClickZoomIn = {},
            onClickZoomOut = {},
            onSetCurrentSort = {},
            onSetCurrentMediaType = {},
            onOpenLinkClicked = {}
        )
    }
}
