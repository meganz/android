package mega.privacy.android.feature.settings.presentation.security

import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.CookieSettingsNavKey
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class CookieSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val navigationHandler = mock<NavigationHandler>()

    private fun cookieSettingsTitle() =
        composeRule.activity.getString(sharedR.string.settings_item_cookie_settings)

    private fun initComposeRuleContent() {
        composeRule.setContent {
            CookieSettingsItem.Content(
                navigationHandler = navigationHandler,
                modifier = Modifier,
            )
        }
    }

    @Test
    fun `test that the row shows the cookie settings title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(cookieSettingsTitle()).assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row navigates to the cookie settings`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(cookieSettingsTitle()).performClick()

        verify(navigationHandler).navigate(CookieSettingsNavKey)
    }
}
