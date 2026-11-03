package mega.privacy.android.app.presentation.settings.camerauploads

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class CameraUploadsSettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CameraUploadsSettingsRowDefault() {
        AndroidThemeForPreviews {
            CameraUploadsSettingsRow(onClick = {})
        }
    }
}
