package mega.privacy.android.feature.myaccount.presentation.settings

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot of [ChangePasswordSettingsRow].
 */
class ChangePasswordSettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordSettingsRowDefault() {
        AndroidThemeForPreviews {
            ChangePasswordSettingsRow(onClick = {})
        }
    }
}
