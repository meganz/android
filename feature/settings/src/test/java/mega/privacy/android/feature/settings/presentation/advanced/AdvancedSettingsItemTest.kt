package mega.privacy.android.feature.settings.presentation.advanced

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
import mega.privacy.android.navigation.destination.AdvancedSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.AdvancedSettingsItemSelectedEvent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class AdvancedSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val analyticsRule = AnalyticsTestRule()

    private val navigationHandler = mock<NavigationHandler>()

    private fun advancedTitle() =
        composeRule.activity.getString(sharedR.string.settings_data_and_storage_title)

    private fun initComposeRuleContent() {
        composeRule.setContent {
            AdvancedSettingsItem.Content(
                navigationHandler = navigationHandler,
                modifier = Modifier,
            )
        }
    }

    @Test
    fun `test that the row shows the advanced title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(advancedTitle()).assertIsDisplayed()
    }

    @Test
    fun `test that the row shows the leading icon`() {
        initComposeRuleContent()

        composeRule.onNodeWithTag(
            "settings_$ADVANCED_SETTINGS_ITEM_KEY:leading_icon",
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row navigates to the advanced settings screen`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(advancedTitle()).performClick()

        verify(navigationHandler).navigate(AdvancedSettingsNavKey)
    }

    @Test
    fun `test that a click on the row tracks the advanced item selected event`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(advancedTitle()).performClick()

        assertThat(analyticsRule.events).containsExactly(AdvancedSettingsItemSelectedEvent)
    }
}
