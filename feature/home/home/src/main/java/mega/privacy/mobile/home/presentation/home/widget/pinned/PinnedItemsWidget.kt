package mega.privacy.mobile.home.presentation.home.widget.pinned

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.MegaText
import mega.privacy.android.analytics.Analytics
import mega.android.core.ui.model.SnackbarAttributes
import mega.android.core.ui.components.list.GenericListItem
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.privacy.android.core.nodecomponents.action.HandleNodeAction3
import mega.privacy.android.core.nodecomponents.action.NodeSourceData
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.entity.navigation.Flagged
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.feature.home.R
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.TransferHandler
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.contract.home.HomeWidget
import mega.privacy.android.navigation.contract.home.HomeWidgetOrder
import mega.privacy.android.navigation.contract.queue.snackbar.rememberSnackBarQueue
import mega.privacy.android.navigation.destination.CloudDriveNavKey
import mega.privacy.android.navigation.destination.PinToHomeNavKey
import mega.privacy.android.navigation.destination.PinnedItemsScreenNavKey
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType
import mega.privacy.android.shared.nodes.components.previewdata.previewTypedFolderNode
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.PinnedItemsViewAllButtonPressedEvent
import mega.privacy.mobile.analytics.event.PinnedItemsWidgetAddPinButtonPressedEvent
import mega.privacy.mobile.analytics.event.PinnedItemsWidgetFileItemSelectedEvent
import mega.privacy.mobile.analytics.event.PinnedItemsWidgetFolderItemSelectedEvent
import mega.privacy.mobile.home.presentation.home.widget.common.HomeWidgetEmptyAction
import mega.privacy.mobile.home.presentation.home.widget.common.HomeWidgetEmptyView
import mega.privacy.mobile.home.presentation.home.widget.common.HomeWidgetHeader
import mega.privacy.mobile.home.presentation.pinned.UnavailablePinnedItemDialog
import javax.inject.Inject

/**
 * Home widget that displays the files and folders the user pinned to Home. An item the account
 * can no longer reach reads "Unavailable item" and is dimmed; a tap on it offers to unpin it.
 */
class PinnedItemsWidget @Inject constructor() : HomeWidget, Flagged {
    override val identifier: String = "PinnedItemsWidget"
    override val defaultOrder: HomeWidgetOrder = HomeWidgetOrder.Pinned
    override val canDelete: Boolean = true
    override val isConfigurable: Boolean = true
    override val isDraggable: Boolean = true
    override val feature: Feature = ApiFeatures.PinnedHomeItems

    override suspend fun getWidgetName() =
        LocalizedText.StringRes(sharedR.string.home_widget_pinned_section_header)

    @Composable
    override fun DisplayWidget(
        modifier: Modifier,
        navigationHandler: NavigationHandler,
        transferHandler: TransferHandler,
    ) {
        FeatureFlagGate(feature) {
            PinnedItemsContent(
                modifier = modifier,
                navigationHandler = navigationHandler,
                transferHandler = transferHandler,
            )
        }
    }

    @Composable
    private fun PinnedItemsContent(
        modifier: Modifier,
        navigationHandler: NavigationHandler,
        transferHandler: TransferHandler,
    ) {
        val viewModel: PinnedItemsViewModel = hiltViewModel()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        var openedFileNode by remember { mutableStateOf<TypedFileNode?>(null) }
        val coroutineScope = rememberCoroutineScope()
        val snackbarEventQueue = rememberSnackBarQueue()
        val resources = LocalResources.current

        val pickedNodeIds by navigationHandler
            .monitorResult<List<NodeId>>(PinToHomeNavKey.RESULT)
            .collectAsStateWithLifecycle(null)

        LaunchedEffect(pickedNodeIds) {
            pickedNodeIds?.let {
                viewModel.onItemsPicked(it)
                navigationHandler.clearResult(PinToHomeNavKey.RESULT)
            }
        }

        EventEffect(
            event = uiState.itemsPinnedEvent,
            onConsumed = viewModel::onItemsPinnedEventConsumed,
        ) { count ->
            snackbarEventQueue.queueMessage(
                resources.getQuantityString(sharedR.plurals.home_pinned_items_pinned, count, count)
            )
        }

        EventEffect(
            event = uiState.itemUnpinnedEvent,
            onConsumed = viewModel::onItemUnpinnedEventConsumed,
        ) { unpinned ->
            snackbarEventQueue.queueMessage(
                SnackbarAttributes(
                    message = resources.getQuantityString(sharedR.plurals.home_pinned_items_unpinned, 1, 1),
                    action = resources.getString(sharedR.string.general_undo),
                    actionClick = { viewModel.undoUnpin(unpinned) },
                )
            )
        }

        // The id survives rotation; the dialog closes on its own if the item is gone by then.
        var unavailableNodeHandle by rememberSaveable { mutableLongStateOf(NO_NODE) }
        uiState.items.firstOrNull { it.nodeId.longValue == unavailableNodeHandle }?.let { item ->
            UnavailablePinnedItemDialog(
                onUnpin = {
                    unavailableNodeHandle = NO_NODE
                    viewModel.unpin(item.nodeId)
                },
                onDismiss = { unavailableNodeHandle = NO_NODE },
            )
        }

        PinnedItemsView(
            uiState = uiState,
            onChooseItemsClicked = {
                navigationHandler.navigate(PinToHomeNavKey(uiState.pinnedNodeIds))
            },
            onViewAllClicked = { navigationHandler.navigate(PinnedItemsScreenNavKey) },
            onItemClicked = { item ->
                when (val node = item.node) {
                    is TypedFolderNode -> navigationHandler.navigate(
                        CloudDriveNavKey(nodeHandle = node.id.longValue, nodeName = node.name)
                    )

                    is TypedFileNode -> openedFileNode = node
                    else -> Unit
                }
            },
            onUnavailableItemClicked = { item -> unavailableNodeHandle = item.nodeId.longValue },
            modifier = modifier,
        )

        openedFileNode?.let { node ->
            HandleNodeAction3(
                typedFileNode = node,
                onActionHandled = { openedFileNode = null },
                nodeSourceData = NodeSourceData.Default(NodeSourceType.CLOUD_DRIVE),
                onDownloadEvent = transferHandler::setTransferEvent,
                onNavigate = navigationHandler::navigate,
                coroutineScope = coroutineScope,
            )
        }
    }
}

