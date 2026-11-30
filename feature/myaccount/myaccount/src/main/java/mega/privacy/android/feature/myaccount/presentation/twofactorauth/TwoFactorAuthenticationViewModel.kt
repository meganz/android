package mega.privacy.android.feature.myaccount.presentation.twofactorauth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEvent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.exception.EnableMultiFactorAuthException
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
import timber.log.Timber
import java.net.URLEncoder
import javax.inject.Inject

/**
 * ViewModel of the flow that enables two-factor authentication.
 *
 * The ViewModel keeps the step of the flow, so that a configuration change does not move the user
 * to another step.
 */
@HiltViewModel
class TwoFactorAuthenticationViewModel @Inject constructor(
    private val getMultiFactorAuthCodeUseCase: GetMultiFactorAuthCodeUseCase,
    private val getCurrentUserEmail: GetCurrentUserEmail,
    private val isMasterKeyExportedUseCase: IsMasterKeyExportedUseCase,
    private val enableMultiFactorAuthUseCase: EnableMultiFactorAuthUseCase,
    private val exportRecoveryKeyUseCase: ExportRecoveryKeyUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
) : ViewModel() {

    private var verification = Verification(
        step = TwoFactorAuthenticationStep.Intro,
        pin = "",
        authenticationState = AuthenticationState.Fixed,
    )
    private val verificationChannel = Channel<Verification>(Channel.CONFLATED)
    private val recoveryKeyExportedEventChannel = Channel<StateEvent>(Channel.BUFFERED)

    /**
     * The seed is requested once, because each request can return a new seed and the user may
     * already have added the first one to the authenticator app.
     */
    private val seed: Deferred<TwoFactorAuthenticationSeed> by lazy(LazyThreadSafetyMode.NONE) {
        viewModelScope.async(start = CoroutineStart.LAZY) { loadSeed() }
    }

    /**
     * UI state of the flow.
     */
    val uiState: StateFlow<TwoFactorAuthenticationUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            verificationChannel.receiveAsFlow().onStart { emit(verification) },
            flow { emit(seed.await()) }.onStart { emit(TwoFactorAuthenticationSeed.Loading) },
            flow { emit(isMasterKeyExported()) }.onStart { emit(false) },
            recoveryKeyExportedEventChannel.receiveAsFlow().onStart { emit(consumed) },
        ) { verification, seed, isMasterKeyExported, recoveryKeyExportedEvent ->
            TwoFactorAuthenticationUiState(
                step = verification.step,
                seed = seed,
                pin = verification.pin,
                authenticationState = verification.authenticationState,
                isMasterKeyExported = isMasterKeyExported,
                recoveryKeyExportedEvent = recoveryKeyExportedEvent,
            )
        }.asUiStateFlow(
            viewModelScope,
            TwoFactorAuthenticationUiState(
                step = verification.step,
                seed = TwoFactorAuthenticationSeed.Loading,
                pin = verification.pin,
                authenticationState = verification.authenticationState,
                isMasterKeyExported = false,
                recoveryKeyExportedEvent = consumed,
            ),
        )
    }

    /**
     * Opens the setup step. If the seed is not available, the user stays on the intro step and
     * sees an error.
     */
    fun onBeginSetup() {
        viewModelScope.launch {
            if (seed.isCompleted && seed.await() is TwoFactorAuthenticationSeed.Failed) {
                snackbarEventQueue.queueMessage(sharedR.string.settings_2fa_seed_error_message)
            } else {
                update { it.copy(step = TwoFactorAuthenticationStep.Setup) }
            }
        }
    }

    /**
     * Opens the step where the user enters the code from the authenticator app.
     */
    fun onSetupCompleted() {
        if (verification.step != TwoFactorAuthenticationStep.Setup) return
        update { it.copy(step = TwoFactorAuthenticationStep.Verify) }
    }

    /**
     * Returns to the previous step of the flow. The code is removed when the user leaves the
     * verify step.
     */
    fun onPreviousStep() {
        when (verification.step) {
            TwoFactorAuthenticationStep.Setup ->
                update { it.copy(step = TwoFactorAuthenticationStep.Intro) }

            TwoFactorAuthenticationStep.Verify -> update {
                Verification(
                    step = TwoFactorAuthenticationStep.Setup,
                    pin = "",
                    authenticationState = AuthenticationState.Fixed,
                )
            }

            TwoFactorAuthenticationStep.Intro,
            TwoFactorAuthenticationStep.Completed,
                -> Unit
        }
    }

    /**
     * Updates the code and enables two-factor authentication when the code has 6 digits.
     */
    fun onPinChanged(pin: String) {
        if (verification.step != TwoFactorAuthenticationStep.Verify) return
        if (verification.authenticationState == AuthenticationState.Checking) return
        val sanitized = pin.filter(Char::isDigit).take(PIN_LENGTH)
        update { it.copy(pin = sanitized, authenticationState = AuthenticationState.Fixed) }
        if (sanitized.length == PIN_LENGTH) {
            enableMultiFactorAuth(sanitized)
        }
    }

    /**
     * Exports the recovery key to the file at [uri].
     */
    fun exportRecoveryKey(uri: String) {
        viewModelScope.launch {
            runCatching { exportRecoveryKeyUseCase(uri) }
                .onFailure { Timber.e(it, "Export of the recovery key failed") }
                .getOrDefault(false)
                .let { isExported ->
                    if (isExported) {
                        snackbarEventQueue.queueMessage(
                            sharedR.string.settings_2fa_recovery_key_saved_message
                        )
                        recoveryKeyExportedEventChannel.send(triggered)
                    } else {
                        snackbarEventQueue.queueMessage(sharedR.string.general_text_error)
                    }
                }
        }
    }

    /**
     * Shows a confirmation that the seed is copied to the clipboard.
     */
    fun onSeedCopied() {
        viewModelScope.launch {
            snackbarEventQueue.queueMessage(sharedR.string.settings_2fa_seed_copied_message)
        }
    }

    /**
     * Consumes [TwoFactorAuthenticationUiState.recoveryKeyExportedEvent].
     */
    fun onRecoveryKeyExportedEventConsumed() {
        recoveryKeyExportedEventChannel.trySend(consumed)
    }

    private fun enableMultiFactorAuth(pin: String) {
        update { it.copy(authenticationState = AuthenticationState.Checking) }
        viewModelScope.launch {
            runCatching { enableMultiFactorAuthUseCase(pin) }
                .onSuccess {
                    update {
                        it.copy(
                            step = TwoFactorAuthenticationStep.Completed,
                            authenticationState = AuthenticationState.Passed,
                        )
                    }
                }
                .onFailure { error ->
                    Timber.e(error, "Enable two-factor authentication failed")
                    if (error is EnableMultiFactorAuthException) {
                        update { it.copy(authenticationState = AuthenticationState.Failed) }
                    } else {
                        update { it.copy(authenticationState = AuthenticationState.Error) }
                        snackbarEventQueue.queueMessage(sharedR.string.settings_2fa_enable_error_message)
                    }
                }
        }
    }

    private suspend fun loadSeed(): TwoFactorAuthenticationSeed {
        val seed = runCatching { getMultiFactorAuthCodeUseCase() }
            .onFailure { Timber.e(it, "Request of the two-factor authentication seed failed") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return TwoFactorAuthenticationSeed.Failed
        val email = runCatching { getCurrentUserEmail() }
            .onFailure { Timber.e(it, "Request of the email failed") }
            .getOrNull()
            .orEmpty()
        return TwoFactorAuthenticationSeed.Loaded(
            seed = seed,
            seedGroups = seed.chunked(SEED_GROUP_LENGTH).take(SEED_GROUP_COUNT).toImmutableList(),
            authenticatorUrl = authenticatorUrl(email = email, seed = seed),
        )
    }

    private suspend fun isMasterKeyExported(): Boolean =
        runCatching { isMasterKeyExportedUseCase() }
            .onFailure { Timber.e(it, "Check of the recovery key export failed") }
            .getOrDefault(false)

    private fun authenticatorUrl(email: String, seed: String): String {
        val label = URLEncoder.encode(email, Charsets.UTF_8.name()).replace("+", "%20")
        return "otpauth://totp/MEGA:$label?secret=$seed&issuer=MEGA"
    }

    private fun update(transform: (Verification) -> Verification) {
        verification = transform(verification)
        verificationChannel.trySend(verification)
    }

    private data class Verification(
        val step: TwoFactorAuthenticationStep,
        val pin: String,
        val authenticationState: AuthenticationState,
    )

    companion object {
        private const val PIN_LENGTH = 6
        private const val SEED_GROUP_LENGTH = 4
        private const val SEED_GROUP_COUNT = 13
    }
}
