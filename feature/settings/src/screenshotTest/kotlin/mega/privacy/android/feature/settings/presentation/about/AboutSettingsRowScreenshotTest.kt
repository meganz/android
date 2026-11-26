package mega.privacy.android.feature.settings.presentation.about

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class AboutSettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun AboutSettingsRowDefault() {
        AndroidThemeForPreviews {
            AboutSettingsRow(onClick = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PrivacyPolicySettingsRowDefault() {
        AndroidThemeForPreviews {
            PrivacyPolicySettingsRow(onClick = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CookiePolicySettingsRowDefault() {
        AndroidThemeForPreviews {
            CookiePolicySettingsRow(onClick = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TermsOfServiceSettingsRowDefault() {
        AndroidThemeForPreviews {
            TermsOfServiceSettingsRow(onClick = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SourceCodeSettingsRowDefault() {
        AndroidThemeForPreviews {
            SourceCodeSettingsRow(onClick = {})
        }
    }
}
