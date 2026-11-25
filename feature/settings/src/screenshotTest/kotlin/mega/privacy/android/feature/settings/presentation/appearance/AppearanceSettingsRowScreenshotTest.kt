package mega.privacy.android.feature.settings.presentation.appearance

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class AppearanceSettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun AppearanceSettingsRowDefault() {
        AndroidThemeForPreviews {
            AppearanceSettingsRow(onClick = {})
        }
    }
}
