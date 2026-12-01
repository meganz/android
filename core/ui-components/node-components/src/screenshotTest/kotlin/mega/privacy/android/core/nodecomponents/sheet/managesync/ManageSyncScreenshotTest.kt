package mega.privacy.android.core.nodecomponents.sheet.managesync

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.core.nodecomponents.list.NodeActionListTile
import mega.privacy.android.core.nodecomponents.menu.menuaction.ManageSyncMenuAction

/**
 * "Manage" on the root of a sync. The sheet it opens has its golden in :shared:nodes.
 */
class ManageSyncScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ManageSyncMenuActionTile() {
        AndroidThemeForPreviews {
            Column(modifier = Modifier.background(DSTokens.colors.background.pageBackground)) {
                NodeActionListTile(menuAction = ManageSyncMenuAction())
            }
        }
    }
}
