package mega.privacy.android.app.presentation.versions.view

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.menu.MenuAction
import mega.android.core.ui.model.menu.MenuActionWithoutIcon
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.app.R
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveMenuAction
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Top app bar of the file versions screen in selection mode. The layout is the same as the
 * legacy action mode: the back button exits the selection mode, the title is the number of
 * selected files, Download, Revert and Remove are icon actions, and "Select all" and
 * "Clear selection" are in the overflow menu.
 *
 * @param selectedCount Number of selected versions
 * @param showDownload True to show the download action. Only one version can be downloaded.
 * @param showRevert True to show the revert action
 * @param showDelete True to show the remove action
 * @param showSelectAll True to show the "Select all" action in the overflow menu
 * @param showClearSelection True to show the "Clear selection" action in the overflow menu
 * @param onExitSelectionClicked Called when the back button is clicked
 * @param onDownloadClicked Called when the download action is clicked
 * @param onRevertClicked Called when the revert action is clicked
 * @param onDeleteClicked Called when the remove action is clicked
 * @param onSelectAllClicked Called when the "Select all" action is clicked
 * @param onClearSelectionClicked Called when the "Clear selection" action is clicked
 * @param modifier [Modifier]
 */
@Composable
fun VersionsSelectionTopBar(
    selectedCount: Int,
    showDownload: Boolean,
    showRevert: Boolean,
    showDelete: Boolean,
    showSelectAll: Boolean,
    showClearSelection: Boolean,
    onExitSelectionClicked: () -> Unit,
    onDownloadClicked: () -> Unit,
    onRevertClicked: () -> Unit,
    onDeleteClicked: () -> Unit,
    onSelectAllClicked: () -> Unit,
    onClearSelectionClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val download = remember { DownloadMenuAction() }
    val remove = remember { RemoveMenuAction() }
    MegaTopAppBar(
        modifier = modifier,
        title = "$selectedCount ${
            pluralStringResource(R.plurals.general_num_files, selectedCount)
        }",
        navigationType = AppBarNavigationType.Back(onExitSelectionClicked),
        actions = buildList {
            if (showDownload) add(download)
            if (showRevert) add(RevertVersionMenuAction)
            if (showDelete) add(remove)
            if (showSelectAll) add(VersionsSelectionMenuAction.SelectAll)
            if (showClearSelection) add(VersionsSelectionMenuAction.ClearSelection)
        },
        onActionPressed = { action ->
            when (action) {
                download -> onDownloadClicked()
                RevertVersionMenuAction -> onRevertClicked()
                remove -> onDeleteClicked()
                VersionsSelectionMenuAction.SelectAll -> onSelectAllClicked()
                VersionsSelectionMenuAction.ClearSelection -> onClearSelectionClicked()
                else -> Unit
            }
        },
    )
}

/**
 * Overflow actions of [VersionsSelectionTopBar]
 */
internal sealed interface VersionsSelectionMenuAction : MenuAction {

    /**
     * Selects every previous version of the file
     */
    data object SelectAll : MenuActionWithoutIcon(
        descriptionRes = sharedR.string.action_select_all,
        testTag = VERSIONS_SELECTION_TOP_BAR_SELECT_ALL_TAG,
    ), VersionsSelectionMenuAction {
        override val orderInCategory = 300
    }

    /**
     * Clears the selection
     */
    data object ClearSelection : MenuActionWithoutIcon(
        descriptionRes = sharedR.string.action_unselect_all,
        testTag = VERSIONS_SELECTION_TOP_BAR_CLEAR_SELECTION_TAG,
    ), VersionsSelectionMenuAction {
        override val orderInCategory = 310
    }
}

@CombinedThemePreviews
@Composable
private fun VersionsSelectionTopBarPreview() {
    AndroidThemeForPreviews {
        VersionsSelectionTopBar(
            selectedCount = 1,
            showDownload = true,
            showRevert = true,
            showDelete = true,
            showSelectAll = true,
            showClearSelection = true,
            onExitSelectionClicked = {},
            onDownloadClicked = {},
            onRevertClicked = {},
            onDeleteClicked = {},
            onSelectAllClicked = {},
            onClearSelectionClicked = {},
        )
    }
}

internal const val VERSIONS_SELECTION_TOP_BAR_SELECT_ALL_TAG = "versions_selection_top_bar:select_all"
internal const val VERSIONS_SELECTION_TOP_BAR_CLEAR_SELECTION_TAG =
    "versions_selection_top_bar:clear_selection"
