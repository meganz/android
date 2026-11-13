package mega.privacy.android.feature.settings.presentation.home.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.toImmutableList
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.settings.presentation.home.model.SettingsHomeUiState

class SettingsHomeScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SettingsHomeScreenWithMyAccount() {
        SettingsHomeScreenContent(myAccountItem = previewMyAccountItem)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SettingsHomeScreenWithoutMyAccount() {
        SettingsHomeScreenContent(myAccountItem = null)
    }

    @Composable
    private fun SettingsHomeScreenContent(myAccountItem: PreviewSettingsItem?) {
        AndroidThemeForPreviews {
            SettingsHomeScreen(
                uiState = SettingsHomeUiState(
                    myAccountItem = myAccountItem,
                    featureItems = previewFeatureItems.toImmutableList(),
                    moreItems = previewMoreItems.toImmutableList(),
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
