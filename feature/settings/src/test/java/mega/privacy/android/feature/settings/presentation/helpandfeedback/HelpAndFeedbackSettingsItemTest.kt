package mega.privacy.android.feature.settings.presentation.helpandfeedback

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
import mega.privacy.android.navigation.destination.HelpAndFeedbackSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.HelpAndFeedbackSettingsItemSelectedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class HelpAndFeedbackSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private val navigationHandler = mock<NavigationHandler>()

    private fun helpAndFeedbackTitle() =
        composeRule.activity.getString(sharedR.string.settings_help_and_feedback_title)

    private fun initComposeRuleContent() {
        composeRule.setContent {
            HelpAndFeedbackSettingsItem.Content(
                navigationHandler = navigationHandler,
                modifier = Modifier,
            )
        }
    }

    @Test
    fun `test that the row shows the help and feedback title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(helpAndFeedbackTitle()).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the leading icon`() {
        initComposeRuleContent()

        composeRule.onNodeWithTag(
            "settings_$HELP_AND_FEEDBACK_SETTINGS_ITEM_KEY:leading_icon",
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row navigates to the help and feedback settings screen`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(helpAndFeedbackTitle()).performClick()

        verify(navigationHandler).navigate(HelpAndFeedbackSettingsNavKey)
    }

    @Test
    fun `test that a click on the row tracks the help and feedback item selected event`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(helpAndFeedbackTitle()).performClick()

        assertThat(analyticsRule.events).containsExactly(HelpAndFeedbackSettingsItemSelectedEvent)
    }
}
