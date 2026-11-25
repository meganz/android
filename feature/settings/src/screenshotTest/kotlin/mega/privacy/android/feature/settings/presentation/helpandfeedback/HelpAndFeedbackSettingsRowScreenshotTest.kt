package mega.privacy.android.feature.settings.presentation.helpandfeedback

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class HelpAndFeedbackSettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun HelpAndFeedbackSettingsRowDefault() {
        AndroidThemeForPreviews {
            HelpAndFeedbackSettingsRow(onClick = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun HelpCentreSettingsRowDefault() {
        AndroidThemeForPreviews {
            HelpCentreSettingsRow(onClick = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RateUsSettingsRowDefault() {
        AndroidThemeForPreviews {
            RateUsSettingsRow(onClick = {})
        }
    }
}
