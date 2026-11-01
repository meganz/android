package mega.privacy.android.app.presentation.settings.compose.home.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.app.presentation.settings.compose.home.model.MyAccountSettingsState
import mega.privacy.android.app.presentation.settings.compose.home.model.SettingsHomeState
import mega.privacy.android.domain.entity.user.UserId
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.contract.settings.SettingsItem
import mega.privacy.mobile.analytics.event.SettingsScreenEvent
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsHomeViewKtTest {

    val composeTestRule = createComposeRule()

    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    @Test
    fun `test that screen view event is tracked`() {
        composeTestRule.setContent {
            SettingsHomeView(
                state = SettingsHomeState.Loading(
                    rootItems = persistentListOf(),
                ),
                onBackPressed = {},
            )
        }

        assertThat(analyticsRule.events).contains(SettingsScreenEvent)
    }

    @Test
    fun `test that root items are rendered`() {
        composeTestRule.setContent {
            SettingsHomeView(
                state = SettingsHomeState.Data(
                    myAccountState = MyAccountSettingsState(UserId(12L), "", ""),
                    rootItems = persistentListOf(TestSettingsItem),
                ),
                onBackPressed = {},
            )
        }

        composeTestRule.onNodeWithTag(TEST_ITEM_TAG).assertIsDisplayed()
    }

    private object TestSettingsItem : SettingsItem {
        override val key = "test"
        override val preferredOrdinal = 0

        @Composable
        override fun Content(navigationHandler: NavigationHandler, modifier: Modifier) {
            MegaText(
                text = key,
                textColor = TextColor.Primary,
                modifier = modifier.testTag(TEST_ITEM_TAG),
            )
        }
    }

    companion object {
        private const val TEST_ITEM_TAG = "settings_home_view_test:item"
    }
}
