package mega.privacy.android.feature.passcode.presentation.view

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricPrompt.CryptoObject
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasImeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import mega.privacy.android.analytics.test.AnalyticsTestRule
import mega.privacy.android.feature.passcode.presentation.PasscodeUnlockViewModel
import mega.privacy.android.feature.passcode.presentation.model.PasscodeUIType
import mega.privacy.android.feature.passcode.presentation.model.PasscodeUnlockState
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.mobile.analytics.event.ForgotPasscodeButtonPressedEvent
import mega.privacy.mobile.analytics.event.PasscodeBiometricUnlockDialogEvent
import mega.privacy.mobile.analytics.event.PasscodeEnteredEvent
import mega.privacy.mobile.analytics.event.PasscodeLogoutButtonPressedEvent
import mega.privacy.mobile.analytics.event.PasscodeUnlockDialogEvent
import org.junit.Before
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
internal class PasscodeViewTest {

    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val analyticsRule = AnalyticsTestRule()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(analyticsRule).around(composeTestRule)

    private val passcodeUnlockViewModel: PasscodeUnlockViewModel = mock()
    private val biometricAuthIsAvailable = mock<(Context) -> Boolean>()

    private val showBiometricAuth =
        mock<(onSuccess: () -> Unit, onError: () -> Unit, onFail: () -> Unit, context: Context, promptInfo: BiometricPrompt.PromptInfo) -> Unit>()

    @Before
    internal fun setUp() {
        Mockito.clearInvocations(
            passcodeUnlockViewModel,
        )
    }

    @Test
    fun `test that passcode field is shown`() {
        val uiState = PasscodeUnlockState.Data(
            passcodeType = PasscodeUIType.Pin(false, 4),
            failedAttempts = 0,
            logoutWarning = false,
            themeMode = ThemeMode.System
        )

        displayPasscodeViewWithState(uiState)

        composeTestRule.onNodeWithTag(PASSCODE_FIELD_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that attempts are displayed if above 0`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(false, 4),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.onNodeWithTag(FAILED_ATTEMPTS_TAG)
            .assertIsDisplayed()
    }

    @Test
    fun `test that attempts are not displayed if 0`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(false, 4),
                failedAttempts = 0,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.onNodeWithTag(FAILED_ATTEMPTS_TAG)
            .assertDoesNotExist()
    }

    @Test
    fun `test that logout button is displayed if attempts are greater than 0`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(false, 4),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.onNodeWithTag(LOGOUT_BUTTON_TAG)
            .assertIsDisplayed()
    }

    @Test
    fun `test that forgot passcode button is displayed if attempts are greater than 0`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(false, 4),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.onNodeWithTag(FORGOT_PASSCODE_BUTTON_TAG)
            .assertIsDisplayed()
    }

    @Test
    fun `test that password field is displayed instead of passcode field when forgot password is tapped`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(false, 4),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.onNodeWithTag(FORGOT_PASSCODE_BUTTON_TAG)
            .performClick()

        composeTestRule.onNodeWithTag(PASSCODE_FIELD_TAG, useUnmergedTree = true)
            .assertDoesNotExist()

        composeTestRule.onNodeWithTag(PASSWORD_FIELD_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that logout and forgot passcode is not displayed when password field is displayed`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(false, 4),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.onNodeWithTag(FORGOT_PASSCODE_BUTTON_TAG)
            .performClick()

        composeTestRule.onNodeWithTag(FORGOT_PASSCODE_BUTTON_TAG)
            .assertDoesNotExist()

        composeTestRule.onNodeWithTag(LOGOUT_BUTTON_TAG)
            .assertDoesNotExist()
    }

    @Test
    fun `test that verify with password is called if password is entered for forgotten passcode`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(false, 4),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.onNodeWithTag(FORGOT_PASSCODE_BUTTON_TAG)
            .performClick()

        val expected = "Expected"

        val passwordField =
            composeTestRule.onNode(
                hasAnyAncestor(hasTestTag(PASSWORD_FIELD_TAG)) and hasImeAction(
                    ImeAction.Done
                )
            )

        passwordField.performTextInput(expected)
        passwordField.performImeAction()

        verify(passcodeUnlockViewModel).unlockWithPassword(expected)

    }

