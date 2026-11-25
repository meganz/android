package mega.privacy.android.feature.settings.presentation.helpandfeedback

import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.WebSiteNavKey
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class HelpCentreSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val navigationHandler = mock<NavigationHandler>()

    private fun helpCentreTitle() =
        composeRule.activity.getString(sharedR.string.general_help_centre)

    private fun initComposeRuleContent() {
        composeRule.setContent {
            HelpCentreSettingsItem.Content(
                navigationHandler = navigationHandler,
                modifier = Modifier,
            )
        }
    }

    @Test
    fun `test that the row shows the help centre title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(helpCentreTitle()).assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row opens the help centre web site`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(helpCentreTitle()).performClick()

        verify(navigationHandler).navigate(WebSiteNavKey("https://help.mega.io/mobile-apps"))
    }
}
