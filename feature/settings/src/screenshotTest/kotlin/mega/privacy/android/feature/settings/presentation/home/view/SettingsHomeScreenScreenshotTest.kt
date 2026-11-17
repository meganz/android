package mega.privacy.android.feature.settings.presentation.home.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.home.model.SettingsHomeUiState

class SettingsHomeScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SettingsHomeScreenDefault() {
        AndroidThemeForPreviews {
            SettingsHomeScreen(
                uiState = SettingsHomeUiState(
                    sections = previewRootSections,
                    logoutEvent = consumed(),
                ),
                itemContent = previewItemContent,
                onLogoutClick = {},
                onLogoutEventConsumed = {},
                onNavigateToTestPassword = {},
                onNavigateToLogoutConfirmation = {},
                onNavigateBack = {},
            )
        }
    }
}
