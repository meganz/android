package mega.privacy.android.feature.auth.presentation.login.view

import mega.privacy.android.shared.resources.R as sharedR
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import mega.privacy.android.feature.auth.presentation.login.model.MultiFactorAuthState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TwoFactorAuthenticationTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun test_that_content_display_correctly() {
        createCompose(
            multiFactorAuthState = null
        )

        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedR.string.account_2fa_lost_authenticator_device_link))
            .assertExists()
        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedR.string.multi_factor_auth_login_verification_content))
            .assertExists()
        composeTestRule.onNodeWithTag(TWO_FA_INPUT_FIELD_TEST_TAG)
            .assertExists()
        composeTestRule.onNodeWithTag(TWO_FA_PROGRESS_TEST_TAG)
            .assertDoesNotExist()
    }

    @Test
    fun test_that_error_show_correctly() {
        createCompose(
            multiFactorAuthState = MultiFactorAuthState.Failed
        )

        composeTestRule.onNodeWithText(composeTestRule.activity.getString(sharedR.string.multi_factor_auth_login_verification_input_error_text))
            .assertExists()
    }

    @Test
    fun test_that_loading_indicator_shows_correctly() {
        createCompose(
            multiFactorAuthState = MultiFactorAuthState.Checking
        )

        composeTestRule.onNodeWithTag(TWO_FA_PROGRESS_TEST_TAG)
            .assertExists()
    }

    private fun createCompose(
        multiFactorAuthState: MultiFactorAuthState?,
        on2FAChanged: (String) -> Unit = {},
    ) {
        composeTestRule.setContent {
            NewTwoFactorAuthentication(
                multiFactorAuthState = multiFactorAuthState,
                on2FAChanged = on2FAChanged,
                onLostAuthenticatorDevice = {},
            )
        }
    }
}