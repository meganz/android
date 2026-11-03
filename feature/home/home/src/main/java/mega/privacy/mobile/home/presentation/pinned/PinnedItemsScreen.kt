package mega.privacy.mobile.home.presentation.pinned

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.GenericListItem
import mega.android.core.ui.components.list.MegaReorderableLazyColumn
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.text.SpannableText
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.model.menu.MenuActionWithClick
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.feature.home.R
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType
import mega.privacy.android.shared.nodes.components.previewdata.previewTypedFolderNode
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.PinnedItemsAddPinButtonPressedEvent
import mega.privacy.mobile.home.presentation.home.widget.viewedlinks.view.ViewedLinkListLoadingItem

/**
 * Lists every file and folder pinned to Home in the order the user arranged them, each with
 * the folder it is in. "Add pin" opens the picker, or tells the user the limit is reached. The
 * pen icon opens Edit mode, where the user drags rows to reorder them and unpins them. An item
 * the account can no longer reach reads "Unavailable item" and is dimmed; a tap on it offers to
 * unpin it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PinnedItemsScreen(
    uiState: PinnedItemsListUiState,
    onItemClicked: (PinnedItemsListItem) -> Unit,
    onAddPinClicked: () -> Unit,
    onEnterEditMode: () -> Unit,
    onExitEditMode: () -> Unit,
    onReorder: (List<NodeId>) -> Unit,
    onUnpin: (NodeId) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(enabled = uiState.isEditMode) { onExitEditMode() }
    // The id survives rotation; the dialog closes on its own if the item is gone by then.
    var unavailableNodeHandle by rememberSaveable { mutableLongStateOf(NO_NODE) }
    val unavailableItem = uiState.items.firstOrNull { it.nodeId.longValue == unavailableNodeHandle }

    unavailableItem?.let { item ->
        UnavailablePinnedItemDialog(
            onUnpin = {
                unavailableNodeHandle = NO_NODE
                onUnpin(item.nodeId)
            },
            onDismiss = { unavailableNodeHandle = NO_NODE },
        )
    }

    MegaScaffoldWithTopAppBarScrollBehavior(
        topBar = {
            if (uiState.isEditMode) {
                MegaTopAppBar(
                    title = stringResource(sharedR.string.home_pinned_edit_title),
                    subtitle = stringResource(sharedR.string.home_pinned_edit_subtitle),
                    navigationType = AppBarNavigationType.Close(onExitEditMode),
                )
            } else {
                MegaTopAppBar(
                    title = stringResource(sharedR.string.home_widget_pinned_section_header),
                    navigationType = AppBarNavigationType.Back(onBack),
                    actions = if (uiState.items.isEmpty()) {
                        emptyList()
                    } else {
                        listOf(MenuActionWithClick(EditPinnedItemsMenuAction) { onEnterEditMode() })
                    },
                )
            }
        },
        floatingActionButton = {
            if (!uiState.isLoading && !uiState.isEditMode) {
                AddPinFab(
                    onClick = {
                        Analytics.tracker.trackEvent(PinnedItemsAddPinButtonPressedEvent)
                        onAddPinClicked()
                    },
                )
            }
        },
    ) { paddingValues ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
        when {
            uiState.isLoading -> LazyColumn(modifier = modifier) {
                items(count = LOADING_PLACEHOLDER_COUNT) { ViewedLinkListLoadingItem() }
            }

            uiState.items.isEmpty() -> EmptyStateView(
                modifier = modifier.testTag(PINNED_ITEMS_EMPTY_TEST_TAG),
                imagePainter = painterResource(R.drawable.illustration_pinned_items),
                title = stringResource(sharedR.string.home_widget_pinned_empty_state),
                description = SpannableText(
                    stringResource(sharedR.string.home_pinned_empty_state_description)
                ),
            )

            uiState.isEditMode -> PinnedItemsEditList(
                items = uiState.items,
                resetKey = uiState.reorderFailedEvent,
                onReorder = onReorder,
                onUnpin = onUnpin,
                modifier = modifier,
            )

            else -> LazyColumn(modifier = modifier) {
                items(items = uiState.items, key = { it.nodeId.longValue }) { item ->
                    PinnedItemRow(
                        item = item,
                        onClick = {
                            if (item.isAccessible) {
                                onItemClicked(item)
                            } else {
                                unavailableNodeHandle = item.nodeId.longValue
                            }
                        },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

/**
 * The rows in Edit mode. A drag reorders a local copy of [items] so every step shows at once,
 * and the order is stored when the drag ends. Each row also offers "Move up" and "Move down" as
 * accessibility actions, so reordering works without dragging.
 *
 * @param resetKey Changes when a store failed; the copy then falls back to [items], which is
 * still the stored order because nothing was emitted
 */
