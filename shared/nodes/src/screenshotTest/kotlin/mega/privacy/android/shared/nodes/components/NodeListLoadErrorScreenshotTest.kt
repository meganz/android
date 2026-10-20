package mega.privacy.android.shared.nodes.components

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class NodeListLoadErrorScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun NodeListLoadError() {
        AndroidThemeForPreviews {
            NodeListLoadError(onRetry = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun NodeListLoadMoreError() {
        AndroidThemeForPreviews {
            NodeListLoadMoreError(onRetry = {})
        }
    }
}
