package mega.privacy.android.feature.cloudexplorer.presentation.sharetomega

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot

/**
 * The snackbar names the destination folder when its name could be read, and MEGA otherwise.
 */
class UploadStartedMessageScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun UploadStartedToFolder() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = LocalResources.current.uploadStartedMessage(
                    count = 3,
                    destinationName = "Holiday photos",
                ),
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun UploadStartedToMega() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = LocalResources.current.uploadStartedMessage(
                    count = 1,
                    destinationName = null,
                ),
            )
        }
    }
}
