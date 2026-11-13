package mega.privacy.android.feature.settings.presentation.about

import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.AboutSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.AboutSettingsItemSelectedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class AboutSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private val navigationHandler = mock<NavigationHandler>()

    private fun aboutTitle() =
        composeRule.activity.getString(sharedR.string.settings_section_about)

    private fun initComposeRuleContent() {
        composeRule.setContent {
            AboutSettingsItem.Content(
                navigationHandler = navigationHandler,
                modifier = Modifier,
            )
        }
    }

    @Test
    fun `test that the row shows the about title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(aboutTitle()).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the leading icon`() {
        initComposeRuleContent()

        composeRule.onNodeWithTag(
            "settings_$ABOUT_SETTINGS_ITEM_KEY:leading_icon",
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row navigates to the about settings screen`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(aboutTitle()).performClick()

        verify(navigationHandler).navigate(AboutSettingsNavKey)
    }

    @Test
    fun `test that a click on the row tracks the about item selected event`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(aboutTitle()).performClick()

        assertThat(analyticsRule.events).containsExactly(AboutSettingsItemSelectedEvent)
    }
}
