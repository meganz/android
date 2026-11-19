package mega.privacy.mobile.home.presentation.recents

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.mobile.home.presentation.recents.model.RecentsUiState

class RecentsScreenContentScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun OfflineEmpty() {
        AndroidThemeForPreviews {
            RecentsScreenContent(
                uiState = RecentsUiState(
                    recentActionItems = emptyList(),
                    isNodesLoading = false,
                    isHiddenNodeSettingsLoading = false,
                    isOfflineMode = true,
                ),
                onFileClicked = { _, _ -> },
                onMenuClicked = { _, _ -> },
                onBucketClicked = {},
                onShowRecentActivity = {},
                onUploadClicked = {},
            )
        }
    }
}
