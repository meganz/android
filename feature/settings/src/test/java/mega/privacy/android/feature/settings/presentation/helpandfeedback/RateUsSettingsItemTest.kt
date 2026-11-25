package mega.privacy.android.feature.settings.presentation.helpandfeedback

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class RateUsSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val navigationHandler = mock<NavigationHandler>()

    private fun rateUsTitle() =
        composeRule.activity.getString(sharedR.string.settings_help_rate_app)

    private fun initComposeRuleContent(uriHandler: UriHandler = mock()) {
        composeRule.setContent {
            CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                RateUsSettingsItem.Content(
                    navigationHandler = navigationHandler,
                    modifier = Modifier,
                )
            }
        }
    }

    @Test
    fun `test that the row shows the rate us title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(rateUsTitle()).assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row opens the store page of the app`() {
        val uriHandler = mock<UriHandler>()
        initComposeRuleContent(uriHandler)

        composeRule.onNodeWithText(rateUsTitle()).performClick()

        verify(uriHandler).openUri("market://details?id=mega.privacy.android.app")
        verifyNoInteractions(navigationHandler)
    }

    @Test
    fun `test that a click on the row does not crash when no app can open the store page`() {
        val uriHandler = mock<UriHandler> {
            on { openUri(any()) } doThrow IllegalArgumentException()
        }
        initComposeRuleContent(uriHandler)

        composeRule.onNodeWithText(rateUsTitle()).performClick()

        composeRule.onNodeWithText(rateUsTitle()).assertIsDisplayed()
    }
}
