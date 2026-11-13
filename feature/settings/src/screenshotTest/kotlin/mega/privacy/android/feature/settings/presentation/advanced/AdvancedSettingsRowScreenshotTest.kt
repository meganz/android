package mega.privacy.android.feature.settings.presentation.advanced

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class AdvancedSettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun AdvancedSettingsRowDefault() {
        AndroidThemeForPreviews {
            AdvancedSettingsRow(onClick = {})
        }
    }
}
