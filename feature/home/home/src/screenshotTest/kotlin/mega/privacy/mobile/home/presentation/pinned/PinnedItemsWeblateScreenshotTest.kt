package mega.privacy.mobile.home.presentation.pinned

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.components.button.InlineAnchoredButtonGroup
import mega.android.core.ui.model.Button
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.components.previewdata.previewTypedFolderNode
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Renders the pinned items strings that never settle on a static screen, so Weblate has a
 * screenshot for them: the snackbars after pinning and at the limit, and the picker's "Pin"
 * button on its bottom action bar.
 */
class PinnedItemsWeblateScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ItemsPinnedSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = pluralStringResource(sharedR.plurals.home_pinned_items_pinned, 2, 2),
            ) {
                PinnedItemsScreen(
                    uiState = state(itemCount = 2),
                    onItemClicked = {},
                    onAddPinClicked = {},
                    onBack = {},
                )
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LimitReachedSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(
                    sharedR.string.home_pinned_limit_reached,
                    PinnedHomeItem.MAX_ITEMS,
                ),
            ) {
                PinnedItemsScreen(
                    uiState = state(itemCount = PinnedHomeItem.MAX_ITEMS),
                    onItemClicked = {},
                    onAddPinClicked = {},
                    onBack = {},
                )
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PickerPinButton() {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.fillMaxSize()) {
                PinnedItemsScreen(
                    uiState = state(itemCount = 2),
                    onItemClicked = {},
                    onAddPinClicked = {},
                    onBack = {},
                )
                InlineAnchoredButtonGroup(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    buttonGroup = listOf(
                        {
                            Button.SecondaryButtonM3(
                                text = stringResource(sharedR.string.general_dialog_cancel_button),
                                onClick = {},
                            )
                        },
                        {
                            Button.PrimaryButtonM3(
                                text = stringResource(sharedR.string.home_pinned_pin_button),
                                onClick = {},
                            )
                        },
                    ),
                )
            }
        }
    }

    private fun state(itemCount: Int) = PinnedItemsListUiState(
        items = (1..itemCount).map { index ->
            PinnedItemsListItem(
                nodeId = NodeId(index.toLong()),
                node = previewTypedFolderNode(id = index.toLong(), name = "Folder $index"),
                iconRes = IconPackR.drawable.ic_folder_medium_solid,
                location = LocalizedText.StringRes(sharedR.string.general_section_cloud_drive),
                isAccessible = true,
            )
        },
        pinnedNodeIds = (1..itemCount).map { NodeId(it.toLong()) },
        isLoading = false,
    )
}
