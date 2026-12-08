package mega.privacy.android.feature.photos.presentation.playlists

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.scrollbar.fastscroll.FastScrollLazyColumn
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.extensions.showAutoDurationSnackbar
import mega.android.core.ui.modifiers.calculateSafeBottomPadding
import mega.android.core.ui.modifiers.excludingBottomPadding
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.domain.entity.videosection.PlaylistType
import mega.privacy.android.feature.photos.components.EditVideoPlaylistDialog
import mega.privacy.android.feature.photos.components.VideoPlaylistItemView
import mega.privacy.android.feature.photos.presentation.playlists.model.VideoPlaylistUiEntity
import mega.privacy.android.feature.photos.presentation.playlists.view.VideoPlaylistBottomSheet
import mega.privacy.android.feature.photos.presentation.playlists.view.VideoPlaylistRenameMenuAction
import mega.privacy.android.feature.photos.presentation.playlists.view.VideoPlaylistsTrashMenuAction
import mega.privacy.android.feature.photos.presentation.timeline.component.MediaSkeletonView
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.navigation.contract.queue.snackbar.rememberSnackBarQueue
import mega.privacy.android.navigation.destination.SelectVideosForPlaylistNavKey
import mega.privacy.android.navigation.destination.VideoPlaylistDetailNavKey
import mega.privacy.android.shared.nodes.components.NodeHeaderItem
import mega.privacy.android.shared.nodes.components.SortBottomSheet
import mega.privacy.android.shared.nodes.components.SortBottomSheetResult
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.MediaScreenCreateVideoPlaylistDialogConfirmedEvent
import mega.privacy.mobile.analytics.event.MediaScreenCreateVideoPlaylistDialogDismissedEvent

@Composable
fun VideoPlaylistsTabRoute(
    showVideoPlaylistRemovedDialog: Boolean,
    dismissVideoPlaylistRemovedDialog: () -> Unit,
    navigate: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: VideoPlaylistsTabViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val videoPlaylistEditState by viewModel.videoPlaylistEditState.collectAsStateWithLifecycle()

    VideoPlaylistsTabScreen(
        uiState = uiState,
        videoPlaylistEditState = videoPlaylistEditState,
        showVideoPlaylistRemovedDialog = showVideoPlaylistRemovedDialog,
        modifier = modifier,
        onSortNodes = viewModel::setCloudSortOrder,
        onClick = viewModel::onItemClicked,
        onLongClick = viewModel::onItemLongClicked,
        onConsumedPlaylistRemovedEvent = viewModel::resetPlaylistsRemovedEvent,
        onDeleteButtonClicked = viewModel::removeVideoPlaylists,
        onRemovedDialogDismiss = dismissVideoPlaylistRemovedDialog,
        showRenameVideoPlaylistDialog = viewModel::showUpdateVideoPlaylistDialog,
        createVideoPlaylist = viewModel::createNewPlaylist,
        updatedVideoPlaylistTitle = viewModel::updateVideoPlaylistTitle,
        resetErrorMessage = viewModel::resetEditVideoPlaylistErrorMessage,
        resetShowCreateVideoPlaylistDialog = viewModel::resetShowCreateVideoPlaylist,
        resetShowRenameVideoPlaylistDialog = viewModel::resetShowUpdateVideoPlaylist,
        resetUpdateTitleSuccessEvent = viewModel::resetUpdateTitleSuccessEvent,
        resetCreateVideoPlaylistSuccessEvent = {
            viewModel.resetCreateVideoPlaylistSuccessEvent()
            viewModel.resetShowCreateVideoPlaylist()
        },
        getPresetNewVideoPlaylistTitle = viewModel::getPresetNewVideoPlaylistTitle,
        onNavigateToDetail = { handle, type ->
            navigate(VideoPlaylistDetailNavKey(handle, type))
        },
        newlyCreatedVideoPlaylist = { handle ->
            navigate(
                newPlaylistVideoPickerDestination(
                    playlistHandle = handle,
                    isCloudExplorerAvailable = videoPlaylistEditState.isCloudExplorerAvailable,
                )
            )
        },
        contentPadding = contentPadding
    )
}

