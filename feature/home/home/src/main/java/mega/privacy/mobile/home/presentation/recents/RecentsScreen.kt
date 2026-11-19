package mega.privacy.mobile.home.presentation.recents

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.nodecomponents.action.HandleNodeAction3
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.core.nodecomponents.sheet.home.HomeFabOptionsBottomSheetNavKey
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.android.core.ui.extensions.LaunchedOnceEffect
import mega.privacy.android.navigation.contract.menu.CommonMenuAction
import mega.privacy.android.core.transfers.widget.TransfersToolbarWidget
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.queue.snackbar.rememberSnackBarQueue
import mega.privacy.android.navigation.destination.RecentsBucketScreenNavKey
import mega.privacy.android.navigation.destination.TransfersNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.BackButtonPressedEvent
import mega.privacy.mobile.analytics.event.RecentsScreenEvent
import mega.privacy.mobile.home.presentation.home.rememberNoConnectionSnackbar
import mega.privacy.mobile.home.presentation.home.widget.recents.mockRecentsUiItemList
import mega.privacy.mobile.home.presentation.recents.model.RecentsUiItem
import mega.privacy.mobile.home.presentation.recents.model.RecentsUiState
import mega.privacy.mobile.home.presentation.recents.view.RecentsEmptyView
import mega.privacy.mobile.home.presentation.recents.view.RecentsHiddenView
import mega.privacy.mobile.home.presentation.recents.view.RecentsLazyListView
import mega.privacy.mobile.home.presentation.recents.view.RecentsLoadingView
import mega.privacy.mobile.home.presentation.recents.view.RecentsOptionsBottomSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentsScreen(
    viewModel: RecentsViewModel,
    onNavigate: (NavKey) -> Unit,
    transferHandler: TransferHandler,
    onBack: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val snackBarEventQueue = rememberSnackBarQueue()
    val showNoConnectionSnackbar = rememberNoConnectionSnackbar()
    val snackBarHostState = LocalSnackBarHostState.current
    val resources = LocalResources.current
    var openedFileNode by remember { mutableStateOf<Pair<TypedFileNode, NodeSourceType>?>(null) }
    var showOptionsBottomSheet by rememberSaveable { mutableStateOf(false) }

    LaunchedOnceEffect {
        Analytics.tracker.trackEvent(RecentsScreenEvent)
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        topBar = {
            MegaTopAppBar(
                title = stringResource(sharedR.string.section_recents),
                navigationType = AppBarNavigationType.Back {
                    Analytics.tracker.trackEvent(BackButtonPressedEvent)
                    onBack()
                },
                trailingIcons = {
                    TransfersToolbarWidget { onNavigate(TransfersNavKey()) }
                },
                actions = listOf(
                    MenuActionWithClick(CommonMenuAction.More) {
                        showOptionsBottomSheet = true
                    }
                )
            )
        },
    ) { paddingValues ->
        RecentsScreenContent(
            uiState = uiState,
            modifier = Modifier.padding(paddingValues),
            onFileClicked = { node, source ->
                // A file that is not saved for offline has no local copy, so opening it needs a
                // connection.
                if (uiState.isOfflineMode && !node.isAvailableOffline) {
                    showNoConnectionSnackbar()
                } else {
                    openedFileNode = node to source
                }
            },
            onBucketClicked = { item ->
                onNavigate(
                    RecentsBucketScreenNavKey(
                        identifier = item.bucket.id,
                        isMediaBucket = item.isMediaBucket,
                        folderName = item.bucket.parentFolderName,
                        folderHandle = item.bucket.parentNodeId.longValue,
                        nodeSourceType = item.nodeSourceType,
                        timestamp = item.bucket.timestamp,
                        fileCount = item.bucket.nodes.size,
                    )
                )
            },
            onMenuClicked = { node, source ->
                onNavigate(
                    NodeOptionsBottomSheetNavKey(
                        nodeHandle = node.id.longValue,
                        nodeSourceType = source
                    )
                )
            },
            onShowRecentActivity = viewModel::showRecentActivity,
            onUploadClicked = {
                onNavigate(HomeFabOptionsBottomSheetNavKey)
            },
        )
    }

    openedFileNode?.let { (node, source) ->
        HandleNodeAction3(
            typedFileNode = node,
            snackBarHostState = snackBarHostState,
            coroutineScope = coroutineScope,
            onActionHandled = { openedFileNode = null },
            nodeSourceData = NodeSourceData.Default(source),
            onDownloadEvent = transferHandler::setTransferEvent,
            onNavigate = onNavigate,
        )
    }

    RecentsOptionsBottomSheet(
        isVisible = showOptionsBottomSheet,
        onDismiss = { showOptionsBottomSheet = false },
        isHideRecentsEnabled = uiState.isHideRecentsEnabled,
        onShowRecentActivity = viewModel::showRecentActivity,
        onHideRecentActivity = {
            viewModel.hideRecentActivity()
            onBack()
            coroutineScope.launch {
                snackBarEventQueue.queueMessage(resources.getString(sharedR.string.home_recents_snackbar_activity_hidden))
            }
        },
        onClearRecentActivity = viewModel::clearRecentActivity

    )

    EventEffect(
        event = uiState.recentsClearedEvent,
        onConsumed = viewModel::onRecentsClearedEventConsumed
    ) {
        onBack()
    }
}

