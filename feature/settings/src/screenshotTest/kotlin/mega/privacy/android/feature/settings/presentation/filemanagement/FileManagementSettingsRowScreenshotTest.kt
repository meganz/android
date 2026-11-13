package mega.privacy.android.feature.settings.presentation.filemanagement

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class FileManagementSettingsRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FileManagementSettingsRowDefault() {
        AndroidThemeForPreviews {
            FileManagementSettingsRow(onClick = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SortingAndViewModeSettingsRowDefault() {
        AndroidThemeForPreviews {
            SortingAndViewModeSettingsRow(onClick = {})
        }
    }
}