/**
 * Where to go once a playlist has been created, so the user can fill it with videos.
 *
 * The Cloud Explorer picker lives outside the Media navigation graph, so it cannot be pushed in
 * the same step as the detail screen: the host bounces each unknown destination out to the outer
 * back stack one at a time, which reverses the pair. The detail screen opens the picker itself
 * instead, exactly as it does for the "add videos" button on an existing playlist.
 */
internal fun newPlaylistVideoPickerDestination(
    playlistHandle: Long,
    isCloudExplorerAvailable: Boolean,
): NavKey = if (isCloudExplorerAvailable) {
    VideoPlaylistDetailNavKey(playlistHandle, PlaylistType.User, isNewlyCreated = true)
} else {
    SelectVideosForPlaylistNavKey(playlistHandle = playlistHandle, isNewlyCreated = true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoPlaylistsTabScreen(
    uiState: VideoPlaylistsTabUiState,
    videoPlaylistEditState: VideoPlaylistEditState,
    showVideoPlaylistRemovedDialog: Boolean,
    onSortNodes: (NodeSortConfiguration) -> Unit,
    modifier: Modifier = Modifier,
    onClick: (VideoPlaylistUiEntity) -> Unit = {},
    onLongClick: (VideoPlaylistUiEntity) -> Unit = {},
    onConsumedPlaylistRemovedEvent: () -> Unit = {},
    onDeleteButtonClicked: (Set<VideoPlaylistUiEntity>) -> Unit = {},
    onRemovedDialogDismiss: () -> Unit = {},
    snackBarQueue: SnackbarEventQueue = rememberSnackBarQueue(),
    showRenameVideoPlaylistDialog: () -> Unit = {},
    createVideoPlaylist: (String) -> Unit = {},
    updatedVideoPlaylistTitle: (NodeId, String) -> Unit = { _, _ -> },
    resetErrorMessage: () -> Unit = {},
    resetShowRenameVideoPlaylistDialog: () -> Unit = {},
    resetShowCreateVideoPlaylistDialog: () -> Unit = {},
    resetCreateVideoPlaylistSuccessEvent: () -> Unit = {},
    resetUpdateTitleSuccessEvent: () -> Unit = {},
    getPresetNewVideoPlaylistTitle: (String) -> String = { "" },
    onNavigateToDetail: (Long, PlaylistType) -> Unit = { _, _ -> },
    newlyCreatedVideoPlaylist: (Long) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(),
) {
    val lazyListState = rememberLazyListState()
    val resources = LocalResources.current
    val snackBarHostState = LocalSnackBarHostState.current

    var showSortBottomSheet by rememberSaveable { mutableStateOf(false) }
    val sortBottomSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    var showPlaylistBottomSheet by rememberSaveable { mutableStateOf(false) }
    val playlistBottomSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    var selectedVideoPlaylist by remember { mutableStateOf<VideoPlaylistUiEntity?>(null) }

    var showRemovedDialog by rememberSaveable(showVideoPlaylistRemovedDialog) {
        mutableStateOf(showVideoPlaylistRemovedDialog)
    }

    when (uiState) {
        is VideoPlaylistsTabUiState.Loading -> MediaSkeletonView(
            modifier = modifier.testTag(VIDEO_PLAYLISTS_TAB_LOADING_VIEW_TEST_TAG),
        )

        is VideoPlaylistsTabUiState.Data -> {
            EventEffect(
                event = videoPlaylistEditState.playlistsRemovedEvent,
                onConsumed = onConsumedPlaylistRemovedEvent,
                action = { deletedVideoPlaylistTitles ->
                    if (deletedVideoPlaylistTitles.isNotEmpty()) {
                        val deletedMessage = if (deletedVideoPlaylistTitles.size == 1) {
                            resources.getString(
                                sharedR.string.video_section_playlists_delete_playlists_message_singular,
                                deletedVideoPlaylistTitles[0]
                            )
                        } else {
                            resources.getQuantityString(
                                sharedR.plurals.video_section_playlists_delete_playlists_message,
                                deletedVideoPlaylistTitles.size,
                                deletedVideoPlaylistTitles.size
                            )
                        }
                        snackBarQueue.queueMessage(deletedMessage)
                    }
                }
            )

            EventEffect(
                event = videoPlaylistEditState.updateTitleSuccessEvent,
                onConsumed = resetUpdateTitleSuccessEvent,
                action = {
                    selectedVideoPlaylist = null
                    resetShowRenameVideoPlaylistDialog()
                    snackBarHostState?.showAutoDurationSnackbar(
                        resources.getString(sharedR.string.context_correctly_renamed)
                    )
                }
            )

            EventEffect(
                event = videoPlaylistEditState.createVideoPlaylistSuccessEvent,
                onConsumed = resetCreateVideoPlaylistSuccessEvent,
                action = {
                    newlyCreatedVideoPlaylist(it.id.longValue)
                }
            )

            if (videoPlaylistEditState.showCreateVideoPlaylist) {
                val defaultVideoPlaylistTitle =
                    stringResource(sharedR.string.create_new_video_playlist_input_title_placeholder)
                EditVideoPlaylistDialog(
                    modifier = Modifier.testTag(
                        VIDEO_PLAYLISTS_TAB_CREATE_VIDEO_PLAYLIST_DIALOG_TEST_TAG
                    ),
                    handle = -1L,
                    title = stringResource(id = sharedR.string.video_section_playlists_create_playlist_dialog_title),
                    positiveButtonText = stringResource(id = sharedR.string.general_create_label),
                    onConfirm = { _, title ->
                        Analytics.tracker.trackEvent(MediaScreenCreateVideoPlaylistDialogConfirmedEvent)
                        createVideoPlaylist(title)
                    },
                    resetErrorMessage = resetErrorMessage,
                    onDismiss = {
                        // Covers the cancel button, the back key and tapping outside; the
                        // confirm button must not also report it or one cancel counts twice.
                        Analytics.tracker.trackEvent(MediaScreenCreateVideoPlaylistDialogDismissedEvent)
                        resetShowCreateVideoPlaylistDialog()
                    },
                    inputPlaceHolderText = {
                        getPresetNewVideoPlaylistTitle(defaultVideoPlaylistTitle)
                    },
                    errorText = videoPlaylistEditState.editVideoPlaylistErrorMessage,
                )
            }

            if (uiState.videoPlaylistEntities.isEmpty()) {
                EmptyStateView(
                    modifier = modifier.testTag(VIDEO_PLAYLISTS_TAB_EMPTY_VIEW_TEST_TAG),
                    title = stringResource(id = sharedR.string.video_section_playlists_empty_hint_playlist),
                    imagePainter = painterResource(id = iconPackR.drawable.ic_playlist_glass)
                )
            } else {
                val items = uiState.videoPlaylistEntities.filter { playlist ->
                    playlist.title.contains(uiState.query ?: "", true)
                }
                FastScrollLazyColumn(
                    state = lazyListState,
                    totalItems = items.size,
                    modifier = modifier
                        .padding(contentPadding.excludingBottomPadding())
                        .testTag(VIDEO_PLAYLISTS_TAB_ALL_PLAYLISTS_VIEW_TEST_TAG),
                    contentPadding = PaddingValues(
                        bottom = contentPadding.calculateSafeBottomPadding(),
                    )
                ) {
                    item(key = "header") {
                        NodeHeaderItem(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .padding(bottom = 8.dp),
                            onSortOrderClick = { showSortBottomSheet = true },
                            onChangeViewTypeClick = {},
                            onEnterMediaDiscoveryClick = {},
                            sortConfiguration = uiState.selectedSortConfiguration,
                            isListView = true,
                            showSortOrder = true,
                            showChangeViewType = false,
                        )
                    }

                    items(count = items.size, key = { items[it].id.longValue }) {
                        val videoPlaylistItem = items[it]
                        VideoPlaylistItemView(
                            emptyPlaylistIcon = iconPackR.drawable.ic_video_playlist_default_thumbnail,
                            noThumbnailIcon = iconPackR.drawable.ic_video_playlist_no_thumbnail,
                            title = videoPlaylistItem.title,
                            numberOfVideos = videoPlaylistItem.numberOfVideos,
                            thumbnailList = videoPlaylistItem.thumbnailList?.map { id ->
                                ThumbnailRequest(id)
                            },
                            sensitiveIndices = videoPlaylistItem.sensitiveThumbnailIndices
                                .takeIf { uiState.isHiddenNodesEnabled }
                                .orEmpty(),
                            totalDuration = videoPlaylistItem.totalDuration,
                            isSelected = videoPlaylistItem.isSelected,
                            isSelectionMode = uiState.isSelectionMode,
                            isSystemVideoPlaylist = videoPlaylistItem.isSystemVideoPlayer,
                            onClick = {
                                if (uiState.selectedPlaylists.isEmpty()) {
                                    onNavigateToDetail(
                                        videoPlaylistItem.id.longValue,
                                        videoPlaylistItem.type,
                                    )
                                } else {
                                    onClick(videoPlaylistItem)
                                }
                            },
                            onMenuClick = {
                                showPlaylistBottomSheet = true
                                selectedVideoPlaylist = videoPlaylistItem
                            },
                            onLongClick = { onLongClick(videoPlaylistItem) }
                        )
                    }
                }
                if (showSortBottomSheet) {
                    SortBottomSheet(
                        modifier = Modifier.testTag(VIDEO_PLAYLISTS_TAB_SORT_BOTTOM_SHEET_TEST_TAG),
                        title = stringResource(sharedR.string.action_sort_by_header),
                        options = uiState.sortOptions,
                        sheetState = sortBottomSheetState,
                        selectedSort = SortBottomSheetResult(
                            sortOptionItem = uiState.selectedSortConfiguration.sortOption,
                            sortDirection = uiState.selectedSortConfiguration.sortDirection
                        ),
                        onSortOptionSelected = { result ->
                            result?.let {
                                onSortNodes(
                                    NodeSortConfiguration(
                                        sortOption = it.sortOptionItem,
                                        sortDirection = it.sortDirection
                                    )
                                )
                                showSortBottomSheet = false
                            }
                        },
                        onDismissRequest = {
                            showSortBottomSheet = false
                        }
                    )
                }

                if (showRemovedDialog) {
                    VideoPlaylistsRemovedDialog(
                        onDeleteButtonClicked = {
                            val playlists = uiState.selectedPlaylists.ifEmpty {
                                selectedVideoPlaylist?.let(::setOf).orEmpty()
                            }
                            onDeleteButtonClicked(playlists)
                            if (selectedVideoPlaylist != null) {
                                selectedVideoPlaylist = null
                            }
                        },
                        onRemovedDialogDismiss = {
                            onRemovedDialogDismiss()
                            showRemovedDialog = false
                        }
                    )
                }

                if (showPlaylistBottomSheet) {
                    VideoPlaylistBottomSheet(
                        actions = listOf(
                            VideoPlaylistRenameMenuAction(),
                            VideoPlaylistsTrashMenuAction()
                        ),
                        sheetState = playlistBottomSheetState,
                        onActionClicked = { action ->
                            when (action) {
                                is VideoPlaylistRenameMenuAction -> showRenameVideoPlaylistDialog()
                                is VideoPlaylistsTrashMenuAction -> {
                                    showRemovedDialog = true
                                    showPlaylistBottomSheet = false
                                }
                            }
                        },
                        onDismissRequest = {
                            showPlaylistBottomSheet = false
                            selectedVideoPlaylist = null
                        },
                        modifier = Modifier
                    )
                }

                if (videoPlaylistEditState.showUpdateVideoPlaylist) {
                    EditVideoPlaylistDialog(
                        modifier = Modifier.testTag(
                            VIDEO_PLAYLISTS_TAB_RENAME_VIDEO_PLAYLIST_DIALOG_TEST_TAG
                        ),
                        handle = selectedVideoPlaylist?.id?.longValue ?: -1,
                        title = stringResource(id = sharedR.string.context_rename),
                        positiveButtonText = stringResource(id = sharedR.string.context_rename),
                        onConfirm = { handle, title ->
                            updatedVideoPlaylistTitle(NodeId(handle), title)
                            showPlaylistBottomSheet = false
                        },
                        resetErrorMessage = resetErrorMessage,
                        onDismiss = {
                            selectedVideoPlaylist = null
                            resetShowRenameVideoPlaylistDialog()
                        },
                        initialInputText = selectedVideoPlaylist?.title ?: "",
                        errorText = videoPlaylistEditState.editVideoPlaylistErrorMessage,
                    )
                }
            }
        }

        is VideoPlaylistsTabUiState.Selection -> Unit
    }
}

@Composable
private fun VideoPlaylistsRemovedDialog(
    onDeleteButtonClicked: () -> Unit,
    onRemovedDialogDismiss: () -> Unit,
) {
    BasicDialog(
        modifier = Modifier.testTag(
            VIDEO_PLAYLISTS_TAB_DELETE_VIDEO_PLAYLIST_DIALOG_TEST_TAG
        ),
        title = stringResource(id = sharedR.string.video_section_playlists_delete_playlist_dialog_title),
        description = null,
        positiveButtonText = stringResource(sharedR.string.video_section_playlists_delete_playlist_dialog_delete_button),
        negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
        onPositiveButtonClicked = {
            onDeleteButtonClicked()
            onRemovedDialogDismiss()
        },
        onNegativeButtonClicked = onRemovedDialogDismiss,
        onDismiss = onRemovedDialogDismiss
    )
}

/**
 * Test tag for loading view.
 */
const val VIDEO_PLAYLISTS_TAB_LOADING_VIEW_TEST_TAG = "video_playlists_tab:loading_view"

/**
 * Test tag for empty view
 */
const val VIDEO_PLAYLISTS_TAB_EMPTY_VIEW_TEST_TAG = "video_playlists_tab:empty_view"

/**
 * Test tag for the video playlist tab all video playlists
 */
const val VIDEO_PLAYLISTS_TAB_ALL_PLAYLISTS_VIEW_TEST_TAG = "video_playlists_tab:view_all_playlists"

/**
 * Test tag for the video playlist tab sort bottom sheet
 */
const val VIDEO_PLAYLISTS_TAB_SORT_BOTTOM_SHEET_TEST_TAG = "video_playlists_tab:sort_bottom_sheet"

/**
 * Test tag for DeleteVideoPlaylistDialog
 */
const val VIDEO_PLAYLISTS_TAB_DELETE_VIDEO_PLAYLIST_DIALOG_TEST_TAG =
    "video_playlists_tab:dialog_delete_video_playlist"

/**
 * Test tag for RenameVideoPlaylistDialog
 */
const val VIDEO_PLAYLISTS_TAB_RENAME_VIDEO_PLAYLIST_DIALOG_TEST_TAG =
    "video_playlists_tab:dialog_rename_video_playlist"


/**
 * Test tag for CreateVideoPlaylistDialog
 */
const val VIDEO_PLAYLISTS_TAB_CREATE_VIDEO_PLAYLIST_DIALOG_TEST_TAG =
    "video_playlists_tab:dialog_create_video_playlist"

