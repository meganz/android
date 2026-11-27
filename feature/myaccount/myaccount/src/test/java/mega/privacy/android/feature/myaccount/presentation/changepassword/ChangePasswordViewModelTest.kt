package mega.privacy.android.feature.myaccount.presentation.changepassword

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.StateEventWithContentConsumed
import de.palm.composestateevents.StateEventWithContentTriggered
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.changepassword.PasswordStrength
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.exception.WrongMultiFactorAuthPinException
import mega.privacy.android.domain.usecase.ChangePasswordUseCase
import mega.privacy.android.domain.usecase.GetPasswordStrengthUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.IsCurrentPasswordUseCase
import mega.privacy.android.domain.usecase.ResetPasswordUseCase
import mega.privacy.android.domain.usecase.account.ChangePasswordWith2FAUseCase
import mega.privacy.android.domain.usecase.account.IsMultiFactorAuthEnabledUseCase
import mega.privacy.android.domain.usecase.domainmigration.GetDomainNameUseCase
import mega.privacy.android.domain.usecase.network.IsConnectedToInternetUseCase
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordMode
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordResult
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordStep
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordUiState
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ConfirmPasswordError
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.PasswordError
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChangePasswordViewModelTest {

    private lateinit var underTest: ChangePasswordViewModel

    private val isConnectedToInternetUseCase = mock<IsConnectedToInternetUseCase>()
    private val isCurrentPasswordUseCase = mock<IsCurrentPasswordUseCase>()
    private val getPasswordStrengthUseCase = mock<GetPasswordStrengthUseCase>()
    private val isMultiFactorAuthEnabledUseCase = mock<IsMultiFactorAuthEnabledUseCase>()
    private val changePasswordUseCase = mock<ChangePasswordUseCase>()
    private val changePasswordWith2FAUseCase = mock<ChangePasswordWith2FAUseCase>()
    private val resetPasswordUseCase = mock<ResetPasswordUseCase>()
    private val getRootNodeUseCase = mock<GetRootNodeUseCase>()
    private val getDomainNameUseCase = mock<GetDomainNameUseCase>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()

    @BeforeEach
    fun setUp() {
        whenever(isConnectedToInternetUseCase()).thenReturn(true)
        whenever(getDomainNameUseCase()).thenReturn(DOMAIN)
        underTest = createViewModel(ChangePasswordMode.ChangePassword)
    }

    @AfterEach
    fun tearDown() {
        reset(
            isConnectedToInternetUseCase,
            isCurrentPasswordUseCase,
            getPasswordStrengthUseCase,
            isMultiFactorAuthEnabledUseCase,
            changePasswordUseCase,
            changePasswordWith2FAUseCase,
            resetPasswordUseCase,
            getRootNodeUseCase,
            getDomainNameUseCase,
            snackbarEventQueue,
        )
    }

    private fun createViewModel(mode: ChangePasswordMode) = ChangePasswordViewModel(
        mode = mode,
        isConnectedToInternetUseCase = isConnectedToInternetUseCase,
        isCurrentPasswordUseCase = isCurrentPasswordUseCase,
        getPasswordStrengthUseCase = getPasswordStrengthUseCase,
        isMultiFactorAuthEnabledUseCase = isMultiFactorAuthEnabledUseCase,
        changePasswordUseCase = changePasswordUseCase,
        changePasswordWith2FAUseCase = changePasswordWith2FAUseCase,
        resetPasswordUseCase = resetPasswordUseCase,
        getRootNodeUseCase = getRootNodeUseCase,
        getDomainNameUseCase = getDomainNameUseCase,
        snackbarEventQueue = snackbarEventQueue,
    )

    private suspend fun stubValidPassword() {
        whenever(isCurrentPasswordUseCase(PASSWORD)).thenReturn(false)
        whenever(getPasswordStrengthUseCase(PASSWORD)).thenReturn(PasswordStrength.STRONG)
    }

    @Test
    fun `test that the initial state shows the form without errors`() = runTest {
        underTest.uiState.test {
            val actual = awaitItem()
            assertThat(actual.mode).isEqualTo(ChangePasswordMode.ChangePassword)
            assertThat(actual.passwordStrength).isEqualTo(PasswordStrength.INVALID)
            assertThat(actual.isCurrentPassword).isFalse()
            assertThat(actual.passwordError).isNull()
            assertThat(actual.confirmPasswordError).isNull()
            assertThat(actual.step).isEqualTo(ChangePasswordStep.Form)
            assertThat(actual.resultEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
        }
    }

    @Test
    fun `test that onPasswordChanged sets the strength from the use case`() = runTest {
        stubValidPassword()

        underTest.uiState.test {
            awaitItem()
            underTest.onPasswordChanged(PASSWORD)

            val actual = awaitState { it.passwordStrength != PasswordStrength.INVALID }
            assertThat(actual.passwordStrength).isEqualTo(PasswordStrength.STRONG)
            assertThat(actual.isCurrentPassword).isFalse()
        }
    }

    @Test
    fun `test that onPasswordChanged ignores the strength of a previous password when the check of the new password ends first`() =
        runTest {
            whenever(getPasswordStrengthUseCase(OTHER_PASSWORD)).doSuspendableAnswer {
                delay(REQUEST_DELAY_MILLIS)
                PasswordStrength.STRONG
            }
            whenever(isCurrentPasswordUseCase(any())).thenReturn(false)
            whenever(getPasswordStrengthUseCase(PASSWORD)).thenReturn(PasswordStrength.WEAK)

            underTest.uiState.test {
                awaitItem()
                underTest.onPasswordChanged(OTHER_PASSWORD)
                underTest.onPasswordChanged(PASSWORD)

                assertThat(awaitState { it.passwordStrength != PasswordStrength.INVALID }.passwordStrength)
                    .isEqualTo(PasswordStrength.WEAK)
                advanceUntilIdle()
                expectNoEvents()
            }
            verify(isCurrentPasswordUseCase, never()).invoke(OTHER_PASSWORD)
        }

    @Test
    fun `test that onPasswordChanged sets very weak without a request when the password has 4 characters or fewer`() =
        runTest {
            underTest.uiState.test {
                awaitItem()
                underTest.onPasswordChanged("abcd")

                val actual = awaitState { it.passwordStrength != PasswordStrength.INVALID }
                assertThat(actual.passwordStrength).isEqualTo(PasswordStrength.VERY_WEAK)
            }
            verifyNoInteractions(getPasswordStrengthUseCase, isCurrentPasswordUseCase)
        }

    @Test
    fun `test that onPasswordChanged sets invalid strength when the password is blank`() =
        runTest {
            stubValidPassword()

            underTest.uiState.test {
                awaitItem()
                underTest.onPasswordChanged(PASSWORD)
                awaitState { it.passwordStrength == PasswordStrength.STRONG }
                underTest.onPasswordChanged(" ")

                val actual = awaitState { it.passwordStrength == PasswordStrength.INVALID }
                assertThat(actual.isCurrentPassword).isFalse()
            }
        }

    @Test
    fun `test that onPasswordChanged sets isCurrentPassword when the password is the current password`() =
        runTest {
            whenever(isCurrentPasswordUseCase(PASSWORD)).thenReturn(true)
            whenever(getPasswordStrengthUseCase(PASSWORD)).thenReturn(PasswordStrength.GOOD)

            underTest.uiState.test {
                awaitItem()
                underTest.onPasswordChanged(PASSWORD)

                assertThat(awaitState { it.isCurrentPassword }.isCurrentPassword).isTrue()
            }
        }

    @Test
    fun `test that onPasswordChanged removes the password error`() = runTest {
        stubValidPassword()

        underTest.uiState.test {
            awaitItem()
            underTest.onPasswordFocusLost("")
            awaitState { it.passwordError == PasswordError.Empty }
            underTest.onPasswordChanged(PASSWORD)

            assertThat(awaitState { it.passwordError == null }.passwordError).isNull()
        }
    }

    @Test
    fun `test that onPasswordFocusLost sets the empty error when the password is empty`() =
        runTest {
            underTest.uiState.test {
                awaitItem()
                underTest.onPasswordFocusLost("")

                assertThat(awaitState { it.passwordError != null }.passwordError)
                    .isEqualTo(PasswordError.Empty)
            }
        }

    @Test
    fun `test that onPasswordFocusLost sets the same as current error when the password is the current password`() =
        runTest {
            whenever(isCurrentPasswordUseCase(PASSWORD)).thenReturn(true)

            underTest.uiState.test {
                awaitItem()
                underTest.onPasswordFocusLost(PASSWORD)

                assertThat(awaitState { it.passwordError != null }.passwordError)
                    .isEqualTo(PasswordError.SameAsCurrent)
            }
        }

    @Test
    fun `test that onPasswordFocusLost sets the too weak error when the password is very weak`() =
        runTest {
            whenever(isCurrentPasswordUseCase(PASSWORD)).thenReturn(false)
            whenever(getPasswordStrengthUseCase(PASSWORD)).thenReturn(PasswordStrength.VERY_WEAK)

            underTest.uiState.test {
                awaitItem()
                underTest.onPasswordFocusLost(PASSWORD)

                assertThat(awaitState { it.passwordError != null }.passwordError)
                    .isEqualTo(PasswordError.TooWeak)
            }
        }

    @Test
    fun `test that onPasswordFocusLost does not validate when the mode is park account`() =
        runTest {
            underTest = createViewModel(ChangePasswordMode.ParkAccount(LINK))

            underTest.uiState.test {
                awaitItem()
                underTest.onPasswordFocusLost("")
                expectNoEvents()
            }
        }

    @Test
    fun `test that onConfirmPasswordChanged removes the confirm password error`() = runTest {
        stubValidPassword()

        underTest.uiState.test {
            awaitItem()
            underTest.onSubmit(PASSWORD, "", isTermsAccepted = true)
            awaitState { it.confirmPasswordError == ConfirmPasswordError.Empty }
            underTest.onConfirmPasswordChanged()

            assertThat(awaitState { it.confirmPasswordError == null }.confirmPasswordError)
                .isNull()
        }
    }

    @Test
    fun `test that onSubmit shows the no connection message when the device is offline`() =
        runTest {
            whenever(isConnectedToInternetUseCase()).thenReturn(false)

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)
                expectNoEvents()
            }
            verify(snackbarEventQueue).queueMessage(sharedR.string.error_server_connection_problem)
            verifyNoInteractions(changePasswordUseCase, isMultiFactorAuthEnabledUseCase)
        }

    @Test
    fun `test that onSubmit shows the terms message when the user did not accept the terms`() =
        runTest {
            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = false)
                expectNoEvents()
            }
            verify(snackbarEventQueue).queueMessage(
                sharedR.string.settings_change_password_terms_not_accepted_message
            )
            verifyNoInteractions(changePasswordUseCase, isMultiFactorAuthEnabledUseCase)
        }

    @Test
    fun `test that onSubmit sets the mismatch error when the confirmed password is different`() =
        runTest {
            stubValidPassword()

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, "other", isTermsAccepted = true)

                val actual = awaitState { it.confirmPasswordError != null }
                assertThat(actual.confirmPasswordError).isEqualTo(ConfirmPasswordError.Mismatch)
                assertThat(actual.passwordError).isNull()
            }
            verifyNoInteractions(changePasswordUseCase, isMultiFactorAuthEnabledUseCase)
        }

    @Test
    fun `test that onSubmit sets both errors when both fields are empty`() = runTest {
        underTest.uiState.test {
            awaitItem()
            underTest.onSubmit("", "", isTermsAccepted = true)

            val actual = awaitState { it.passwordError != null && it.confirmPasswordError != null }
            assertThat(actual.passwordError).isEqualTo(PasswordError.Empty)
            assertThat(actual.confirmPasswordError).isEqualTo(ConfirmPasswordError.Empty)
        }
    }

    @Test
    fun `test that onSubmit changes the password and sends the result when two-factor authentication is disabled`() =
        runTest {
            stubValidPassword()
            whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(false)
            whenever(changePasswordUseCase(PASSWORD)).thenReturn(true)

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)

                val actual = awaitState { it.resultEvent is StateEventWithContentTriggered }
                assertThat((actual.resultEvent as StateEventWithContentTriggered).content)
                    .isEqualTo(ChangePasswordResult.PasswordChanged)
            }
            verify(snackbarEventQueue).queueMessage(
                sharedR.string.settings_change_password_success_message
            )
        }

    @Test
    fun `test that onSubmit changes the password once when it is called again during the password checks`() =
        runTest {
            whenever(isCurrentPasswordUseCase(PASSWORD)).doSuspendableAnswer {
                delay(REQUEST_DELAY_MILLIS)
                false
            }
            whenever(getPasswordStrengthUseCase(PASSWORD)).thenReturn(PasswordStrength.STRONG)
            whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(false)
            whenever(changePasswordUseCase(PASSWORD)).thenReturn(true)

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)

                awaitState { it.resultEvent is StateEventWithContentTriggered }
            }
            verify(changePasswordUseCase).invoke(PASSWORD)
        }

    @Test
    fun `test that onSubmit shows the error and returns to the form when the change fails`() =
        runTest {
            stubValidPassword()
            whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(false)
            whenever(changePasswordUseCase(PASSWORD)).doSuspendableAnswer {
                delay(REQUEST_DELAY_MILLIS)
                throw MegaException(-1, null)
            }

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)

                awaitState { it.step == ChangePasswordStep.Saving }
                val actual = awaitState { it.step == ChangePasswordStep.Form }
                assertThat(actual.resultEvent).isInstanceOf(StateEventWithContentConsumed::class.java)
            }
            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
        }

    @Test
    fun `test that onSubmit shows the error when the change returns false`() = runTest {
        stubValidPassword()
        whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(false)
        whenever(changePasswordUseCase(PASSWORD)).doSuspendableAnswer {
            delay(REQUEST_DELAY_MILLIS)
            false
        }

        underTest.uiState.test {
            awaitItem()
            underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)

            awaitState { it.step == ChangePasswordStep.Saving }
            awaitState { it.step == ChangePasswordStep.Form }
        }
        verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
    }

    @Test
    fun `test that onSubmit shows the two-factor authentication step when it is enabled`() =
        runTest {
            stubValidPassword()
            whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(true)

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)

                val actual = awaitState { it.step is ChangePasswordStep.TwoFactorAuthentication }
                assertThat(actual.step).isEqualTo(
                    ChangePasswordStep.TwoFactorAuthentication(
                        isPinError = false,
                        isVerifying = false,
                        recoveryUrl = "https://$DOMAIN/recovery",
                    )
                )
            }
            verify(changePasswordUseCase, never()).invoke(any())
        }

    @Test
    fun `test that onTwoFactorPinChanged changes the password when the code is complete`() =
        runTest {
            stubValidPassword()
            whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(true)
            whenever(changePasswordWith2FAUseCase(PASSWORD, PIN)).thenReturn(true)

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)
                awaitState { it.step is ChangePasswordStep.TwoFactorAuthentication }
                underTest.onTwoFactorPinChanged(PASSWORD, PIN)

                val actual = awaitState { it.resultEvent is StateEventWithContentTriggered }
                assertThat((actual.resultEvent as StateEventWithContentTriggered).content)
                    .isEqualTo(ChangePasswordResult.PasswordChanged)
            }
            verify(changePasswordWith2FAUseCase).invoke(PASSWORD, PIN)
        }

    @Test
    fun `test that onTwoFactorPinChanged does not verify when the code is not complete`() =
        runTest {
            stubValidPassword()
            whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(true)

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)
                awaitState { it.step is ChangePasswordStep.TwoFactorAuthentication }
                underTest.onTwoFactorPinChanged(PASSWORD, "12345")
                expectNoEvents()
            }
            verifyNoInteractions(changePasswordWith2FAUseCase)
        }

    @Test
    fun `test that onTwoFactorPinChanged sets the pin error when the code is wrong`() = runTest {
        stubValidPassword()
        whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(true)
        whenever(changePasswordWith2FAUseCase(PASSWORD, PIN))
            .thenAnswer { throw WrongMultiFactorAuthPinException(-26) }

        underTest.uiState.test {
            awaitItem()
            underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)
            awaitState { it.step is ChangePasswordStep.TwoFactorAuthentication }
            underTest.onTwoFactorPinChanged(PASSWORD, PIN)

            val actual = awaitState {
                (it.step as? ChangePasswordStep.TwoFactorAuthentication)?.isPinError == true
            }
            assertThat((actual.step as ChangePasswordStep.TwoFactorAuthentication).isVerifying)
                .isFalse()
        }
        verifyNoInteractions(snackbarEventQueue)
    }

    @Test
    fun `test that onTwoFactorPinChanged removes the pin error when the user edits the code`() =
        runTest {
            stubValidPassword()
            whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(true)
            whenever(changePasswordWith2FAUseCase(PASSWORD, PIN))
                .thenAnswer { throw WrongMultiFactorAuthPinException(-26) }

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)
                awaitState { it.step is ChangePasswordStep.TwoFactorAuthentication }
                underTest.onTwoFactorPinChanged(PASSWORD, PIN)
                awaitState {
                    (it.step as? ChangePasswordStep.TwoFactorAuthentication)?.isPinError == true
                }
                underTest.onTwoFactorPinChanged(PASSWORD, "1")

                awaitState {
                    (it.step as? ChangePasswordStep.TwoFactorAuthentication)?.isPinError == false
                }
            }
        }

    @Test
    fun `test that onTwoFactorPinChanged shows the error and returns to the form when the change fails`() =
        runTest {
            stubValidPassword()
            whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(true)
            whenever(changePasswordWith2FAUseCase(PASSWORD, PIN))
                .thenAnswer { throw MegaException(-1, null) }

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)
                awaitState { it.step is ChangePasswordStep.TwoFactorAuthentication }
                underTest.onTwoFactorPinChanged(PASSWORD, PIN)

                awaitState { it.step == ChangePasswordStep.Form }
            }
            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
        }

    @Test
    fun `test that onTwoFactorAuthenticationDismissed returns to the form`() = runTest {
        stubValidPassword()
        whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(true)

        underTest.uiState.test {
            awaitItem()
            underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)
            awaitState { it.step is ChangePasswordStep.TwoFactorAuthentication }
            underTest.onTwoFactorAuthenticationDismissed()

            awaitState { it.step == ChangePasswordStep.Form }
        }
    }

    @Test
    fun `test that onSubmit asks for the park account confirmation without the terms and the password checks`() =
        runTest {
            underTest = createViewModel(ChangePasswordMode.ParkAccount(LINK))

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = false)

                awaitState { it.step == ChangePasswordStep.ParkAccountConfirmation }
            }
            verifyNoInteractions(isCurrentPasswordUseCase, resetPasswordUseCase)
        }

    @ParameterizedTest(name = "isLoggedIn {0}")
    @EnumSource(LoggedIn::class)
    fun `test that onParkAccountConfirmed resets the password and sends the result`(
        loggedIn: LoggedIn,
    ) = runTest {
        underTest = createViewModel(ChangePasswordMode.ParkAccount(LINK))
        whenever(resetPasswordUseCase(LINK, PASSWORD, null)).thenReturn(true)
        whenever(getRootNodeUseCase()).thenReturn(
            if (loggedIn == LoggedIn.Yes) mock<FolderNode>() else null
        )

        underTest.uiState.test {
            awaitItem()
            underTest.onParkAccountConfirmed(PASSWORD)

            val actual = awaitState { it.resultEvent is StateEventWithContentTriggered }
            assertThat((actual.resultEvent as StateEventWithContentTriggered).content)
                .isEqualTo(ChangePasswordResult.AccountParked(isLoggedIn = loggedIn == LoggedIn.Yes))
        }
    }

    @Test
    fun `test that onParkAccountConfirmed shows the error and returns to the form when the reset fails`() =
        runTest {
            underTest = createViewModel(ChangePasswordMode.ParkAccount(LINK))
            whenever(resetPasswordUseCase(anyOrNull(), any(), anyOrNull())).doSuspendableAnswer {
                delay(REQUEST_DELAY_MILLIS)
                throw MegaException(-1, null)
            }

            underTest.uiState.test {
                awaitItem()
                underTest.onParkAccountConfirmed(PASSWORD)

                awaitState { it.step == ChangePasswordStep.Saving }
                awaitState { it.step == ChangePasswordStep.Form }
            }
            verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
        }

    @Test
    fun `test that onParkAccountConfirmationDismissed returns to the form`() = runTest {
        underTest = createViewModel(ChangePasswordMode.ParkAccount(LINK))

        underTest.uiState.test {
            awaitItem()
            underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = false)
            awaitState { it.step == ChangePasswordStep.ParkAccountConfirmation }
            underTest.onParkAccountConfirmationDismissed()

            awaitState { it.step == ChangePasswordStep.Form }
        }
    }

    @Test
    fun `test that onResultEventConsumed consumes the result event`() = runTest {
        stubValidPassword()
        whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(false)
        whenever(changePasswordUseCase(PASSWORD)).thenReturn(true)

        underTest.uiState.test {
            awaitItem()
            underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)
            awaitState { it.resultEvent is StateEventWithContentTriggered }
            underTest.onResultEventConsumed()

            awaitState { it.resultEvent is StateEventWithContentConsumed }
        }
    }

    @Test
    fun `test that uiState keeps the two-factor authentication step when it is collected again after the stop timeout`() =
        runTest {
            stubValidPassword()
            whenever(isMultiFactorAuthEnabledUseCase()).thenReturn(true)

            underTest.uiState.test {
                awaitItem()
                underTest.onSubmit(PASSWORD, PASSWORD, isTermsAccepted = true)
                awaitState { it.step is ChangePasswordStep.TwoFactorAuthentication }
            }
            advanceTimeBy(UI_STATE_STOP_TIMEOUT_MILLIS + 1)

            underTest.uiState.test {
                assertThat(awaitItem().step)
                    .isInstanceOf(ChangePasswordStep.TwoFactorAuthentication::class.java)
                expectNoEvents()
            }
        }

    @Test
    fun `test that uiState keeps the strength and the field errors when it is collected again after the stop timeout`() =
        runTest {
            stubValidPassword()

            underTest.uiState.test {
                awaitItem()
                underTest.onPasswordChanged(PASSWORD)
                awaitState { it.passwordStrength == PasswordStrength.STRONG }
                underTest.onSubmit(PASSWORD, "other", isTermsAccepted = true)
                awaitState { it.confirmPasswordError != null }
            }
            advanceTimeBy(UI_STATE_STOP_TIMEOUT_MILLIS + 1)

            underTest.uiState.test {
                val actual = awaitItem()
                assertThat(actual.passwordStrength).isEqualTo(PasswordStrength.STRONG)
                assertThat(actual.confirmPasswordError).isEqualTo(ConfirmPasswordError.Mismatch)
                expectNoEvents()
            }
        }

    @Test
    fun `test that toString of the park account mode does not contain the link`() {
        assertThat(ChangePasswordMode.ParkAccount(LINK).toString()).doesNotContain(LINK)
    }

    private suspend fun ReceiveTurbine<ChangePasswordUiState>.awaitState(
        predicate: (ChangePasswordUiState) -> Boolean,
    ): ChangePasswordUiState {
        var item = awaitItem()
        while (!predicate(item)) {
            item = awaitItem()
        }
        return item
    }

    enum class LoggedIn { Yes, No }

    companion object {
        private const val PASSWORD = "Password123!"
        private const val OTHER_PASSWORD = "OtherPassword456!"
        private const val UI_STATE_STOP_TIMEOUT_MILLIS = 5_000L
        private const val REQUEST_DELAY_MILLIS = 1_000L
        private const val PIN = "123456"
        private const val LINK = "https://mega.nz/#recover_link"
        private const val DOMAIN = "mega.app"
    }
}
