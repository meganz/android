package mega.privacy.android.feature.sync.ui.settings

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class SyncSettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncSettingsRowDefault() {
        AndroidThemeForPreviews {
            SyncSettingsRow(onClick = {})
        }
    }
}
