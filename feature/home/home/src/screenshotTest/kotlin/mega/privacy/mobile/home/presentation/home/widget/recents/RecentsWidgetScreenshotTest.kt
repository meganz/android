package mega.privacy.mobile.home.presentation.home.widget.recents

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.mobile.home.presentation.recents.model.RecentsUiState

/**
 * Screenshot test for the Recents Home widget: the shared header with the options button and
 * the shared empty view with the "Upload" action.
 */
class RecentsWidgetScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RecentsEmpty() {
        AndroidThemeForPreviews {
            RecentsView(
                uiState = RecentsUiState(
                    recentActionItems = emptyList(),
                    isNodesLoading = false,
                    isHiddenNodeSettingsLoading = false,
                ),
                onFileClicked = { _, _ -> },
                onMenuClicked = { _, _ -> },
                onWidgetOptionsClicked = {},
                onShowRecentActivity = {},
                onUploadClicked = {},
                onViewAllClicked = {},
            )
        }
    }
}
