package mega.privacy.android.feature.myaccount.presentation.changepassword.view

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.palm.composestateevents.consumed
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.domain.entity.changepassword.PasswordStrength
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordMode
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordStep
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordUiState
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ConfirmPasswordError
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.PasswordError
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.annotation.Config

@Config(sdk = [34])
@RunWith(AndroidJUnit4::class)
class ChangePasswordScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onPasswordChanged = mock<(String) -> Unit>()
    private val onSubmit = mock<(String, String, Boolean) -> Unit>()
    private val onParkAccountConfirmed = mock<(String) -> Unit>()
    private val onTwoFactorPinChanged = mock<(String, String) -> Unit>()
    private val onTwoFactorAuthenticationDismissed = mock<() -> Unit>()
    private val onEncryptionInfoClick = mock<() -> Unit>()
    private val onLostAuthenticatorDeviceClick = mock<(String) -> Unit>()

    private fun uiState(
        mode: ChangePasswordMode = ChangePasswordMode.ChangePassword,
        passwordStrength: PasswordStrength = PasswordStrength.INVALID,
        isCurrentPassword: Boolean = false,
        passwordError: PasswordError? = null,
        confirmPasswordError: ConfirmPasswordError? = null,
        step: ChangePasswordStep = ChangePasswordStep.Form,
    ) = ChangePasswordUiState(
        mode = mode,
        passwordStrength = passwordStrength,
        isCurrentPassword = isCurrentPassword,
        passwordError = passwordError,
        confirmPasswordError = confirmPasswordError,
        step = step,
        resultEvent = consumed(),
    )

    private fun setScreen(uiState: ChangePasswordUiState) {
        composeRule.setContent { Screen(uiState) }
    }

    @Composable
    private fun Screen(uiState: ChangePasswordUiState) {
        ChangePasswordScreen(
            uiState = uiState,
            onBack = {},
            onPasswordChanged = onPasswordChanged,
            onPasswordFocusLost = {},
            onConfirmPasswordChanged = {},
            onSubmit = onSubmit,
            onParkAccountConfirmed = onParkAccountConfirmed,
            onParkAccountConfirmationDismissed = {},
            onTwoFactorPinChanged = onTwoFactorPinChanged,
            onTwoFactorAuthenticationDismissed = onTwoFactorAuthenticationDismissed,
            onEncryptionInfoClick = onEncryptionInfoClick,
            onLostAuthenticatorDeviceClick = onLostAuthenticatorDeviceClick,
        )
    }

    private fun editableField(tag: String) =
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)))

    @Test
    fun `test that the change password title and fields show when the mode is change password`() {
        setScreen(uiState())

        composeRule.onNodeWithText(sharedR.string.settings_change_password_new_password_label)
            .assertIsDisplayed()
        composeRule.onNodeWithText(sharedR.string.settings_change_password_confirm_password_label)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(CHANGE_PASSWORD_TERMS_CHECKBOX_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(CHANGE_PASSWORD_BUTTON_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the park account title shows and the acknowledgement does not show when the mode is park account`() {
        setScreen(uiState(mode = ChangePasswordMode.ParkAccount(LINK)))

        composeRule.onNodeWithText(sharedR.string.park_account_screen_title).assertIsDisplayed()
        composeRule.onNodeWithTag(CHANGE_PASSWORD_TERMS_CHECKBOX_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that onPasswordChanged is called with the typed text when the user types a password`() {
        setScreen(uiState())

        editableField(CHANGE_PASSWORD_PASSWORD_FIELD_TAG).performTextInput(PASSWORD)
        composeRule.waitForIdle()

        verify(onPasswordChanged).invoke(PASSWORD)
    }

    @Test
    fun `test that onSubmit is called with the field values and the acknowledgement when the user taps the button`() {
        setScreen(uiState())

        editableField(CHANGE_PASSWORD_PASSWORD_FIELD_TAG).performTextInput(PASSWORD)
        editableField(CHANGE_PASSWORD_CONFIRM_PASSWORD_FIELD_TAG).performTextInput(CONFIRM)
        composeRule.onNodeWithTag(CHANGE_PASSWORD_TERMS_CHECKBOX_TAG).performClick()
        composeRule.onNodeWithTag(CHANGE_PASSWORD_BUTTON_TAG).performClick()

        verify(onSubmit).invoke(PASSWORD, CONFIRM, true)
    }

    @Test
    fun `test that the password fields keep their text when the saved instance state is restored`() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent { Screen(uiState()) }

        editableField(CHANGE_PASSWORD_PASSWORD_FIELD_TAG).performTextInput(PASSWORD)
        editableField(CHANGE_PASSWORD_CONFIRM_PASSWORD_FIELD_TAG).performTextInput(CONFIRM)
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithTag(CHANGE_PASSWORD_BUTTON_TAG).performClick()

        verify(onSubmit).invoke(PASSWORD, CONFIRM, false)
    }

    @Test
    fun `test that the strength shows when the password has no error`() {
        setScreen(uiState(passwordStrength = PasswordStrength.MEDIUM))

        composeRule.onNodeWithTag(CHANGE_PASSWORD_STRENGTH_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText(sharedR.string.password_strength_medium).assertIsDisplayed()
    }

    @Test
    fun `test that the strength does not show when the password is invalid`() {
        setScreen(uiState(passwordStrength = PasswordStrength.INVALID))

        composeRule.onNodeWithTag(CHANGE_PASSWORD_STRENGTH_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the error shows instead of the strength when the password has an error`() {
        setScreen(
            uiState(
                passwordStrength = PasswordStrength.VERY_WEAK,
                passwordError = PasswordError.TooWeak,
            )
        )

        composeRule.onNodeWithText(sharedR.string.settings_change_password_weak_password_error)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(CHANGE_PASSWORD_STRENGTH_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun `test that the same password error shows and the button is disabled when the password is the current password`() {
        setScreen(uiState(passwordStrength = PasswordStrength.GOOD, isCurrentPassword = true))

        composeRule.onNodeWithText(sharedR.string.settings_change_password_same_password_error)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(CHANGE_PASSWORD_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that the button is enabled when the password is not the current password`() {
        setScreen(uiState())

        composeRule.onNodeWithTag(CHANGE_PASSWORD_BUTTON_TAG).assertIsEnabled()
    }

    @Test
    fun `test that the confirm password error shows when the passwords do not match`() {
        setScreen(uiState(confirmPasswordError = ConfirmPasswordError.Mismatch))

        composeRule.onNodeWithText(sharedR.string.sign_up_confirm_password_not_match_error_message)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the park account dialog shows and onParkAccountConfirmed is called with the password when the user confirms`() {
        val state = uiState(mode = ChangePasswordMode.ParkAccount(LINK))
        val stateHolder = mutableStateOf(state)
        composeRule.setContent { Screen(stateHolder.value) }
        editableField(CHANGE_PASSWORD_PASSWORD_FIELD_TAG).performTextInput(PASSWORD)
        stateHolder.value = state.copy(step = ChangePasswordStep.ParkAccountConfirmation)

        composeRule.onNodeWithTag(CHANGE_PASSWORD_PARK_ACCOUNT_DIALOG_TAG).assertIsDisplayed()
        composeRule.onNodeWithText(sharedR.string.general_ok_only).performClick()

        verify(onParkAccountConfirmed).invoke(PASSWORD)
    }

    @Test
    fun `test that the two-factor authentication step shows and sends the code with the password`() {
        val state = uiState()
        val stateHolder = mutableStateOf(state)
        composeRule.setContent { Screen(stateHolder.value) }
        editableField(CHANGE_PASSWORD_PASSWORD_FIELD_TAG).performTextInput(PASSWORD)
        stateHolder.value = state.copy(step = twoFactorStep())

        composeRule.onNodeWithText(sharedR.string.settings_2fa).assertIsDisplayed()
        editableField(TWO_FACTOR_PIN_INPUT_FIELD_TAG).performTextInput(PIN)

        verify(onTwoFactorPinChanged).invoke(PASSWORD, PIN)
    }

    @Test
    fun `test that the lost device link opens the recovery URL`() {
        setScreen(uiState(step = twoFactorStep()))

        composeRule.onNodeWithTag(TWO_FACTOR_PIN_INPUT_LOST_DEVICE_TAG).performClick()

        verify(onLostAuthenticatorDeviceClick).invoke(RECOVERY_URL)
    }

    @Test
    fun `test that the progress shows while the code is verified`() {
        setScreen(uiState(step = twoFactorStep(isVerifying = true)))

        composeRule.onNodeWithTag(TWO_FACTOR_PIN_INPUT_PROGRESS_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that the pin error shows when the code is wrong`() {
        setScreen(uiState(step = twoFactorStep(isPinError = true)))

        composeRule.onNodeWithText(
            sharedR.string.multi_factor_auth_login_verification_input_error_text
        ).assertIsDisplayed()
    }

    @Test
    fun `test that back dismisses the two-factor authentication step`() {
        setScreen(uiState(step = twoFactorStep()))

        composeRule.activityRule.scenario.onActivity {
            it.onBackPressedDispatcher.onBackPressed()
        }

        verify(onTwoFactorAuthenticationDismissed).invoke()
    }

    private fun twoFactorStep(isPinError: Boolean = false, isVerifying: Boolean = false) =
        ChangePasswordStep.TwoFactorAuthentication(
            isPinError = isPinError,
            isVerifying = isVerifying,
            recoveryUrl = RECOVERY_URL,
        )

    companion object {
        private const val PASSWORD = "Password123!"
        private const val CONFIRM = "Password123?"
        private const val PIN = "123456"
        private const val LINK = "https://mega.nz/#recover_link"
        private const val RECOVERY_URL = "https://mega.app/recovery"
    }
}
