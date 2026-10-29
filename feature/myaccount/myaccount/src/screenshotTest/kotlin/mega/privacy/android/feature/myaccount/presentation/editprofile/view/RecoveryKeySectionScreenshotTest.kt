package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot for [RecoveryKeySection].
 */
class RecoveryKeySectionScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RecoveryKeySectionDefault() {
        AndroidThemeForPreviews {
            RecoveryKeySection(onBackUpRecoveryKeyClick = {})
        }
    }
}
