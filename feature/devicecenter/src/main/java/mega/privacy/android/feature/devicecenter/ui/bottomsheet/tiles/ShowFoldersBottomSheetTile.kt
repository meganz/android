package mega.privacy.android.feature.devicecenter.ui.bottomsheet.tiles

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.original.core.ui.controls.dividers.DividerType
import mega.privacy.android.shared.original.core.ui.controls.lists.MenuActionListTile
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.resources.R as sharedR

/**
 * A [Composable] Bottom Sheet Tile that displays "Show folders"
 *
 * @param onActionClicked Lambda that is executed when the Tile is selected
 * @param dividerType type for the divider at the bottom. Hidden if NULL
 */
@Composable
internal fun ShowFoldersBottomSheetTile(
    onActionClicked: () -> Unit,
    dividerType: DividerType? = DividerType.BigStartPadding,
) {
    MenuActionListTile(
        modifier = Modifier.testTag(BOTTOM_SHEET_TILE_SHOW_FOLDERS),
        text = stringResource(sharedR.string.device_center_bottom_sheet_item_show_folders),
        icon = rememberVectorPainter(IconPack.Medium.Thin.Outline.Folder),
        dividerType = dividerType,
        onActionClicked = onActionClicked,
    )
}

/**
 * A Preview Composable that displays the Show Folders Tile
 */
@CombinedThemePreviews
@Composable
private fun PreviewShowFoldersBottomSheetTile() {
    OriginalTheme(isDark = isSystemInDarkTheme()) {
        ShowFoldersBottomSheetTile(onActionClicked = {})
    }
}

/**
 * Test Tag for the Show Folders Bottom Sheet Tile
 */
internal const val BOTTOM_SHEET_TILE_SHOW_FOLDERS =
    "show_folders_bottom_sheet_tile:menu_action_list_tile_show_folders"
