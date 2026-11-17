package mega.privacy.android.a11ytest.screen

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.palm.composestateevents.consumed
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.privacy.android.a11ytest.ThemeReporters
import mega.privacy.android.feature.settings.presentation.home.model.SettingsHomeUiState
import mega.privacy.android.feature.settings.presentation.home.view.SettingsHomeScreen
import mega.privacy.android.feature.settings.presentation.section.model.SettingsSectionUiState
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.RootSettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Accessibility sweep of the settings landing screen from `:feature:settings`.
 *
 * The screen is mounted stateless with hand-built items, so the sweep exercises the scaffold, the
 * section headers, the rows and the log out button without a ViewModel or a Hilt graph.
 */
@RunWith(AndroidJUnit4::class)
class SettingsHomeScreenAccessibilityTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val reporters = ThemeReporters("SettingsHomeScreenAccessibilityTest")

    @Test
    fun test_that_the_settings_landing_screen_passes_accessibility_checks() {
        val sweep = composeTestRule.setScreenContent(reporters) {
            SettingsHomeScreen(
                uiState = SettingsHomeUiState(
                    sections = persistentListOf(
                        SettingsSectionUiState(
                            section = RootSettingsSection.Account,
                            titleId = sharedR.string.settings_section_header_account,
                            items = persistentListOf(RowItem("Security")),
                        ),
                        SettingsSectionUiState(
                            section = RootSettingsSection.General,
                            titleId = sharedR.string.settings_section_header_general,
                            items = persistentListOf(RowItem("Appearance")),
                        ),
                        SettingsSectionUiState(
                            section = RootSettingsSection.Support,
                            titleId = sharedR.string.settings_section_header_support,
                            items = persistentListOf(RowItem("About")),
                        ),
                    ),
                    logoutEvent = consumed(),
                ),
                itemContent = { item, modifier -> (item as RowItem).Row(modifier) },
                onLogoutClick = {},
                onLogoutEventConsumed = {},
                onNavigateToTestPassword = {},
                onNavigateToLogoutConfirmation = {},
                onNavigateBack = {},
            )
        }

        sweep.checkInEachTheme()
    }

    private class RowItem(override val key: String) : SettingsItem {
        override val preferredOrdinal = 0
        override val section = RootSettingsSection.Features

        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) =
            Row(modifier)

        @Composable
        fun Row(modifier: Modifier) {
            SettingsNavigationItem(key = key, title = key, modifier = modifier, onClicked = {})
        }
    }
}
