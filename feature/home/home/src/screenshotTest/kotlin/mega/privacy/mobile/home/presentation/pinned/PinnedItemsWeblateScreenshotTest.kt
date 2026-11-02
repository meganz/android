package mega.privacy.mobile.home.presentation.pinned

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.components.button.InlineAnchoredButtonGroup
import mega.android.core.ui.model.Button
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateContentDescriptionScreenshot
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.icon.pack.R as IconPackR
import mega.privacy.android.shared.nodes.components.previewdata.previewTypedFolderNode
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Renders the pinned items strings that never settle on a static screen, so Weblate has a
 * screenshot for them: the snackbars after pinning, at the limit and after unpinning, the
 * picker's "Pin" button on its bottom action bar, and the Edit mode content descriptions.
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
                    onEnterEditMode = {},
                    onExitEditMode = {},
                    onReorder = {},
                    onUnpin = {},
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
                    onEnterEditMode = {},
                    onExitEditMode = {},
                    onReorder = {},
                    onUnpin = {},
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
                    onEnterEditMode = {},
                    onExitEditMode = {},
                    onReorder = {},
                    onUnpin = {},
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

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ItemUnpinnedSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = pluralStringResource(sharedR.plurals.home_pinned_items_unpinned, 1, 1),
                actionLabel = stringResource(sharedR.string.general_undo),
            ) {
                EditModeScreen()
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun UnpinButtonDescription() {
        AndroidThemeForPreviews {
            WeblateContentDescriptionScreenshot(
                description = stringResource(sharedR.string.home_pinned_unpin_item_description, "Folder 1"),
                tooltipAlignment = Alignment.TopEnd,
                tooltipOffset = DpOffset(x = (-16).dp, y = 124.dp),
            ) {
                EditModeScreen()
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ReorderHandleDescription() {
        AndroidThemeForPreviews {
            WeblateContentDescriptionScreenshot(
                description = stringResource(sharedR.string.home_pinned_reorder_item_description, "Folder 1"),
                tooltipAlignment = Alignment.TopStart,
                tooltipOffset = DpOffset(x = 8.dp, y = 124.dp),
            ) {
                EditModeScreen()
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MoveUpAction() {
        AndroidThemeForPreviews {
            WeblateContentDescriptionScreenshot(
                description = stringResource(sharedR.string.home_pinned_move_up_action),
                tooltipAlignment = Alignment.TopCenter,
                tooltipOffset = DpOffset(x = 0.dp, y = 182.dp),
            ) {
                EditModeScreen()
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun MoveDownAction() {
        AndroidThemeForPreviews {
            WeblateContentDescriptionScreenshot(
                description = stringResource(sharedR.string.home_pinned_move_down_action),
                tooltipAlignment = Alignment.TopCenter,
                tooltipOffset = DpOffset(x = 0.dp, y = 124.dp),
            ) {
                EditModeScreen()
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun UnavailableItemDialog() {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.fillMaxSize()) {
                PinnedItemsScreen(
                    uiState = state(itemCount = 2).let { state ->
                        state.copy(items = state.items.mapIndexed { index, item ->
                            if (index == 1) {
                                item.copy(
                                    node = null,
                                    iconRes = IconPackR.drawable.ic_generic_medium_solid,
                                    location = null,
                                )
                            } else {
                                item
                            }
                        })
                    },
                    onItemClicked = {},
                    onAddPinClicked = {},
                    onEnterEditMode = {},
                    onExitEditMode = {},
                    onReorder = {},
                    onUnpin = {},
                    onBack = {},
                )
                UnavailablePinnedItemDialog(onUnpin = {}, onDismiss = {})
            }
        }
    }

    @Composable
    private fun EditModeScreen() {
        PinnedItemsScreen(
            uiState = state(itemCount = 3).copy(isEditMode = true),
            onItemClicked = {},
            onAddPinClicked = {},
            onEnterEditMode = {},
            onExitEditMode = {},
            onReorder = {},
            onUnpin = {},
            onBack = {},
        )
    }

    private fun state(itemCount: Int) = PinnedItemsListUiState(
        items = (1..itemCount).map { index ->
            PinnedItemsListItem(
                nodeId = NodeId(index.toLong()),
                node = previewTypedFolderNode(id = index.toLong(), name = "Folder $index"),
                iconRes = IconPackR.drawable.ic_folder_medium_solid,
                location = LocalizedText.StringRes(sharedR.string.general_section_cloud_drive),
            )
        },
        pinnedNodeIds = (1..itemCount).map { NodeId(it.toLong()) },
        isLoading = false,
    )
}
