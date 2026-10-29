package mega.privacy.mobile.home.presentation.pinned

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.components.previewdata.previewTypedFolderNode
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.mobile.home.presentation.home.widget.pinned.PinnedItemUiItem

/**
 * Screenshot tests for the pinned items screen: the list under Custom order with drag handles,
 * the list under Name order without them, the grid, and the loading skeleton.
 */
class PinnedItemsScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PinnedItemsListCustomOrder() {
        AndroidThemeForPreviews {
            PinnedItemsScreen(
                uiState = state(sortOption = NodeSortOption.Custom),
                onItemClicked = {},
                onSortOptionSelected = {},
                onChangeViewTypeClick = {},
                onBack = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PinnedItemsListByName() {
        AndroidThemeForPreviews {
            PinnedItemsScreen(
                uiState = state(sortOption = NodeSortOption.Name),
                onItemClicked = {},
                onSortOptionSelected = {},
                onChangeViewTypeClick = {},
                onBack = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PinnedItemsGrid() {
        AndroidThemeForPreviews {
            PinnedItemsScreen(
                uiState = state(sortOption = NodeSortOption.Custom, viewType = ViewType.GRID),
                onItemClicked = {},
                onSortOptionSelected = {},
                onChangeViewTypeClick = {},
                onBack = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PinnedItemsLoading() {
        AndroidThemeForPreviews {
            PinnedItemsScreen(
                uiState = PinnedItemsListUiState(isLoading = true),
                onItemClicked = {},
                onSortOptionSelected = {},
                onChangeViewTypeClick = {},
                onBack = {},
            )
        }
    }

    private fun state(sortOption: NodeSortOption, viewType: ViewType = ViewType.LIST) =
        PinnedItemsListUiState(
            items = listOf(
                item(1L, "Clients"),
                item(2L, "Billing Invoices"),
                item(3L, "Yūko Tsushima - Territory of light"),
                item(4L, "Expenses Archive", isAccessible = false),
            ),
            sortConfiguration = NodeSortConfiguration(sortOption, SortDirection.Ascending),
            currentViewType = viewType,
            isLoading = false,
        )

    private fun item(id: Long, name: String, isAccessible: Boolean = true) = PinnedItemUiItem(
        nodeId = NodeId(id),
        node = previewTypedFolderNode(id = id, name = name),
        iconRes = IconPackR.drawable.ic_folder_medium_solid,
        isAccessible = isAccessible,
    )
}
