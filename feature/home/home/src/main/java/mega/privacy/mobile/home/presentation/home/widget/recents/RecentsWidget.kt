package mega.privacy.mobile.home.presentation.home.widget.recents

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.core.nodecomponents.action.HandleNodeAction3
import mega.privacy.android.core.nodecomponents.action.NodeOptionsActionViewModel
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.core.nodecomponents.sheet.home.HomeFabOptionsBottomSheetNavKey
import mega.privacy.android.core.nodecomponents.sheet.options.HandleNodeOptionsActionResult
import mega.privacy.android.core.nodecomponents.sheet.options.NodeOptionsBottomSheetNavKey
import mega.privacy.android.domain.entity.NodeLabel
import mega.privacy.android.domain.entity.RecentActionBucket
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.home.HomeWidget
import mega.privacy.android.navigation.contract.home.HomeWidgetOrder
import mega.privacy.android.navigation.contract.queue.snackbar.rememberSnackBarQueue
import mega.privacy.android.navigation.destination.RecentsBucketScreenNavKey
import mega.privacy.android.navigation.destination.RecentsScreenNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.RecentsChildNodeMoreButtonPressedEvent
import mega.privacy.mobile.analytics.event.RecentsViewAllButtonPressedEvent
import mega.privacy.mobile.home.presentation.home.rememberNoConnectionSnackbar
import mega.privacy.mobile.home.presentation.home.widget.common.HomeWidgetHeader
import mega.privacy.mobile.home.presentation.recents.RecentsViewModel
import mega.privacy.mobile.home.presentation.recents.RecentsWidgetConstants
import mega.privacy.mobile.home.presentation.recents.model.RecentActionTitleText
import mega.privacy.mobile.home.presentation.recents.model.RecentsUiItem
import mega.privacy.mobile.home.presentation.recents.model.RecentsUiState
import mega.privacy.mobile.home.presentation.recents.view.RecentDateHeader
import mega.privacy.mobile.home.presentation.recents.view.RecentsEmptyView
import mega.privacy.mobile.home.presentation.recents.view.RecentsHiddenView
import mega.privacy.mobile.home.presentation.recents.view.RecentsListItemView
import mega.privacy.mobile.home.presentation.recents.view.RecentsLoadingView
import mega.privacy.mobile.home.presentation.recents.view.RecentsOptionsBottomSheet
import javax.inject.Inject

class RecentsWidget @Inject constructor() : HomeWidget {

    override val identifier: String = "RecentsWidgetProvider"
    override val defaultOrder: HomeWidgetOrder = HomeWidgetOrder.Recents
    override val canDelete: Boolean = false
    override val isConfigurable: Boolean = true
    override val isDraggable: Boolean = true
    override suspend fun getWidgetName() = LocalizedText.StringRes(sharedR.string.section_recents)

