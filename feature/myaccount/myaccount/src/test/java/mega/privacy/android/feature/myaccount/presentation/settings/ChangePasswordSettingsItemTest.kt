package mega.privacy.android.feature.myaccount.presentation.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.ChangePasswordNavKey
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class ChangePasswordSettingsItemTest {

    @get:Rule
    var composeRule = createAndroidComposeRule<ComponentActivity>()

    private val navigationHandler = mock<NavigationHandler>()

    private fun initComposeRuleContent() {
        composeRule.setContent {
            ChangePasswordSettingsItem.Content(
                navigationHandler = navigationHandler,
                modifier = Modifier,
            )
        }
    }

    @Test
    fun `test that the row shows the change password title`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(sharedR.string.edit_profile_change_password_option)
            .assertIsDisplayed()
    }

    @Test
    fun `test that a click on the row navigates to the change password screen`() {
        initComposeRuleContent()

        composeRule.onNodeWithText(sharedR.string.edit_profile_change_password_option)
            .performClick()

        verify(navigationHandler).navigate(ChangePasswordNavKey)
    }
}
