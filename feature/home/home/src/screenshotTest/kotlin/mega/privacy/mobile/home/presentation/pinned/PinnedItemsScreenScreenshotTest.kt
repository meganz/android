package mega.privacy.mobile.home.presentation.pinned

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.components.previewdata.previewTypedFolderNode
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Screenshot tests for the pinned items screen: the list with an inaccessible row and the
 * "Add pin" FAB, Edit mode, the empty state, and the loading skeleton.
 */
class PinnedItemsScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PinnedItemsList() {
        AndroidThemeForPreviews {
            PinnedItemsScreen(
                uiState = PinnedItemsListUiState(
                    items = listOf(
                        item(1L, "Clients", LocalizedText.StringRes(sharedR.string.general_section_cloud_drive)),
                        item(2L, "Billing Invoices", LocalizedText.StringRes(sharedR.string.general_title_incoming_shares)),
                        item(3L, "Yūko Tsushima - Territory of light", LocalizedText.Literal("Books")),
                        item(4L, "Expenses Archive", LocalizedText.Literal("Documents"), isAccessible = false),
                    ),
                    pinnedNodeIds = (1L..4L).map { NodeId(it) },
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

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PinnedItemsEditMode() {
        AndroidThemeForPreviews {
            PinnedItemsScreen(
                uiState = PinnedItemsListUiState(
                    items = listOf(
                        item(1L, "Clients", LocalizedText.StringRes(sharedR.string.general_section_cloud_drive)),
                        item(2L, "Billing Invoices", LocalizedText.StringRes(sharedR.string.general_title_incoming_shares)),
                        item(3L, "Yūko Tsushima - Territory of light", LocalizedText.Literal("Books")),
                    ),
                    pinnedNodeIds = (1L..3L).map { NodeId(it) },
                    isLoading = false,
                    isEditMode = true,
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

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PinnedItemsEmpty() {
        AndroidThemeForPreviews {
            PinnedItemsScreen(
                uiState = PinnedItemsListUiState(isLoading = false),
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

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PinnedItemsLoading() {
        AndroidThemeForPreviews {
            PinnedItemsScreen(
                uiState = PinnedItemsListUiState(isLoading = true),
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

    private fun item(
        id: Long,
        name: String,
        location: LocalizedText,
        isAccessible: Boolean = true,
    ) = PinnedItemsListItem(
        nodeId = NodeId(id),
        node = previewTypedFolderNode(id = id, name = name),
        iconRes = IconPackR.drawable.ic_folder_medium_solid,
        location = location,
        isAccessible = isAccessible,
    )
}