@Composable
private fun PinnedItemsEditList(
    items: List<PinnedItemsListItem>,
    resetKey: Any,
    onReorder: (List<NodeId>) -> Unit,
    onUnpin: (NodeId) -> Unit,
    modifier: Modifier = Modifier,
) {
    var localItems by remember(items, resetKey) { mutableStateOf(items) }
    val moveBy: (NodeId, Int) -> Unit = { nodeId, offset ->
        val from = localItems.indexOfFirst { it.nodeId == nodeId }
        val to = from + offset
        if (from >= 0 && to in localItems.indices) {
            localItems = localItems.toMutableList().apply { add(to, removeAt(from)) }
            onReorder(localItems.map { it.nodeId })
        }
    }

    MegaReorderableLazyColumn(
        items = localItems,
        key = { it.nodeId.longValue },
        modifier = modifier.testTag(PINNED_ITEMS_EDIT_LIST_TEST_TAG),
        onMove = { from, to ->
            localItems = localItems.toMutableList().apply { add(to.index, removeAt(from.index)) }
        },
        onDragStopped = {
            if (localItems.map { it.nodeId } != items.map { it.nodeId }) {
                onReorder(localItems.map { it.nodeId })
            }
        },
    ) { item ->
        PinnedItemEditRow(
            item = item,
            onUnpin = { onUnpin(item.nodeId) },
            onMoveUp = { moveBy(item.nodeId, -1) },
            onMoveDown = { moveBy(item.nodeId, 1) },
        )
    }
}

