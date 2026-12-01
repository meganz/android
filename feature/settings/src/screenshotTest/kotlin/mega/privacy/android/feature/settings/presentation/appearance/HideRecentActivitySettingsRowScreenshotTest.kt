package mega.privacy.android.feature.settings.presentation.appearance

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.appearance.model.HideRecentActivitySettingsUiState

class HideRecentActivitySettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun HideRecentActivitySettingsRowOn() {
        AndroidThemeForPreviews {
            HideRecentActivitySettingsRow(
                uiState = HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = true),
                onCheckedChange = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun HideRecentActivitySettingsRowOff() {
        AndroidThemeForPreviews {
            HideRecentActivitySettingsRow(
                uiState = HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = false),
                onCheckedChange = {},
            )
        }
    }
}
