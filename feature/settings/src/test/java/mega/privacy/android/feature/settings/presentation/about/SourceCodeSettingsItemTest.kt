package mega.privacy.android.feature.settings.presentation.about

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
class SourceCodeSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val navigationHandler = mock<NavigationHandler>()

    private fun sourceCodeTitle() =
        composeRule.activity.getString(sharedR.string.settings_about_code_link_title)

    private fun initComposeRuleContent() {
        composeRule.setContent {
            SourceCodeSettingsItem.Content(
                navigationHandler = navigationHandler,
                modifier = Modifier,
            )
        }
    }

    @Test
    fun `test that the row shows the source code title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(sourceCodeTitle()).assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row opens the source code web page`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(sourceCodeTitle()).performClick()

        verify(navigationHandler).navigate(WebSiteNavKey("https://github.com/meganz/android"))
    }
}
