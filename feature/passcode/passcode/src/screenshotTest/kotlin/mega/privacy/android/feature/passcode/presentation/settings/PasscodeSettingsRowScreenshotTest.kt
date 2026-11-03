package mega.privacy.android.feature.passcode.presentation.settings

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class PasscodeSettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PasscodeSettingsRowDefault() {
        AndroidThemeForPreviews {
            PasscodeSettingsRow(onClick = {})
        }
    }
}
