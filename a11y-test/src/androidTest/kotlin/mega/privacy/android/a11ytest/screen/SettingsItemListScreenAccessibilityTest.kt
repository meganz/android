package mega.privacy.android.a11ytest.screen

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.settings.SettingsNavigationItem
import mega.privacy.android.a11ytest.ThemeReporters
import mega.privacy.android.feature.settings.presentation.section.model.SettingsSectionUiState
import mega.privacy.android.feature.settings.presentation.list.view.SettingsItemListScreen
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.SecuritySettingsSection
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Accessibility sweep of the settings item list screen from `:feature:settings`, for example the
 * Security settings screen.
 *
 * The screen is mounted stateless with hand-built items, so the sweep exercises the scaffold, the
 * section headers and the rows without a ViewModel or a Hilt graph.
 */
@RunWith(AndroidJUnit4::class)
class SettingsItemListScreenAccessibilityTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val reporters = ThemeReporters("SettingsItemListScreenAccessibilityTest")

    @Test
    fun test_that_the_settings_item_list_screen_passes_accessibility_checks() {
        val sweep = composeTestRule.setScreenContent(reporters) {
            SettingsItemListScreen(
                title = "Security",
                sections = persistentListOf(
                    SettingsSectionUiState(
                        section = SecuritySettingsSection.Recovery,
                        titleId = sharedR.string.settings_section_header_recovery,
                        items = persistentListOf(RowItem("Back up recovery key", SecuritySettingsSection.Recovery)),
                    ),
                    SettingsSectionUiState(
                        section = SecuritySettingsSection.AppLock,
                        titleId = sharedR.string.settings_section_header_app_lock,
                        items = persistentListOf(RowItem("Passcode lock", SecuritySettingsSection.AppLock)),
                    ),
                ),
                onBack = {},
                itemContent = { item, modifier -> (item as RowItem).Row(modifier) },
            )
        }

        sweep.checkInEachTheme()
    }

    private class RowItem(
        override val key: String,
        override val section: SecuritySettingsSection,
    ) : SettingsItem {
        override val preferredOrdinal = 0

        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) =
            Row(modifier)

        @Composable
        fun Row(modifier: Modifier) {
            SettingsNavigationItem(key = key, title = key, modifier = modifier, onClicked = {})
        }
    }
}
