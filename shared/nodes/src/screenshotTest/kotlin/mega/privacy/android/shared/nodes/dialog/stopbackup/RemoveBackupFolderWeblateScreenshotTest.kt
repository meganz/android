package mega.privacy.android.shared.nodes.dialog.stopbackup

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Renders the result snackbars of the Remove backup folder dialog, so that Weblate has a
 * screenshot for each message. The snackbar shows after the dialog closes.
 */
class RemoveBackupFolderWeblateScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BackupFolderMovedSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(
                    sharedR.string.sync_snackbar_message_backup_folder_moved,
                    stringResource(sharedR.string.general_section_cloud_drive),
                ),
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun BackupFolderDeletedSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(
                    sharedR.string.sync_snackbar_message_backup_folder_deleted,
                ),
            )
        }
    }
}
