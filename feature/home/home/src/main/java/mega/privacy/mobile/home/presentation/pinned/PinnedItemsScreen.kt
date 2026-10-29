package mega.privacy.mobile.home.presentation.pinned

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.list.GenericListItem
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.thumbnail.ThumbnailRequest
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.components.NodeThumbnailView
import mega.privacy.android.shared.nodes.components.ThumbnailLayoutType
import mega.privacy.android.shared.nodes.components.previewdata.previewTypedFolderNode
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.home.presentation.home.widget.viewedlinks.view.ViewedLinkListLoadingItem

/**
 * Lists every file and folder pinned to Home in the order the user arranged them, each with
 * the folder it is in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PinnedItemsScreen(
    uiState: PinnedItemsListUiState,
    onItemClicked: (PinnedItemsListItem) -> Unit,
    onBack: () -> Unit,
) {
    MegaScaffoldWithTopAppBarScrollBehavior(
        topBar = {
            MegaTopAppBar(
                title = stringResource(sharedR.string.home_widget_pinned_section_header),
                navigationType = AppBarNavigationType.Back(onBack),
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            if (uiState.isLoading) {
                items(count = LOADING_PLACEHOLDER_COUNT) { ViewedLinkListLoadingItem() }
            } else {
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
                isLoading = false,
            ),
            onItemClicked = {},
            onBack = {},
        )
    }
}
