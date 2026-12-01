package mega.privacy.android.core.nodecomponents.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.core.nodecomponents.menu.menuaction.PauseBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.PauseSyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveBackupFolderMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ResumeBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ResumeSyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopSyncMenuAction

/**
 * The node options of a sync or backup root. A sync root shows Pause sync or Resume sync, and
 * Stop sync; a backup root shows Pause backup or Resume backup, and Stop backup. This golden
 * shows the six tiles together.
 */
class SyncControlMenuActionsScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun SyncControlMenuActions() {
        AndroidThemeForPreviews {
            Column(modifier = Modifier.background(DSTokens.colors.background.pageBackground)) {
                NodeActionListTile(menuAction = PauseSyncMenuAction())
                NodeActionListTile(menuAction = ResumeSyncMenuAction())
                NodeActionListTile(menuAction = StopSyncMenuAction())
                NodeActionListTile(menuAction = PauseBackupMenuAction())
                NodeActionListTile(menuAction = ResumeBackupMenuAction())
                NodeActionListTile(menuAction = StopBackupMenuAction())
            }
        }
    }

    /**
     * The option of a folder in Backups that no backup uses any more.
     */
    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun RemoveBackupFolderMenuActionTile() {
        AndroidThemeForPreviews {
            Column(modifier = Modifier.background(DSTokens.colors.background.pageBackground)) {
                NodeActionListTile(menuAction = RemoveBackupFolderMenuAction())
            }
        }
    }
}
