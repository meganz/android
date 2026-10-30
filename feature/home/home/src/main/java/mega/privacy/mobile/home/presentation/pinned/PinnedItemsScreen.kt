package mega.privacy.mobile.home.presentation.pinned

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.GenericListItem
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.text.SpannableText
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.android.core.ui.tokens.theme.DSTokens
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
import mega.privacy.mobile.home.presentation.home.widget.viewedlinks.view.ViewedLinkListLoadingItem

/**
 * Lists every file and folder pinned to Home in the order the user arranged them, each with
 * the folder it is in. "Add pin" opens the picker, or tells the user the limit is reached.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PinnedItemsScreen(
    uiState: PinnedItemsListUiState,
    onItemClicked: (PinnedItemsListItem) -> Unit,
    onAddPinClicked: () -> Unit,
    onBack: () -> Unit,
) {
    MegaScaffoldWithTopAppBarScrollBehavior(
        topBar = {
            MegaTopAppBar(
                title = stringResource(sharedR.string.home_widget_pinned_section_header),
                navigationType = AppBarNavigationType.Back(onBack),
            )
        },
        floatingActionButton = {
            if (!uiState.isLoading) {
                AddPinFab(onClick = onAddPinClicked)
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

            else -> LazyColumn(modifier = modifier) {
                items(items = uiState.items, key = { it.nodeId.longValue }) { item ->
                    PinnedItemRow(
                        item = item,
                        onClick = { onItemClicked(item) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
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
                text = item.node.name,
                overflow = TextOverflow.MiddleEllipsis,
                maxLines = 1,
                style = AppTheme.typography.bodyLarge,
            )
        },
        subtitle = {
            MegaText(
                text = item.location.text,
                textColor = TextColor.Secondary,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                style = AppTheme.typography.bodySmall,
            )
        },
        onClickListener = { if (item.isAccessible) onClick() },
    )
}

// Folders have no thumbnail, so only files ask the SDK for one.
private fun PinnedItemsListItem.thumbnailData() =
    if (node is TypedFileNode) ThumbnailRequest(nodeId) else null

private const val DISABLED_ALPHA = 0.38f
private const val LOADING_PLACEHOLDER_COUNT = 6

internal const val PINNED_ITEMS_LIST_ITEM_TEST_TAG = "pinned_items:list_item"
internal const val PINNED_ITEMS_EMPTY_TEST_TAG = "pinned_items:empty"
internal const val PINNED_ITEMS_ADD_PIN_TEST_TAG = "pinned_items:add_pin"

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
                        isAccessible = true,
                    ),
                    PinnedItemsListItem(
                        nodeId = NodeId(2L),
                        node = previewTypedFolderNode(id = 2L, name = "Billing Invoices"),
                        iconRes = IconPackR.drawable.ic_folder_medium_solid,
                        location = LocalizedText.StringRes(sharedR.string.general_title_incoming_shares),
                        isAccessible = true,
                    ),
                ),
                pinnedNodeIds = listOf(NodeId(1L), NodeId(2L)),
                isLoading = false,
            ),
            onItemClicked = {},
            onAddPinClicked = {},
            onBack = {},
        )
    }
}