@Composable
private fun PinnedItemEditRow(
    item: PinnedItemsListItem,
    onUnpin: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = item.title()
    val moveUpLabel = stringResource(sharedR.string.home_pinned_move_up_action)
    val moveDownLabel = stringResource(sharedR.string.home_pinned_move_down_action)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                customActions = listOf(
                    CustomAccessibilityAction(moveUpLabel) { onMoveUp(); true },
                    CustomAccessibilityAction(moveDownLabel) { onMoveDown(); true },
                )
            }
            .testTag(PINNED_ITEMS_EDIT_ITEM_TEST_TAG)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MegaIcon(
            imageVector = IconPack.Small.Thin.Outline.QueueLine,
            tint = IconColor.Secondary,
            contentDescription = stringResource(
                sharedR.string.home_pinned_reorder_item_description,
                name,
            ),
            // Its own node, so the row reads the name once and the handle reads "Reorder <name>".
            modifier = Modifier
                .size(24.dp)
                .semantics(mergeDescendants = true) {}
                .testTag(PINNED_ITEMS_DRAG_HANDLE_TEST_TAG),
        )
        NodeThumbnailView(
            modifier = Modifier
                .size(32.dp)
                .alpha(if (item.isAccessible) 1f else DISABLED_ALPHA),
            layoutType = ThumbnailLayoutType.List,
            data = item.thumbnailData(),
            defaultImage = item.iconRes,
            contentDescription = null,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(if (item.isAccessible) 1f else DISABLED_ALPHA),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MegaText(
                text = name,
                overflow = TextOverflow.MiddleEllipsis,
                maxLines = 1,
                style = AppTheme.typography.bodyLarge,
            )
            item.subtitle()?.let { subtitle ->
                MegaText(
                    text = subtitle,
                    textColor = TextColor.Secondary,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    style = AppTheme.typography.bodySmall,
                )
            }
        }
        IconButton(
            onClick = onUnpin,
            modifier = Modifier.testTag(PINNED_ITEMS_UNPIN_TEST_TAG),
        ) {
            MegaIcon(
                imageVector = IconPack.Medium.Thin.Outline.PinOff,
                tint = IconColor.Secondary,
                contentDescription = stringResource(
                    sharedR.string.home_pinned_unpin_item_description,
                    name,
                ),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * The "Add pin" extended FAB. Built here because the core-ui library has no extended FAB yet;
 * it copies the colours and the corner radius of the library's icon-only FAB.
 */
@Composable
private fun AddPinFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier.testTag(PINNED_ITEMS_ADD_PIN_TEST_TAG),
        shape = RoundedCornerShape(16.dp),
        containerColor = DSTokens.colors.button.primary,
        contentColor = DSTokens.colors.icon.inverseAccent,
    ) {
        MegaIcon(
            imageVector = IconPack.Medium.Thin.Outline.Pin,
            tint = IconColor.InverseAccent,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        MegaText(
            text = stringResource(sharedR.string.home_pinned_add_pin),
            textColor = TextColor.InverseAccent,
            style = AppTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun PinnedItemRow(
    item: PinnedItemsListItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GenericListItem(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (item.isAccessible) 1f else DISABLED_ALPHA)
            .testTag(PINNED_ITEMS_LIST_ITEM_TEST_TAG),
        leadingElement = {
            NodeThumbnailView(
                modifier = Modifier.size(32.dp),
                layoutType = ThumbnailLayoutType.List,
                data = item.thumbnailData(),
                defaultImage = item.iconRes,
                contentDescription = null,
            )
        },
        title = {
            MegaText(
                text = item.title(),
                overflow = TextOverflow.MiddleEllipsis,
                maxLines = 1,
                style = AppTheme.typography.bodyLarge,
            )
        },
        subtitle = {
            item.subtitle()?.let { subtitle ->
                MegaText(
                    text = subtitle,
                    textColor = TextColor.Secondary,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 1,
                    style = AppTheme.typography.bodySmall,
                )
            }
        },
        onClickListener = onClick,
    )
}

@Composable
private fun PinnedItemsListItem.title(): String =
    node?.name ?: stringResource(sharedR.string.home_pinned_unavailable_item_title)

@Composable
private fun PinnedItemsListItem.subtitle(): String? = location?.text

/**
 * The pen icon in the top bar that opens Edit mode.
 */
private data object EditPinnedItemsMenuAction : MenuActionWithIcon {
    @Composable
    override fun getIconPainter() = rememberVectorPainter(IconPack.Medium.Thin.Outline.Edit)

    @Composable
    override fun getDescription() = stringResource(sharedR.string.home_pinned_edit_title)

    override val testTag: String
        get() = PINNED_ITEMS_EDIT_ACTION_TEST_TAG
}

// Folders have no thumbnail, so only files ask the SDK for one.
private fun PinnedItemsListItem.thumbnailData() =
    if (node is TypedFileNode) ThumbnailRequest(nodeId) else null

private const val DISABLED_ALPHA = 0.38f
private const val LOADING_PLACEHOLDER_COUNT = 6
private const val NO_NODE = -1L

internal const val PINNED_ITEMS_LIST_ITEM_TEST_TAG = "pinned_items:list_item"
internal const val PINNED_ITEMS_EMPTY_TEST_TAG = "pinned_items:empty"
internal const val PINNED_ITEMS_ADD_PIN_TEST_TAG = "pinned_items:add_pin"
internal const val PINNED_ITEMS_EDIT_ACTION_TEST_TAG = "pinned_items:edit_action"
internal const val PINNED_ITEMS_EDIT_LIST_TEST_TAG = "pinned_items:edit_list"
internal const val PINNED_ITEMS_EDIT_ITEM_TEST_TAG = "pinned_items:edit_item"
internal const val PINNED_ITEMS_DRAG_HANDLE_TEST_TAG = "pinned_items:drag_handle"
internal const val PINNED_ITEMS_UNPIN_TEST_TAG = "pinned_items:unpin"

@CombinedThemePreviews
@Composable
private fun PinnedItemsScreenPreview() {
    AndroidThemeForPreviews {
        PinnedItemsScreen(
            uiState = PinnedItemsListUiState(
                items = listOf(
                    PinnedItemsListItem(
                        nodeId = NodeId(1L),
                        node = previewTypedFolderNode(id = 1L, name = "Clients"),
                        iconRes = IconPackR.drawable.ic_folder_medium_solid,
                        location = LocalizedText.StringRes(sharedR.string.general_section_cloud_drive),
                    ),
                    PinnedItemsListItem(
                        nodeId = NodeId(2L),
                        node = previewTypedFolderNode(id = 2L, name = "Billing Invoices"),
                        iconRes = IconPackR.drawable.ic_folder_medium_solid,
                        location = LocalizedText.StringRes(sharedR.string.general_title_incoming_shares),
                    ),
                    PinnedItemsListItem(
                        nodeId = NodeId(3L),
                        node = null,
                        iconRes = IconPackR.drawable.ic_generic_medium_solid,
                        location = null,
                    ),
                ),
                pinnedNodeIds = listOf(NodeId(1L), NodeId(2L), NodeId(3L)),
                isLoading = false,
            ),
            onItemClicked = {},
            onAddPinClicked = {},
            onEnterEditMode = {},
            onExitEditMode = {},
            onReorder = {},
            onUnpin = {},
            onBack = {},
        )
    }
}