    @Composable
    override fun DisplayWidget(
        modifier: Modifier,
        navigationHandler: NavigationHandler,
        transferHandler: TransferHandler,
    ) {
        val viewModel = hiltViewModel<RecentsViewModel, RecentsViewModel.Factory> { factory ->
            factory.create(maxBucketCount = RecentsWidgetConstants.WIDGET_MAX_BUCKETS)
        }
        val nodeOptionsActionViewModel =
            hiltViewModel<NodeOptionsActionViewModel, NodeOptionsActionViewModel.Factory>(
                creationCallback = { it.create(NodeSourceType.RECENTS_BUCKET) }
            )
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val coroutineScope = rememberCoroutineScope()
        val snackBarEventQueue = rememberSnackBarQueue()
        val snackBarHostState = LocalSnackBarHostState.current
        var openedFileNode by remember { mutableStateOf<Pair<TypedFileNode, NodeSourceType>?>(null) }
        var showOptionsBottomSheet by rememberSaveable { mutableStateOf(false) }
        val context = LocalContext.current
        val resources = LocalResources.current
        val showNoConnectionSnackbar = rememberNoConnectionSnackbar()
        RecentsView(
            uiState = uiState,
            modifier = modifier,
            onFileClicked = { node, source ->
                // A file that is not saved for offline has no local copy, so opening it needs a
                // connection.
                if (uiState.isOfflineMode && !node.isAvailableOffline) {
                    showNoConnectionSnackbar()
                } else {
                    openedFileNode = node to source
                }
            },
            onMenuClicked = { node, source ->
                navigationHandler.navigate(
                    NodeOptionsBottomSheetNavKey(
                        nodeHandle = node.id.longValue,
                        nodeSourceType = source
                    )
                )
            },
            onBucketClicked = { item ->
                navigationHandler.navigate(
                    RecentsBucketScreenNavKey(
                        identifier = item.bucket.id,
                        isMediaBucket = item.isMediaBucket,
                        folderName = item.parentFolderName.get(context),
                        folderHandle = item.bucket.parentNodeId.longValue,
                        nodeSourceType = item.nodeSourceType,
                        timestamp = item.bucket.timestamp,
                        fileCount = item.bucket.nodes.size,
                    )
                )
            },
            onWidgetOptionsClicked = { showOptionsBottomSheet = true },
            onShowRecentActivity = viewModel::showRecentActivity,
            onUploadClicked = {
                if (uiState.isOfflineMode) {
                    showNoConnectionSnackbar()
                } else {
                    navigationHandler.navigate(HomeFabOptionsBottomSheetNavKey)
                }
            },
            onViewAllClicked = {
                navigationHandler.navigate(RecentsScreenNavKey)
            }
        )

        openedFileNode?.let { (node, source) ->
            HandleNodeAction3(
                typedFileNode = node,
                snackBarHostState = snackBarHostState,
                coroutineScope = coroutineScope,
                onActionHandled = { openedFileNode = null },
                nodeSourceData = NodeSourceData.Default(source),
                onDownloadEvent = transferHandler::setTransferEvent,
                onNavigate = navigationHandler::navigate,
            )
        }

        RecentsOptionsBottomSheet(
            isVisible = showOptionsBottomSheet,
            onDismiss = { showOptionsBottomSheet = false },
            isHideRecentsEnabled = uiState.isHideRecentsEnabled,
            onShowRecentActivity = viewModel::showRecentActivity,
            onHideRecentActivity = {
                viewModel.hideRecentActivity()
                coroutineScope.launch {
                    snackBarEventQueue.queueMessage(resources.getString(sharedR.string.home_recents_snackbar_activity_hidden))
                }
            },
            onClearRecentActivity = viewModel::clearRecentActivity
        )

        HandleNodeOptionsActionResult(
            nodeOptionsActionViewModel = nodeOptionsActionViewModel,
            navigationHandler = navigationHandler,
            onTransfer = transferHandler::setTransferEvent,
        )
    }
}

