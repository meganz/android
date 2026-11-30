package mega.privacy.android.app.presentation.changepassword

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidTest
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.app.R
import mega.privacy.android.core.ui.test.fromId
import mega.privacy.android.core.ui.test.hasBackgroundColor
import mega.privacy.android.core.ui.test.hasTextColor
import mega.privacy.android.core.ui.test.onNodeWithText
import mega.privacy.android.app.presentation.changepassword.extensions.toStrengthAttribute
import mega.privacy.android.app.presentation.changepassword.model.ChangePasswordUIState
import mega.privacy.android.app.presentation.changepassword.view.ChangePasswordView
import mega.privacy.android.app.presentation.changepassword.view.Constants.CHANGE_PASSWORD_BUTTON_TEST_TAG
import mega.privacy.android.app.presentation.changepassword.view.Constants.CONFIRM_PASSWORD_TEST_TAG
import mega.privacy.android.app.presentation.changepassword.view.Constants.LOADING_DIALOG_TEST_TAG
import mega.privacy.android.app.presentation.changepassword.view.Constants.PARK_ACCOUNT_CONFIRM_DIALOG_TEST_TAG
import mega.privacy.android.app.presentation.changepassword.view.Constants.PASSWORD_STRENGTH_BAR_TEST_TAG
import mega.privacy.android.app.presentation.changepassword.view.Constants.PASSWORD_STRENGTH_TEST_TAG
import mega.privacy.android.app.presentation.changepassword.view.Constants.PASSWORD_TEST_TAG
import mega.privacy.android.app.presentation.changepassword.view.Constants.SEE_PASSWORD_TEST_TAG
import mega.privacy.android.app.presentation.changepassword.view.Constants.SNACKBAR_TEST_TAG
import mega.privacy.android.app.presentation.changepassword.view.Constants.TNC_CHECKBOX_TEST_TAG
import mega.privacy.android.app.presentation.changepassword.view.PasswordStrengthBar
import mega.privacy.android.domain.entity.changepassword.PasswordStrength
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme
import mega.privacy.android.shared.original.core.ui.theme.dark_blue_200
import mega.privacy.android.shared.original.core.ui.theme.dark_blue_500
import mega.privacy.android.shared.original.core.ui.theme.green_400
import mega.privacy.android.shared.original.core.ui.theme.green_500
import mega.privacy.android.shared.original.core.ui.theme.lime_green_200
import mega.privacy.android.shared.original.core.ui.theme.lime_green_500
import mega.privacy.android.shared.original.core.ui.theme.red_300
import mega.privacy.android.shared.original.core.ui.theme.red_600
import mega.privacy.android.shared.original.core.ui.theme.yellow_300
import mega.privacy.android.shared.original.core.ui.theme.yellow_600
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class ChangePasswordComposeViewTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun setComposeContent(uiState: ChangePasswordUIState = ChangePasswordUIState()) {
        composeTestRule.setContent {
            ChangePasswordViewWithNoActions(uiState)
        }
    }

    @Composable
    private fun ChangePasswordViewWithNoActions(
        uiState: ChangePasswordUIState,
        onPasswordTextChanged: (String) -> Unit = {},
    ) {
        ChangePasswordView(
            uiState = uiState,
            onSnackBarShown = {},
            onPasswordTextChanged = onPasswordTextChanged,
            onConfirmPasswordTextChanged = {},
            onTnCLinkClickListener = {},
            onTriggerChangePassword = {},
            onTriggerResetPassword = {},
            onValidatePassword = {},
            onValidateOnSave = { _, _ -> },
            onResetValidationState = {},
            onAfterPasswordChanged = {},
            onAfterPasswordReset = { _, _ -> },
            onPromptedMultiFactorAuth = {},
            onFinishActivity = {},
            onShowAlert = {}
        )
    }

    @Test
    fun `test that password and confirm password text are kept when the saved instance state is restored`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            ChangePasswordViewWithNoActions(ChangePasswordUIState())
        }
        val passwordField = hasSetTextAction() and hasAnyAncestor(hasTestTag(PASSWORD_TEST_TAG))
        val confirmPasswordField =
            hasSetTextAction() and hasAnyAncestor(hasTestTag(CONFIRM_PASSWORD_TEST_TAG))

        composeTestRule.onNode(passwordField).performTextInput(NEW_PASSWORD)
        composeTestRule.onNode(confirmPasswordField).performTextInput(NEW_PASSWORD)
        restorationTester.emulateSavedInstanceStateRestore()

        val hasNewPassword = SemanticsMatcher.expectValue(
            SemanticsProperties.InputText,
            AnnotatedString(NEW_PASSWORD)
        )
        composeTestRule.onNode(passwordField).assert(hasNewPassword)
        composeTestRule.onNode(confirmPasswordField).assert(hasNewPassword)
    }

    @Test
    fun `test that onPasswordTextChanged is called with the typed text when the user types a password`() {
        val passwordChanges = mutableListOf<String>()
        composeTestRule.setContent {
            ChangePasswordViewWithNoActions(
                uiState = ChangePasswordUIState(),
                onPasswordTextChanged = { passwordChanges += it },
            )
        }

        composeTestRule.onNode(passwordField()).performTextInput(NEW_PASSWORD)

        composeTestRule.runOnIdle {
            assertThat(passwordChanges.last()).isEqualTo(NEW_PASSWORD)
        }
    }

    @Test
    fun `test that onPasswordTextChanged is not called when the saved instance state is restored`() {
        val passwordChanges = mutableListOf<String>()
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            ChangePasswordViewWithNoActions(
                uiState = ChangePasswordUIState(),
                onPasswordTextChanged = { passwordChanges += it },
            )
        }
        composeTestRule.onNode(passwordField()).performTextInput(NEW_PASSWORD)
        val changeCountBeforeRestore = composeTestRule.runOnIdle { passwordChanges.size }

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.runOnIdle {
            assertThat(passwordChanges).hasSize(changeCountBeforeRestore)
        }
    }

    private fun passwordField() = hasSetTextAction() and hasAnyAncestor(hasTestTag(PASSWORD_TEST_TAG))

    @Test
    fun `test that on first load should render with correct state`() {
        setComposeContent()

        composeTestRule.onNodeWithTag(PASSWORD_TEST_TAG)
            .assert(hasAnyChild(hasText(fromId(R.string.my_account_change_password_newPassword1))))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(CONFIRM_PASSWORD_TEST_TAG)
            .assert(hasAnyChild(hasText(fromId(R.string.my_account_change_password_newPassword2))))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SEE_PASSWORD_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(PASSWORD_STRENGTH_TEST_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TNC_CHECKBOX_TEST_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CHANGE_PASSWORD_BUTTON_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that toolbar title has correct value when mode is change password`() {
        setComposeContent(ChangePasswordUIState(isResetPasswordMode = false))

        composeTestRule.onAllNodesWithText(fromId(R.string.my_account_change_password))[0].assertIsDisplayed()
    }

    @Test
    fun `test that toolbar title has correct value when mode is reset password`() {
        setComposeContent(ChangePasswordUIState(isResetPasswordMode = true))

        composeTestRule.onNodeWithText(R.string.title_enter_new_password).assertIsDisplayed()
    }

    @Test
    fun `test that toolbar title has correct value when mode is park account`() {
        setComposeContent(
            ChangePasswordUIState(isResetPasswordMode = true, isParkAccountMode = true)
        )

        composeTestRule.onNodeWithText(sharedR.string.park_account_screen_title)
            .assertIsDisplayed()
    }

    @Test
    fun `test that acknowledgement checkbox is not shown when mode is park account`() {
        setComposeContent(
            ChangePasswordUIState(isResetPasswordMode = true, isParkAccountMode = true)
        )

        composeTestRule.onNodeWithTag(TNC_CHECKBOX_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that park account confirmation dialog is shown when password validation succeeds`() {
        setComposeContent(
            ChangePasswordUIState(
                isResetPasswordMode = true,
                isParkAccountMode = true,
                isSaveValidationSuccessful = true,
            )
        )

        composeTestRule.onNodeWithTag(PARK_ACCOUNT_CONFIRM_DIALOG_TEST_TAG)
            .assertIsDisplayed()
    }

    @Test
    fun `test that snackbar will be shown when snackbar message not null`() {
        setComposeContent(ChangePasswordUIState(snackBarMessage = sharedR.string.general_text_error))

        composeTestRule.onNodeWithTag(SNACKBAR_TEST_TAG)
            .assertIsDisplayed()
            .assert(hasAnyChild(hasText(fromId(sharedR.string.general_text_error))))
    }

    @Test
    fun `test that loading will be shown when loading message not null`() {
        setComposeContent(ChangePasswordUIState(loadingMessage = R.string.general_loading))

        composeTestRule.onNodeWithTag(LOADING_DIALOG_TEST_TAG)
            .assertIsDisplayed()
            .assert(hasAnyChild(hasText(fromId(R.string.general_loading))))
    }

    @Test
    fun `test that password text field keeps the new password hint when the password is the current password`() {
        setComposeContent(ChangePasswordUIState(isCurrentPassword = true))

        composeTestRule.onNode(passwordField())
            .assert(hasText(fromId(R.string.my_account_change_password_newPassword1)))
    }

    @Test
    fun `test that same password error is shown as error text when the password is the current password`() {
        var errorColor = Color.Unspecified
        composeTestRule.setContent {
            errorColor = DSTokens.colors.text.error
            ChangePasswordViewWithNoActions(ChangePasswordUIState(isCurrentPassword = true))
        }

        composeTestRule.onNode(passwordField()).performTextInput(NEW_PASSWORD)

        composeTestRule.onNode(passwordErrorText(fromId(R.string.error_same_password)))
            .assertIsDisplayed()
            .assert(hasTextColor(errorColor))
    }

    @Test
    fun `test that same password error is shown instead of the password error when the password is the current password`() {
        setComposeContent(
            ChangePasswordUIState(
                isCurrentPassword = true,
                passwordError = sharedR.string.general_text_error
            )
        )

        composeTestRule.onNode(passwordField()).performTextInput(NEW_PASSWORD)

        composeTestRule.onNode(passwordErrorText(fromId(R.string.error_same_password)))
            .assertIsDisplayed()
        composeTestRule.onNode(passwordErrorText(fromId(sharedR.string.general_text_error)))
            .assertDoesNotExist()
    }

    @Test
    fun `test that same password error is not shown when the password is not edited`() {
        setComposeContent(ChangePasswordUIState(isCurrentPassword = true))

        composeTestRule.onNode(passwordErrorText(fromId(R.string.error_same_password)))
            .assertDoesNotExist()
    }

    private fun passwordErrorText(text: String) = hasText(text) and
            hasAnyAncestor(hasTestTag(PASSWORD_TEST_TAG)) and
            hasSetTextAction().not()

    @Test
    fun `test that when password strength is not invisible and password error is null should show password strength bar`() {
        setComposeContent(
            ChangePasswordUIState(
                passwordStrength = PasswordStrength.MEDIUM,
                passwordError = null
            )
        )

        composeTestRule.onNodeWithTag(PASSWORD_STRENGTH_TEST_TAG).assertIsDisplayed()
    }

    @Test
    fun `test that when password strength is not invisible but password has error is null should not show password strength bar`() {
        setComposeContent(
            ChangePasswordUIState(
                passwordStrength = PasswordStrength.MEDIUM,
                passwordError = sharedR.string.general_text_error
            )
        )

        composeTestRule.onNodeWithTag(PASSWORD_STRENGTH_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that password strength bar is not shown when the password is the current password`() {
        setComposeContent(
            ChangePasswordUIState(
                passwordStrength = PasswordStrength.MEDIUM,
                isCurrentPassword = true
            )
        )

        composeTestRule.onNodeWithTag(PASSWORD_STRENGTH_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun `test that when state is current password should disable change password button`() {
        setComposeContent(
            ChangePasswordUIState(
                isCurrentPassword = true
            )
        )

        composeTestRule.onNodeWithTag(CHANGE_PASSWORD_BUTTON_TEST_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that when state is not current password should enable change password button`() {
        setComposeContent(
            ChangePasswordUIState(
                isCurrentPassword = false
            )
        )

        composeTestRule.onNodeWithTag(CHANGE_PASSWORD_BUTTON_TEST_TAG).assertIsEnabled()
    }

    @Test
    fun `test that when click change password button with both fields empty should show password error when in park account mode`() {
        var currentState by mutableStateOf(
            ChangePasswordUIState(
                isConnectedToNetwork = true,
                isResetPasswordMode = true,
                isParkAccountMode = true,
            )
        )

        composeTestRule.setContent {
            ChangePasswordView(
                uiState = currentState,
                onSnackBarShown = {},
                onPasswordTextChanged = {},
                onConfirmPasswordTextChanged = {},
                onTnCLinkClickListener = {},
                onTriggerChangePassword = {},
                onTriggerResetPassword = {},
                onValidatePassword = {},
                onValidateOnSave = { _, _ ->
                    currentState = currentState.copy(
                        passwordError = R.string.error_enter_password,
                        confirmPasswordError = R.string.error_enter_password
                    )
                },
                onResetValidationState = {},
                onAfterPasswordChanged = {},
                onAfterPasswordReset = { _, _ -> },
                onPromptedMultiFactorAuth = {},
                onFinishActivity = {},
                onShowAlert = {}
            )
        }

        composeTestRule.onNodeWithTag(CHANGE_PASSWORD_BUTTON_TEST_TAG).performClick()

        composeTestRule.onAllNodesWithText(fromId(R.string.error_enter_password))
            .assertCountEquals(2)
    }

    @Test
    fun `test that when click change password button and not connected to network should show snackbar with no connection message`() {
        setComposeContent(ChangePasswordUIState(isConnectedToNetwork = false))

        composeTestRule.onNodeWithTag(CHANGE_PASSWORD_BUTTON_TEST_TAG).performClick()

        composeTestRule.onNodeWithTag(SNACKBAR_TEST_TAG)
            .assertIsDisplayed()
            .assert(hasAnyChild(hasText(fromId(R.string.error_server_connection_problem))))
    }

    @Test
    fun `test that when click change password button and tnc not checked should show snackbar with tnc error message`() {
        setComposeContent(ChangePasswordUIState(isConnectedToNetwork = true))

        composeTestRule.onNodeWithTag(CHANGE_PASSWORD_BUTTON_TEST_TAG).performClick()

        composeTestRule.onNodeWithTag(SNACKBAR_TEST_TAG)
            .assertIsDisplayed()
            .assert(hasAnyChild(hasText(fromId(R.string.create_account_no_top))))
    }

    @Test
    fun `test that password strength component has correct bar color and bar count on light theme when password level is very weak`() {
        verifyBarStrength(strength = PasswordStrength.VERY_WEAK, color = red_600, isDark = false)
    }

    @Test
    fun `test that password strength component has correct bar color and bar count on dark theme when password level is very weak`() {
        verifyBarStrength(strength = PasswordStrength.VERY_WEAK, color = red_300, isDark = true)
    }

    @Test
    fun `test that password strength component has correct bar color and bar count on light theme when password level is weak`() {
        verifyBarStrength(strength = PasswordStrength.WEAK, color = yellow_600, isDark = false)
    }

    @Test
    fun `test that password strength component has correct bar color and bar count on dark theme when password level is weak`() {
        verifyBarStrength(strength = PasswordStrength.WEAK, color = yellow_300, isDark = true)
    }

    @Test
    fun `test that password strength component has correct bar color and bar count on light theme when password level is medium`() {
        verifyBarStrength(strength = PasswordStrength.MEDIUM, color = green_500, isDark = false)
    }

    @Test
    fun `test that password strength component has correct bar color and bar count on dark theme when password level is medium`() {
        verifyBarStrength(strength = PasswordStrength.MEDIUM, color = green_400, isDark = true)
    }

    @Test
    fun `test that password strength component has correct bar color and bar count on light theme when password level is good`() {
        verifyBarStrength(strength = PasswordStrength.GOOD, color = lime_green_500, isDark = false)
    }

    @Test
    fun `test that password strength component has correct bar color and bar count on dark theme when password level is good`() {
        verifyBarStrength(strength = PasswordStrength.GOOD, color = lime_green_200, isDark = true)
    }

    @Test
    fun `test that password strength component has correct bar color and bar count on light theme when password level is strong`() {
        verifyBarStrength(strength = PasswordStrength.STRONG, color = dark_blue_500, isDark = false)
    }

    @Test
    fun `test that password strength component has correct bar color and bar count on dark theme when password level is strong`() {
        verifyBarStrength(strength = PasswordStrength.STRONG, color = dark_blue_200, isDark = true)
    }

    private fun verifyBarStrength(strength: PasswordStrength, color: Color, isDark: Boolean) {
        composeTestRule.setContent {
            OriginalTheme(isDark = isDark) {
                PasswordStrengthBar(strengthAttribute = strength.toStrengthAttribute())
            }
        }

        for (index in 0..strength.value) {
            composeTestRule
                .onAllNodesWithTag(PASSWORD_STRENGTH_BAR_TEST_TAG)[index]
                .assert(hasBackgroundColor(color))
        }
    }

    companion object {
        private const val NEW_PASSWORD = "NewPassword#2026"
    }
}