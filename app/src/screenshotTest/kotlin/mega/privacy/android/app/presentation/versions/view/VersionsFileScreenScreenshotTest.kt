package mega.privacy.android.app.presentation.versions.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screen-level baselines of the versions screen
 */
class VersionsFileScreenScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun VersionsFileScreenDefault() {
        ScreenWithState(VersionsFileScreenPreviewState.Default)
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun VersionsFileScreenSelection() {
        ScreenWithState(VersionsFileScreenPreviewState.Selection)
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun VersionsFileScreenLoading() {
        ScreenWithState(VersionsFileScreenPreviewState.Loading)
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun VersionsFileScreenEmpty() {
        ScreenWithState(VersionsFileScreenPreviewState.Empty)
    }

    @Composable
    private fun ScreenWithState(state: VersionsFileScreenPreviewState) {
        AndroidThemeForPreviews {
            VersionsFileScreenContentForPreview(uiState = previewVersionsFileUiState(state))
        }
    }
}
