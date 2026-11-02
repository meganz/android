package mega.privacy.mobile.home.presentation.home.widget.pinned

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.components.previewdata.previewTypedFolderNode

/**
 * Screenshot tests for the Pinned items Home widget: the empty state, a short list, and the list
 * capped at four rows with an unavailable row.
 */
class PinnedItemsWidgetScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PinnedItemsEmpty() {
        AndroidThemeForPreviews {
            PinnedItemsView(
                uiState = PinnedItemsUiState(items = emptyList(), isLoading = false),
                onChooseItemsClicked = {},
                onViewAllClicked = {},
                onItemClicked = {},
                onUnavailableItemClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PinnedItemsTwoItems() {
        AndroidThemeForPreviews {
            PinnedItemsView(
                uiState = PinnedItemsUiState(
                    items = listOf(item(1L, "Clients"), item(2L, "Billing Invoices")),
                    isLoading = false,
                ),
                onChooseItemsClicked = {},
                onViewAllClicked = {},
                onItemClicked = {},
                onUnavailableItemClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PinnedItemsMoreThanFour() {
        AndroidThemeForPreviews {
            PinnedItemsView(
                uiState = PinnedItemsUiState(
                    items = listOf(
                        item(1L, "Clients"),
                        item(2L, "Billing Invoices"),
                        PinnedItemUiItem(
                            nodeId = NodeId(3L),
                            node = null,
                            iconRes = IconPackR.drawable.ic_generic_medium_solid,
                        ),
                        item(4L, "Yūko Tsushima - Territory of light"),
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

    private fun item(id: Long, name: String) = PinnedItemUiItem(
        nodeId = NodeId(id),
        node = previewTypedFolderNode(id = id, name = name),
        iconRes = IconPackR.drawable.ic_folder_medium_solid,
    )
}