    @Test
    fun `test that alphanumeric passcode type displays password field`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Alphanumeric(false),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.onNodeWithTag(PASSWORD_FIELD_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that verify with passcode is called if alphanumeric passcode is entered`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Alphanumeric(false),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        val expected = "Expected"

        val passwordField =
            composeTestRule.onNode(
                hasAnyAncestor(hasTestTag(PASSWORD_FIELD_TAG)) and hasImeAction(
                    ImeAction.Done
                )
            )

        passwordField.performTextInput(expected)
        passwordField.performImeAction()

        verify(passcodeUnlockViewModel).unlockWithPasscode(expected)

    }

    @Test
    fun `test that the host view is excluded from autofill when an alphanumeric passcode is requested`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Alphanumeric(false),
                failedAttempts = 0,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.runOnIdle {
            assertThat(hostView().importantForAutofill)
                .isEqualTo(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS)
        }
    }

    @Test
    fun `test that the host view is not excluded from autofill when the account password is requested for a forgotten passcode`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(false, 4),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.onNodeWithTag(FORGOT_PASSCODE_BUTTON_TAG)
            .performClick()

        composeTestRule.runOnIdle {
            assertThat(hostView().importantForAutofill)
                .isNotEqualTo(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS)
        }
    }

    @Test
    fun `test that setText unlocks with the passcode when it is the expected length`() {
        displayPasscodeViewWithState(pinState(digits = 4))

        performSetText("1234")

        verify(passcodeUnlockViewModel).unlockWithPasscode("1234")
    }

    @Test
    fun `test that setText does not unlock when the passcode is shorter than the expected length`() {
        displayPasscodeViewWithState(pinState(digits = 4))

        performSetText("12")

        verify(passcodeUnlockViewModel, never()).unlockWithPasscode(any())
    }

    @Test
    fun `test that setText does not unlock when the passcode is longer than the expected length`() {
        displayPasscodeViewWithState(pinState(digits = 4))

        performSetText("12345")

        verify(passcodeUnlockViewModel, never()).unlockWithPasscode(any())
    }

    @Test
    fun `test that setText unlocks with the passcode when it is the expected length for a six digit passcode`() {
        displayPasscodeViewWithState(pinState(digits = 6))

        performSetText("123456")

        verify(passcodeUnlockViewModel).unlockWithPasscode("123456")
    }

    @Test
    fun `test that setText does not unlock when the passcode is shorter than the expected length for a six digit passcode`() {
        displayPasscodeViewWithState(pinState(digits = 6))

        performSetText("1234")

        verify(passcodeUnlockViewModel, never()).unlockWithPasscode(any())
    }

    @Test
    fun `test that setText does not unlock when the passcode is longer than the expected length for a six digit passcode`() {
        displayPasscodeViewWithState(pinState(digits = 6))

        performSetText("1234567")

        verify(passcodeUnlockViewModel, never()).unlockWithPasscode(any())
    }

    @Test
    fun `test that biometric auth is launched if available and enabled`() {
        whenever(biometricAuthIsAvailable.invoke(any())).thenReturn(true)

        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Alphanumeric(true),
                failedAttempts = 0,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        verify(showBiometricAuth).invoke(any(), any(), any(), any(), any())

    }

    @Test
    fun `test that biometric error falls back to passcode`() {
        whenever(biometricAuthIsAvailable(any())).thenReturn(true)

        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(true, 4),
                failedAttempts = 0,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        val onError = argumentCaptor<() -> Unit>()

        verify(showBiometricAuth).invoke(any(), onError.capture(), any(), any(), any())

        composeTestRule.onNodeWithTag(PASSCODE_FIELD_TAG, useUnmergedTree = true)
            .assertDoesNotExist()

        onError.firstValue.invoke()

        composeTestRule.onNodeWithTag(PASSCODE_FIELD_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }


    //Analytics
    @Test
    fun `test that passcode dialog event is emitted when displayed`() {
        val uiState = PasscodeUnlockState.Data(
            passcodeType = PasscodeUIType.Pin(false, 4),
            failedAttempts = 0,
            logoutWarning = false,
            themeMode = ThemeMode.System
        )

        displayPasscodeViewWithState(uiState)

        composeTestRule.onNodeWithTag(PASSCODE_FIELD_TAG, useUnmergedTree = true)
            .assertIsDisplayed()

        assertThat(analyticsRule.events).contains(PasscodeUnlockDialogEvent)
    }

    @Test
    fun `test that biometric dialog event is emitted when biometric dialog is displayed`() {
        whenever(biometricAuthIsAvailable.invoke(any())).thenReturn(true)

        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Alphanumeric(true),
                failedAttempts = 0,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        verify(showBiometricAuth).invoke(any(), any(), any(), any(), any())

        assertThat(analyticsRule.events).contains(PasscodeBiometricUnlockDialogEvent)
    }

    @Test
    @Ignore
    fun `test that passcode entered event is emitted when the pin type passcode is entered`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(false, 4),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        val expected = "1234"

        val passwordField =
            composeTestRule.onNodeWithTag(PASSCODE_FIELD_TAG)

        passwordField.performTextInput(expected)

        verify(passcodeUnlockViewModel).unlockWithPasscode(expected)
        assertThat(analyticsRule.events).contains(PasscodeEnteredEvent)
    }

    @Test
    fun `test that passcode entered event is emitted when the password type passcode is entered`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Alphanumeric(false),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        val expected = "Expected"

        val passwordField =
            composeTestRule.onNode(
                hasAnyAncestor(hasTestTag(PASSWORD_FIELD_TAG)) and hasImeAction(
                    ImeAction.Done
                ), useUnmergedTree = false
            )

        passwordField.performTextInput(expected)
        passwordField.performImeAction()

        verify(passcodeUnlockViewModel).unlockWithPasscode(expected)
        assertThat(analyticsRule.events).contains(PasscodeEnteredEvent)
    }

    @Test
    fun `test that forgot passcode event is fired when forgot passcode is clicked`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(false, 4),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.onNodeWithTag(FORGOT_PASSCODE_BUTTON_TAG)
            .performClick()

        assertThat(analyticsRule.events).contains(ForgotPasscodeButtonPressedEvent)
    }

    @Test
    fun `test that logout button pressed event is fired`() {
        displayPasscodeViewWithState(
            PasscodeUnlockState.Data(
                passcodeType = PasscodeUIType.Pin(false, 4),
                failedAttempts = 1,
                logoutWarning = false,
                themeMode = ThemeMode.System
            )
        )

        composeTestRule.onNodeWithTag(LOGOUT_BUTTON_TAG).performClick()

        assertThat(analyticsRule.events).contains(PasscodeLogoutButtonPressedEvent)
    }

    private fun hostView(): View =
        composeTestRule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)

    private fun pinState(digits: Int) = PasscodeUnlockState.Data(
        passcodeType = PasscodeUIType.Pin(false, digits),
        failedAttempts = 0,
        logoutWarning = false,
        themeMode = ThemeMode.System
    )

    private fun performSetText(passcode: String) {
        composeTestRule.onNodeWithTag(PASSCODE_FIELD_TAG, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(passcode)) }
    }

    private fun displayPasscodeViewWithState(uiState: PasscodeUnlockState) {
        passcodeUnlockViewModel.stub {
            on { state }.thenReturn(
                MutableStateFlow(
                    uiState
                )
            )
        }

        val cryptoObject = mock<CryptoObject>()
        composeTestRule.setContent {
            PasscodeView(
                passcodeUnlockViewModel = passcodeUnlockViewModel,
                biometricAuthIsAvailable = biometricAuthIsAvailable,
                showBiometricAuth = showBiometricAuth,
            )
        }
    }
}