@Composable
internal fun PinnedItemsView(
    uiState: PinnedItemsUiState,
    onChooseItemsClicked: () -> Unit,
    onViewAllClicked: () -> Unit,
    onItemClicked: (PinnedItemUiItem) -> Unit,
    onUnavailableItemClicked: (PinnedItemUiItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        HomeWidgetHeader(
            title = stringResource(sharedR.string.home_widget_pinned_section_header),
            // View all is the only place to unpin, so it must be reachable whenever items exist.
            showChevron = uiState.items.isNotEmpty(),
            onClick = {
                Analytics.tracker.trackEvent(PinnedItemsViewAllButtonPressedEvent)
                onViewAllClicked()
            },
        )

        when {
            uiState.isLoading -> Unit
            uiState.items.isEmpty() -> HomeWidgetEmptyView(
                text = stringResource(sharedR.string.home_widget_pinned_empty_state),
                illustration = R.drawable.illustration_pinned_items,
                action = HomeWidgetEmptyAction(
                    text = stringResource(sharedR.string.home_pinned_add_pin),
                    onClick = {
                        Analytics.tracker.trackEvent(PinnedItemsWidgetAddPinButtonPressedEvent)
                        onChooseItemsClicked()
                    },
                ),
                modifier = Modifier.testTag(PINNED_ITEMS_EMPTY_TEST_TAG),
            )

            else -> uiState.items.forEach { item ->
                GenericListItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (item.isAccessible) 1f else DISABLED_ALPHA)
                        .testTag(PINNED_ITEMS_ITEM_TEST_TAG),
                    leadingElement = {
                        NodeThumbnailView(
                            modifier = Modifier.size(32.dp),
                            layoutType = ThumbnailLayoutType.List,
                            data = null,
                            defaultImage = item.iconRes,
                            contentDescription = null,
                        )
                    },
                    title = {
                        MegaText(
                            text = item.node?.name
                                ?: stringResource(sharedR.string.home_pinned_unavailable_item_title),
                            overflow = TextOverflow.MiddleEllipsis,
                            maxLines = 1,
                            style = AppTheme.typography.bodyMedium,
                        )
                    },
                    subtitle = {},
                    onClickListener = {
                        if (item.isAccessible) {
                            Analytics.tracker.trackEvent(item.selectedEvent())
                            onItemClicked(item)
                        } else {
                            onUnavailableItemClicked(item)
                        }
                    },
                )
            }
        }
    }
}

// Split by type so the dashboard shows whether people pin folders as shortcuts or files.
private fun PinnedItemUiItem.selectedEvent() = if (node is TypedFolderNode) {
    PinnedItemsWidgetFolderItemSelectedEvent
} else {
    PinnedItemsWidgetFileItemSelectedEvent
}

private const val DISABLED_ALPHA = 0.38f
private const val NO_NODE = -1L

internal const val PINNED_ITEMS_EMPTY_TEST_TAG = "pinned_items_widget:empty"
internal const val PINNED_ITEMS_ITEM_TEST_TAG = "pinned_items_widget:item"

@CombinedThemePreviews
@Composable
private fun PinnedItemsViewPreview() {
    AndroidThemeForPreviews {
        PinnedItemsView(
            uiState = PinnedItemsUiState(
                items = listOf(
                    PinnedItemUiItem(
                        nodeId = NodeId(1L),
                        node = previewTypedFolderNode(id = 1L, name = "Clients"),
                        iconRes = IconPackR.drawable.ic_folder_medium_solid,
                    ),
                ),
                isLoading = false,
            ),
            onChooseItemsClicked = {},
            onViewAllClicked = {},
            onItemClicked = {},
            onUnavailableItemClicked = {},
        )
    }
}
