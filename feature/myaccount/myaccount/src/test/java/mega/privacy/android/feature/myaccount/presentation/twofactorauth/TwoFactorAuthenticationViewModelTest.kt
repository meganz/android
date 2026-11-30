package mega.privacy.android.feature.myaccount.presentation.twofactorauth

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.exception.EnableMultiFactorAuthException
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.usecase.account.ExportRecoveryKeyUseCase
import mega.privacy.android.domain.usecase.auth.EnableMultiFactorAuthUseCase
import mega.privacy.android.domain.usecase.auth.GetMultiFactorAuthCodeUseCase
import mega.privacy.android.domain.usecase.auth.IsMasterKeyExportedUseCase
import mega.privacy.android.domain.usecase.contact.GetCurrentUserEmail
import mega.privacy.android.feature.myaccount.presentation.twofactorauth.model.AuthenticationState
import mega.privacy.android.feature.myaccount.presentation.twofactorauth.model.TwoFactorAuthenticationSeed
import mega.privacy.android.feature.myaccount.presentation.twofactorauth.model.TwoFactorAuthenticationStep
import mega.privacy.android.feature.myaccount.presentation.twofactorauth.model.TwoFactorAuthenticationUiState
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
class TwoFactorAuthenticationViewModelTest {

    private lateinit var underTest: TwoFactorAuthenticationViewModel

    private val getMultiFactorAuthCodeUseCase = mock<GetMultiFactorAuthCodeUseCase>()
    private val getCurrentUserEmail = mock<GetCurrentUserEmail>()
    private val isMasterKeyExportedUseCase = mock<IsMasterKeyExportedUseCase>()
    private val enableMultiFactorAuthUseCase = mock<EnableMultiFactorAuthUseCase>()
    private val exportRecoveryKeyUseCase = mock<ExportRecoveryKeyUseCase>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()

    @BeforeEach
    fun setUp() {
        underTest = TwoFactorAuthenticationViewModel(
            getMultiFactorAuthCodeUseCase = getMultiFactorAuthCodeUseCase,
            getCurrentUserEmail = getCurrentUserEmail,
            isMasterKeyExportedUseCase = isMasterKeyExportedUseCase,
            enableMultiFactorAuthUseCase = enableMultiFactorAuthUseCase,
            exportRecoveryKeyUseCase = exportRecoveryKeyUseCase,
            snackbarEventQueue = snackbarEventQueue,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            getMultiFactorAuthCodeUseCase,
            getCurrentUserEmail,
            isMasterKeyExportedUseCase,
            enableMultiFactorAuthUseCase,
            exportRecoveryKeyUseCase,
            snackbarEventQueue,
        )
    }

    private suspend fun stubSeed() {
        whenever(getMultiFactorAuthCodeUseCase()).thenReturn(SEED)
        whenever(getCurrentUserEmail()).thenReturn(EMAIL)
    }