@Composable
internal fun RecentsScreenContent(
    uiState: RecentsUiState,
    onFileClicked: (TypedFileNode, NodeSourceType) -> Unit,
    onMenuClicked: (TypedFileNode, NodeSourceType) -> Unit,
    onBucketClicked: (RecentsUiItem) -> Unit,
    onShowRecentActivity: () -> Unit,
    onUploadClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        uiState.isHideRecentsEnabled -> {
            Box(modifier = modifier) {
                RecentsHiddenView(
                    onShowActivityClicked = onShowRecentActivity,
                )
            }
        }

        uiState.isLoading -> {
            Box(modifier = modifier) {
                RecentsLoadingView()
            }
        }

        // Offline, an empty list means that the recent actions could not load, not that the
        // account has no recent activity.
        uiState.isEmpty && uiState.isOfflineMode -> {
            EmptyStateView(
                modifier = modifier
                    .fillMaxSize()
                    .testTag(RECENTS_OFFLINE_EMPTY_TEST_TAG),
                imagePainter = painterResource(id = IconPackR.drawable.ic_no_cloud),
                title = stringResource(sharedR.string.sync_no_network_state),
            )
        }

        uiState.isEmpty -> {
            Box(modifier = modifier) {
                RecentsEmptyView(
                    onUploadClicked = onUploadClicked
                )
            }
        }

        else -> {
            RecentsLazyListView(
                items = uiState.recentActionItems,
                modifier = modifier,
                onFileClicked = onFileClicked,
                onMenuClicked = onMenuClicked,
                onBucketClicked = onBucketClicked,
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun RecentsScreenContentPreview() {
    AndroidThemeForPreviews {
        RecentsScreenContent(
            uiState = RecentsUiState(
                recentActionItems = mockRecentsUiItemList(),
                isNodesLoading = false,
                isHiddenNodeSettingsLoading = false
            ),
            onFileClicked = { _, _ -> },
            onMenuClicked = { _, _ -> },
            onBucketClicked = { },
            onShowRecentActivity = {},
            onUploadClicked = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun RecentsScreenContentEmptyPreview() {
    AndroidThemeForPreviews {
        RecentsScreenContent(
            uiState = RecentsUiState(
                recentActionItems = emptyList(),
                isNodesLoading = false,
                isHiddenNodeSettingsLoading = false
            ),
            onFileClicked = { _, _ -> },
            onMenuClicked = { _, _ -> },
            onBucketClicked = { },
            onShowRecentActivity = {},
            onUploadClicked = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun RecentsScreenContentOfflineEmptyPreview() {
    AndroidThemeForPreviews {
        RecentsScreenContent(
            uiState = RecentsUiState(
                recentActionItems = emptyList(),
                isNodesLoading = false,
                isHiddenNodeSettingsLoading = false,
                isOfflineMode = true,
            ),
            onFileClicked = { _, _ -> },
            onMenuClicked = { _, _ -> },
            onBucketClicked = { },
            onShowRecentActivity = {},
            onUploadClicked = {},
        )
    }
}

@CombinedThemePreviews
@Composable
private fun RecentsScreenContentLoadingPreview() {
    AndroidThemeForPreviews {
        RecentsScreenContent(
            uiState = RecentsUiState(
                recentActionItems = emptyList(),
                isNodesLoading = true,
                isHiddenNodeSettingsLoading = false
            ),
            onFileClicked = { _, _ -> },
            onMenuClicked = { _, _ -> },
            onBucketClicked = { },
            onShowRecentActivity = {},
            onUploadClicked = {},
        )
    }
}

internal const val RECENTS_OFFLINE_EMPTY_TEST_TAG = "recents:offline_empty"
