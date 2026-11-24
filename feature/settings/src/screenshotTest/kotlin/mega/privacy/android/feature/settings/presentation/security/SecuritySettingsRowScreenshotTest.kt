package mega.privacy.android.feature.settings.presentation.security

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class SecuritySettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SecuritySettingsRowDefault() {
        AndroidThemeForPreviews {
            SecuritySettingsRow(onClick = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CookieSettingsRowDefault() {
        AndroidThemeForPreviews {
            CookieSettingsRow(onClick = {})
        }
    }
}
