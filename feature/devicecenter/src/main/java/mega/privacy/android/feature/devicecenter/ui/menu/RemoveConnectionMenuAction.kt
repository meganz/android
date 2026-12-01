package mega.privacy.android.feature.devicecenter.ui.menu

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR
import javax.inject.Inject

/**
 * Removes the Backup Centre record of a folder of another device. The folder itself is not changed.
 */
class RemoveConnectionMenuAction @Inject constructor() : MenuActionWithIcon {

    @Composable
    override fun getDescription() =
        stringResource(id = sharedR.string.device_center_bottom_sheet_item_remove_connection)

    @Composable
    override fun getIconPainter() = rememberVectorPainter(IconPack.Medium.Thin.Outline.Trash)

    override val orderInCategory = 267

    override val testTag: String = "menu_action:remove_connection"
}