@Composable
fun RecentsView(
    uiState: RecentsUiState,
    onFileClicked: (TypedFileNode, NodeSourceType) -> Unit,
    onMenuClicked: (TypedFileNode, NodeSourceType) -> Unit,
    onBucketClicked: (RecentsUiItem) -> Unit = {},
    onShowRecentActivity: () -> Unit,
    onWidgetOptionsClicked: () -> Unit,
    onUploadClicked: () -> Unit,
    modifier: Modifier = Modifier,
    onViewAllClicked: () -> Unit,
) {
    Column(modifier = modifier) {
        HomeWidgetHeader(
            title = stringResource(sharedR.string.section_recents),
            showChevron = false,
            onClick = {},
            trailingContent = { RecentsOptionsButton(onClick = onWidgetOptionsClicked) },
        )
        when {
            uiState.isHideRecentsEnabled -> {
                RecentsHiddenView(
                    modifier = modifier,
                    onShowActivityClicked = onShowRecentActivity,
                )
            }

            uiState.isLoading -> {
                RecentsLoadingView()
            }

            uiState.isEmpty -> {
                RecentsEmptyView(
                    onUploadClicked = onUploadClicked
                )
            }

            else -> {
                val grouped = remember(uiState.recentActionItems) {
                    uiState.recentActionItems.groupBy { it.bucket.dateTimestamp }
                }
                grouped.forEach { (dateTimestamp, itemsForDate) ->
                    RecentDateHeader(dateTimestamp)

                    itemsForDate.forEach { item ->
                        RecentsListItemView(
                            item = item,
                            onItemClicked = {
                                if (item.isSingleNode) {
                                    item.firstNode?.let { node ->
                                        onFileClicked(node, item.nodeSourceType)
                                    }
                                } else {
                                    onBucketClicked(item)
                                }
                            },
                            onMenuClicked = {
                                Analytics.tracker.trackEvent(RecentsChildNodeMoreButtonPressedEvent)
                                item.firstNode?.let { node ->
                                    onMenuClicked(node, item.nodeSourceType)
                                }
                            }
                        )
                    }
                }

                if (uiState.recentActionItems.size >= RecentsWidgetConstants.WIDGET_MAX_BUCKETS) {
                    TextButton(
                        onClick = {
                            Analytics.tracker.trackEvent(RecentsViewAllButtonPressedEvent)
                            onViewAllClicked()
                        },
                        modifier = Modifier.testTag(RECENTS_VIEW_ALL_BUTTON_TEST_TAG),
                        contentPadding = PaddingValues(
                            horizontal = 16.dp,
                        )
                    ) {
                        MegaText(
                            text = stringResource(sharedR.string.home_recents_button_view_all),
                            style = AppTheme.typography.titleSmall.copy(
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.W500
                            )
                        )
                    }
                }
            }
        }
    }
}

internal const val RECENTS_VIEW_ALL_BUTTON_TEST_TAG = "recents_widget:view_all_button"


/**
 * The three-dot button in the Recents header that opens the widget options sheet.
 */
@Composable
private fun RecentsOptionsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(16.dp)
            .wrapContentSize(unbounded = true, align = Alignment.Center)
            .size(48.dp)
            .clickable { onClick() }
            .testTag(RECENTS_MENU_TEST_TAG),
        contentAlignment = Alignment.Center,
    ) {
        MegaIcon(
            imageVector = IconPack.Medium.Thin.Outline.MoreVertical,
            contentDescription = "3 dots",
            tint = IconColor.Secondary,
            modifier = Modifier.size(16.dp),
        )
    }
}

internal const val RECENTS_MENU_TEST_TAG = "recents_widget:menu"

@CombinedThemePreviews
@Composable
private fun RecentsViewPreview() {
    AndroidThemeForPreviews {
        RecentsView(
            uiState = RecentsUiState(
                recentActionItems = mockRecentsUiItemList(),
                isNodesLoading = false,
                isHiddenNodeSettingsLoading = false
            ),
            onFileClicked = { _, _ -> },
            onMenuClicked = { _, _ -> },
            onWidgetOptionsClicked = {},
            onShowRecentActivity = {},
            onUploadClicked = {},
            onViewAllClicked = {}
        )
    }
}

@CombinedThemePreviews
@Composable
private fun RecentsHiddenViewPreview() {
    AndroidThemeForPreviews {
        RecentsView(
            uiState = RecentsUiState(
                recentActionItems = emptyList(),
                isNodesLoading = false,
                isHideRecentsEnabled = true
            ),
            onFileClicked = { _, _ -> },
            onMenuClicked = { _, _ -> },
            onWidgetOptionsClicked = {},
            onShowRecentActivity = {},
            onUploadClicked = {},
            onViewAllClicked = {}
        )
    }
}

@CombinedThemePreviews
@Composable
private fun RecentsViewEmptyPreview() {
    AndroidThemeForPreviews {
        RecentsView(
            uiState = RecentsUiState(
                recentActionItems = emptyList(),
                isNodesLoading = false,
                isHiddenNodeSettingsLoading = false
            ),
            onFileClicked = { _, _ -> },
            onMenuClicked = { _, _ -> },
            onWidgetOptionsClicked = {},
            onShowRecentActivity = {},
            onUploadClicked = {},
            onViewAllClicked = {}
        )
    }
}

