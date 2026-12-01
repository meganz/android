package mega.privacy.android.shared.nodes.dialog.stopbackup

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.shared.nodes.dialog.stopsync.StopSyncConfirmDialog

/**
 * Both confirmation dialogs that stop a sync or a backup. The Stop backup dialog has the tallest
 * layout (a title, three body paragraphs, two stacked options and Cancel), so it is also tested
 * in landscape, where it can clip.
 */
class StopConfirmationDialogsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun StopBackupConfirmation() {
        AndroidThemeForPreviews {
            StopBackupConfirmationDialogBody(
                onMoveClicked = {},
                onDeleteClicked = {},
                onDismiss = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePhoneLandscapePreviews
    @Composable
    fun StopBackupConfirmationLandscape() {
        AndroidThemeForPreviews {
            StopBackupConfirmationDialogBody(
                onMoveClicked = {},
                onDeleteClicked = {},
                onDismiss = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun DeconfiguredBackupFolderConfirmation() {
        AndroidThemeForPreviews {
            StopBackupConfirmationDialogBody(
                onMoveClicked = {},
                onDeleteClicked = {},
                onDismiss = {},
                isDeconfigured = true,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun StopSyncConfirmation() {
        AndroidThemeForPreviews {
            StopSyncConfirmDialog(
                onConfirm = {},
                onDismiss = {},
            )
        }
    }
}

/**
 * Light and dark previews on a landscape phone. This annotation is defined here because core-ui
 * has no phone landscape variant of [CombinedThemePreviews].
 */
@Preview(
    showBackground = true,
    locale = "en",
    backgroundColor = 0xFF151616,
    name = "1-Dark theme",
    group = "themes",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    device = "spec:width=800dp,height=360dp",
)
@Preview(
    showBackground = true,
    locale = "en",
    name = "2-Light theme",
    group = "themes",
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    device = "spec:width=800dp,height=360dp",
)
private annotation class CombinedThemePhoneLandscapePreviews