    @Test
    fun `test that the initial state shows the intro step`() = runTest {
        stubSeed()

        underTest.uiState.test {
            val actual = awaitItem()
            assertThat(actual.step).isEqualTo(TwoFactorAuthenticationStep.Intro)
            assertThat(actual.pin).isEmpty()
            assertThat(actual.authenticationState).isEqualTo(AuthenticationState.Fixed)
            assertThat(actual.recoveryKeyExportedEvent).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that the seed is Loaded with 13 groups when the use case returns the seed`() =
        runTest {
            stubSeed()

            underTest.uiState.test {
                val seed = awaitLoadedSeed()
                assertThat(seed.seed).isEqualTo(SEED)
                assertThat(seed.seedGroups).hasSize(13)
                assertThat(seed.seedGroups.first()).isEqualTo("ABCD")
                assertThat(seed.seedGroups.joinToString("")).isEqualTo(SEED)
            }
        }

    @Test
    fun `test that the authenticator url contains the encoded email and the issuer`() = runTest {
        stubSeed()

        underTest.uiState.test {
            assertThat(awaitLoadedSeed().authenticatorUrl)
                .isEqualTo("otpauth://totp/MEGA:abc%40mega.nz?secret=$SEED&issuer=MEGA")
        }
    }

    @Test
    fun `test that the seed is Failed when the use case throws`() = runTest {
        whenever(getMultiFactorAuthCodeUseCase()).thenAnswer { throw MegaException(-1, null) }

        underTest.uiState.test {
            assertThat(awaitSeed { it !is TwoFactorAuthenticationSeed.Loading })
                .isEqualTo(TwoFactorAuthenticationSeed.Failed)
        }
    }

    @Test
    fun `test that the seed is requested once when the state is collected again`() = runTest {
        stubSeed()

        underTest.uiState.test { awaitLoadedSeed() }
        underTest.uiState.test { awaitLoadedSeed() }

        verify(getMultiFactorAuthCodeUseCase, times(1)).invoke()
    }

    @Test
    fun `test that the loaded seed does not show the seed in toString`() {
        val seed = TwoFactorAuthenticationSeed.Loaded(
            seed = SEED,
            seedGroups = persistentListOf(),
            authenticatorUrl = "otpauth://totp/MEGA:x?secret=$SEED&issuer=MEGA",
        )

        assertThat(seed.toString()).doesNotContain(SEED)
    }

    @Test
    fun `test that isMasterKeyExported is true when the use case returns true`() = runTest {
        stubSeed()
        whenever(isMasterKeyExportedUseCase()).thenReturn(true)

        underTest.uiState.test {
            var actual = awaitItem()
            while (!actual.isMasterKeyExported) actual = awaitItem()
            assertThat(actual.isMasterKeyExported).isTrue()
        }
    }

    @Test
    fun `test that isMasterKeyExported is false when the use case throws`() = runTest {
        stubSeed()
        whenever(isMasterKeyExportedUseCase()).thenAnswer { throw MegaException(-1, null) }

        underTest.uiState.test {
            awaitLoadedSeed()
            assertThat(underTest.uiState.value.isMasterKeyExported).isFalse()
        }
    }

    @Test
    fun `test that onBeginSetup opens the setup step when the seed is loaded`() = runTest {
        stubSeed()

        underTest.uiState.test {
            awaitLoadedSeed()
            underTest.onBeginSetup()
            assertThat(awaitStep(TwoFactorAuthenticationStep.Setup).step)
                .isEqualTo(TwoFactorAuthenticationStep.Setup)
        }
    }

    @Test
    fun `test that onBeginSetup shows an error and stays on the intro step when the seed failed`() =
        runTest {
            whenever(getMultiFactorAuthCodeUseCase()).thenAnswer { throw MegaException(-1, null) }

            underTest.uiState.test {
                awaitSeed { it is TwoFactorAuthenticationSeed.Failed }
                underTest.onBeginSetup()
                assertThat(underTest.uiState.value.step).isEqualTo(TwoFactorAuthenticationStep.Intro)
            }
            verify(snackbarEventQueue).queueMessage(sharedR.string.settings_2fa_seed_error_message)
        }

    @Test
    fun `test that onSetupCompleted opens the verify step`() = runTest {
        stubSeed()

        underTest.uiState.test {
            openVerifyStep()
            assertThat(expectMostRecentItem().step).isEqualTo(TwoFactorAuthenticationStep.Verify)
        }
    }

    @Test
    fun `test that onPreviousStep returns from setup to intro`() = runTest {
        stubSeed()

        underTest.uiState.test {
            awaitLoadedSeed()
            underTest.onBeginSetup()
            underTest.onPreviousStep()
            assertThat(expectMostRecentItem().step).isEqualTo(TwoFactorAuthenticationStep.Intro)
        }
    }

    @Test
    fun `test that onPreviousStep returns from verify to setup and removes the code`() = runTest {
        stubSeed()

        underTest.uiState.test {
            openVerifyStep()
            underTest.onPinChanged("123")
            underTest.onPreviousStep()
            val actual = expectMostRecentItem()
            assertThat(actual.step).isEqualTo(TwoFactorAuthenticationStep.Setup)
            assertThat(actual.pin).isEmpty()
        }
    }

    @Test
    fun `test that onPinChanged keeps the digits only and does not enable 2FA for a partial code`() =
        runTest {
            stubSeed()

            underTest.uiState.test {
                openVerifyStep()
                underTest.onPinChanged("1a2b3")
                assertThat(expectMostRecentItem().pin).isEqualTo("123")
            }
            verifyNoInteractions(enableMultiFactorAuthUseCase)
        }

    @Test
    fun `test that a full code enables 2FA and opens the completed step when the code is correct`() =
        runTest {
            stubSeed()
            whenever(enableMultiFactorAuthUseCase(PIN)).thenReturn(true)

            underTest.uiState.test {
                openVerifyStep()
                underTest.onPinChanged(PIN)
                val actual = awaitStep(TwoFactorAuthenticationStep.Completed)
                assertThat(actual.authenticationState).isEqualTo(AuthenticationState.Passed)
            }
            verify(enableMultiFactorAuthUseCase).invoke(PIN)
        }

    @Test
    fun `test that the authentication state is Failed when the code is wrong`() = runTest {
        stubSeed()
        whenever(enableMultiFactorAuthUseCase(any())).thenAnswer {
            throw EnableMultiFactorAuthException(errorCode = -26)
        }

        underTest.uiState.test {
            openVerifyStep()
            underTest.onPinChanged(PIN)
            val actual = expectMostRecentItem()
            assertThat(actual.authenticationState).isEqualTo(AuthenticationState.Failed)
            assertThat(actual.step).isEqualTo(TwoFactorAuthenticationStep.Verify)
        }
        verify(snackbarEventQueue, never())
            .queueMessage(sharedR.string.settings_2fa_enable_error_message)
    }

    @Test
    fun `test that the authentication state is Error and a snackbar is shown when the request fails`() =
        runTest {
            stubSeed()
            whenever(enableMultiFactorAuthUseCase(any())).thenAnswer {
                throw MegaException(errorCode = -1, errorString = null)
            }

            underTest.uiState.test {
                openVerifyStep()
                underTest.onPinChanged(PIN)
                assertThat(expectMostRecentItem().authenticationState)
                    .isEqualTo(AuthenticationState.Error)
            }
            verify(snackbarEventQueue).queueMessage(sharedR.string.settings_2fa_enable_error_message)
        }

    @Test
    fun `test that editing the code after a wrong code removes the error`() = runTest {
        stubSeed()
        whenever(enableMultiFactorAuthUseCase(any())).thenAnswer {
            throw EnableMultiFactorAuthException(errorCode = -26)
        }

        underTest.uiState.test {
            openVerifyStep()
            underTest.onPinChanged(PIN)
            underTest.onPinChanged("12345")
            val actual = expectMostRecentItem()
            assertThat(actual.authenticationState).isEqualTo(AuthenticationState.Fixed)
            assertThat(actual.pin).isEqualTo("12345")
        }
    }

    @Test
    fun `test that onPreviousStep does not leave the completed step`() = runTest {
        stubSeed()
        whenever(enableMultiFactorAuthUseCase(PIN)).thenReturn(true)

        underTest.uiState.test {
            openVerifyStep()
            underTest.onPinChanged(PIN)
            awaitStep(TwoFactorAuthenticationStep.Completed)
            underTest.onPreviousStep()
            assertThat(underTest.uiState.value.step)
                .isEqualTo(TwoFactorAuthenticationStep.Completed)
        }
    }

    @Test
    fun `test that exportRecoveryKey sends the exported event and a snackbar when the export succeeds`() =
        runTest {
            stubSeed()
            whenever(exportRecoveryKeyUseCase(URI)).thenReturn(true)

            underTest.uiState.test {
                awaitLoadedSeed()
                underTest.exportRecoveryKey(URI)
                assertThat(expectMostRecentItem().recoveryKeyExportedEvent).isEqualTo(triggered)
            }
            verify(snackbarEventQueue)
                .queueMessage(sharedR.string.settings_2fa_recovery_key_saved_message)
        }

    @Test
    fun `test that exportRecoveryKey shows an error when the export fails`() = runTest {
        stubSeed()
        whenever(exportRecoveryKeyUseCase(URI)).thenReturn(false)

        underTest.uiState.test {
            awaitLoadedSeed()
            underTest.exportRecoveryKey(URI)
            assertThat(underTest.uiState.value.recoveryKeyExportedEvent).isEqualTo(consumed)
        }
        verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
    }

    @Test
    fun `test that exportRecoveryKey shows an error when the use case throws`() = runTest {
        stubSeed()
        whenever(exportRecoveryKeyUseCase(URI)).thenAnswer { throw RuntimeException() }

        underTest.exportRecoveryKey(URI)

        verify(snackbarEventQueue).queueMessage(sharedR.string.general_text_error)
    }

    @Test
    fun `test that onRecoveryKeyExportedEventConsumed consumes the event`() = runTest {
        stubSeed()
        whenever(exportRecoveryKeyUseCase(URI)).thenReturn(true)

        underTest.uiState.test {
            awaitLoadedSeed()
            underTest.exportRecoveryKey(URI)
            underTest.onRecoveryKeyExportedEventConsumed()
            assertThat(expectMostRecentItem().recoveryKeyExportedEvent).isEqualTo(consumed)
        }
    }

    @Test
    fun `test that onSeedCopied shows the copied snackbar`() = runTest {
        underTest.onSeedCopied()

        verify(snackbarEventQueue).queueMessage(sharedR.string.settings_2fa_seed_copied_message)
    }

    private suspend fun ReceiveTurbine<TwoFactorAuthenticationUiState>.openVerifyStep() {
        awaitLoadedSeed()
        underTest.onBeginSetup()
        underTest.onSetupCompleted()
    }

    private suspend fun ReceiveTurbine<TwoFactorAuthenticationUiState>.awaitStep(
        step: TwoFactorAuthenticationStep,
    ): TwoFactorAuthenticationUiState {
        var item = awaitItem()
        while (item.step != step) item = awaitItem()
        return item
    }

    private suspend fun ReceiveTurbine<TwoFactorAuthenticationUiState>.awaitSeed(
        predicate: (TwoFactorAuthenticationSeed) -> Boolean,
    ): TwoFactorAuthenticationSeed {
        var item = awaitItem()
        while (!predicate(item.seed)) item = awaitItem()
        return item.seed
    }

    private suspend fun ReceiveTurbine<TwoFactorAuthenticationUiState>.awaitLoadedSeed() =
        awaitSeed { it is TwoFactorAuthenticationSeed.Loaded } as TwoFactorAuthenticationSeed.Loaded

    companion object {
        private const val SEED = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567ABCDEFGHIJKLMNOPQRST"
        private const val EMAIL = "abc@mega.nz"
        private const val PIN = "123456"
        private const val URI = "content://recovery_key"
    }
}