@CombinedThemePreviews
@Composable
private fun RecentsViewLoadingPreview() {
    AndroidThemeForPreviews {
        RecentsView(
            uiState = RecentsUiState(
                recentActionItems = emptyList(),
                isNodesLoading = true,
                isHiddenNodeSettingsLoading = true
            ),
            onFileClicked = { _, _ -> },
            onMenuClicked = { _, _ -> },
            onWidgetOptionsClicked = {},
            onShowRecentActivity = {},
            onUploadClicked = {},
            onViewAllClicked = {}
        )
    }
}

internal fun createMockRecentsUiItem(
    title: RecentActionTitleText,
    parentFolderName: LocalizedText,
    timestamp: Long,
    icon: Int = IconPackR.drawable.ic_generic_medium_solid,
    shareIcon: Int? = null,
    isMediaBucket: Boolean = false,
    isUpdate: Boolean = false,
    updatedByText: LocalizedText? = null,
    userName: String? = null,
    isFavourite: Boolean = false,
    nodeLabel: NodeLabel? = null,
): RecentsUiItem {
    val mockBucket = RecentActionBucket(
        id = "bucket_$timestamp",
        timestamp = timestamp,
        dateTimestamp = timestamp,
        userEmail = "test@example.com",
        parentNodeId = NodeId(1L),
        isUpdate = isUpdate,
        isMedia = isMediaBucket,
        nodes = emptyList(),
    )
    return RecentsUiItem(
        title = title,
        icon = icon,
        shareIcon = shareIcon,
        parentFolderName = parentFolderName,
        isMediaBucket = isMediaBucket,
        isUpdate = isUpdate,
        updatedByText = updatedByText,
        userName = userName,
        isFavourite = isFavourite,
        nodeLabel = nodeLabel,
        bucket = mockBucket,
        isSingleNode = !isMediaBucket,
        isSensitive = false
    )
}


internal fun mockRecentsUiItemList() = listOf(
    createMockRecentsUiItem(
        title = RecentActionTitleText.MediaBucketImagesOnly(5),
        parentFolderName = LocalizedText.Literal("Photos"),
        timestamp = System.currentTimeMillis() / 1000 - 3600,
        icon = IconPackR.drawable.ic_image_stack_medium_solid,
        isMediaBucket = true,
        shareIcon = IconPackR.drawable.ic_folder_incoming_medium_solid,
    ),
    createMockRecentsUiItem(
        title = RecentActionTitleText.SingleNode("Document.pdf"),
        parentFolderName = LocalizedText.Literal("Cloud Drive"),
        timestamp = System.currentTimeMillis() / 1000 - 207203,
        icon = IconPackR.drawable.ic_pdf_medium_solid,
        isFavourite = true,
        nodeLabel = NodeLabel.RED,
    ),
    createMockRecentsUiItem(
        title = RecentActionTitleText.RegularBucket("Presentation.pptx", 3),
        parentFolderName = LocalizedText.Literal("Work"),
        timestamp = System.currentTimeMillis() / 1000 - 207202,
        icon = IconPackR.drawable.ic_generic_medium_solid,
        isUpdate = true,
        updatedByText = LocalizedText.StringRes(
            sharedR.string.update_action_bucket,
            listOf("John Doe")
        ),
        userName = "John Doe",
    ),
    createMockRecentsUiItem(
        title = RecentActionTitleText.SingleNode("Test.pptx"),
        parentFolderName = LocalizedText.Literal("Work"),
        timestamp = System.currentTimeMillis() / 1000 - 207201,
        icon = IconPackR.drawable.ic_generic_medium_solid,
        isUpdate = true,
        updatedByText = LocalizedText.StringRes(
            sharedR.string.update_action_bucket,
            listOf("John Doe")
        ),
        userName = "John Doe",
    ),
)
