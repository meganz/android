package mega.privacy.android.feature.zipbrowser.menu

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.nodecomponents.list.NodeActionListTile
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction

/**
 * The options of an entry inside a zip file, rendered with the tile the options sheet uses. Copy
 * to MEGA is Save to MEGA under another label, so the label is what this golden checks.
 */
class ZipBrowserMenuOptionsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserEntryOptions() {
        AndroidThemeForPreviews {
            Column {
                NodeActionListTile(menuAction = DownloadMenuAction())
                NodeActionListTile(menuAction = CopyToMegaMenuAction())
            }
        }
    }
}
