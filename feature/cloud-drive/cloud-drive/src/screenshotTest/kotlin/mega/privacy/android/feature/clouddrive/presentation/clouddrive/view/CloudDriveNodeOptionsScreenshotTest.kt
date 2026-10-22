package mega.privacy.android.feature.clouddrive.presentation.clouddrive.view

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.nodecomponents.list.NodeActionListTile
import mega.privacy.android.core.nodecomponents.menu.menuaction.CopyMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.GetLinkMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.InfoMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.MoveMenuAction
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Goldens for the node options of a Cloud Drive file when Offline Mode Phase 1 is enabled.
 *
 * The offline row receives `node_menu_action_copy_to_offline` as fixed text because a static
 * render does not run the `produceState` coroutine in `AvailableOfflineMenuAction.getDescription`,
 * so that row would show `node_menu_action_make_available_offline`.
 */
class CloudDriveNodeOptionsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CloudDriveNodeOptionsWithOfflineModePhase1() {
        AndroidThemeForPreviews {
            Column {
                NodeActionListTile(menuAction = InfoMenuAction())
                NodeActionListTile(menuAction = DownloadMenuAction())
                NodeActionListTile(
                    text = stringResource(sharedR.string.node_menu_action_copy_to_offline),
                    icon = rememberVectorPainter(IconPack.Medium.Thin.Outline.CloudDownload),
                )
                NodeActionListTile(menuAction = GetLinkMenuAction())
                NodeActionListTile(menuAction = MoveMenuAction())
                NodeActionListTile(menuAction = CopyMenuAction())
            }
        }
    }
}
