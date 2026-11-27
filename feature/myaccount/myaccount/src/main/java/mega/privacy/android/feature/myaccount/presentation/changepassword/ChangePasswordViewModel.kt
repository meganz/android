package mega.privacy.android.feature.myaccount.presentation.changepassword

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import mega.privacy.android.core.coroutine.asUiStateFlow
import mega.privacy.android.domain.entity.changepassword.PasswordStrength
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
import timber.log.Timber

/**
 * ViewModel of the Change password screen.
 *
 * The screen keeps the text of the password fields and gives it to each action, so that the
 * ViewModel does not keep the new password.
 */
@HiltViewModel(assistedFactory = ChangePasswordViewModel.Factory::class)
class ChangePasswordViewModel @AssistedInject constructor(
    @Assisted private val mode: ChangePasswordMode,
    private val isConnectedToInternetUseCase: IsConnectedToInternetUseCase,
    private val isCurrentPasswordUseCase: IsCurrentPasswordUseCase,
    private val getPasswordStrengthUseCase: GetPasswordStrengthUseCase,
    private val isMultiFactorAuthEnabledUseCase: IsMultiFactorAuthEnabledUseCase,
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val changePasswordWith2FAUseCase: ChangePasswordWith2FAUseCase,
    private val resetPasswordUseCase: ResetPasswordUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val getDomainNameUseCase: GetDomainNameUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
) : ViewModel() {

    /**
     * Factory that creates a [ChangePasswordViewModel] for a [ChangePasswordMode].
     */
    @AssistedFactory
    interface Factory {
        /**
         * Creates a [ChangePasswordViewModel] that runs the flow of [mode].
         */
        fun create(mode: ChangePasswordMode): ChangePasswordViewModel
    }

    // These values are state, not events: they must survive a restart of the uiState upstream,
    // because the user can leave the app for longer than the stop timeout to get the 2FA code.
    private val passwordCheck = MutableStateFlow(PasswordCheck.Empty)
    private val passwordError = MutableStateFlow<PasswordError?>(null)
    private val confirmPasswordError = MutableStateFlow<ConfirmPasswordError?>(null)
    private val step = MutableStateFlow<ChangePasswordStep>(ChangePasswordStep.Form)
    private val resultEvent =
        MutableStateFlow<StateEventWithContent<ChangePasswordResult>>(consumed())
    private var passwordCheckJob: Job? = null
    private var submitJob: Job? = null

    /**
     * UI state of the screen.
     */
    val uiState: StateFlow<ChangePasswordUiState> by lazy(LazyThreadSafetyMode.NONE) {
        combine(
            passwordCheck,
            passwordError,
            confirmPasswordError,
            step,
            resultEvent,
        ) { passwordCheck, passwordError, confirmPasswordError, step, resultEvent ->
            ChangePasswordUiState(
                mode = mode,
                passwordStrength = passwordCheck.strength,
                isCurrentPassword = passwordCheck.isCurrentPassword,
                passwordError = passwordError,
                confirmPasswordError = confirmPasswordError,
                step = step,
                resultEvent = resultEvent,
            )
        }.asUiStateFlow(viewModelScope, initialUiState())
    }

    private fun initialUiState() = ChangePasswordUiState(
        mode = mode,
        passwordStrength = PasswordStrength.INVALID,
        isCurrentPassword = false,
        passwordError = null,
        confirmPasswordError = null,
        step = ChangePasswordStep.Form,
        resultEvent = consumed(),
    )

    /**
     * Updates the strength of the new password, and removes the error of the field because the
     * user changed it.
     */
    fun onPasswordChanged(password: String) {
        passwordCheckJob?.cancel()
        passwordCheckJob = viewModelScope.launch {
            val check = checkPassword(password)
            ensureActive()
            passwordCheck.value = check
        }
        passwordError.value = null
    }

    /**
     * Removes the error of the confirm password field because the user changed it.
     */
    fun onConfirmPasswordChanged() {
        confirmPasswordError.value = null
    }

    /**
     * Validates the new password when the field loses the focus.
     */
    fun onPasswordFocusLost(password: String) {
        if (mode !is ChangePasswordMode.ChangePassword) return
        viewModelScope.launch {
            passwordError.value = getPasswordError(password)
        }
    }

    /**
     * Validates the fields and starts the flow of the mode when they are valid. A call while an
     * earlier submit is still running is ignored, so that a double tap does not send the request
     * twice.
     *
     * @param isTermsAccepted True if the user accepted that a lost password can cause data loss.
     * The park-account flow does not show this acknowledgement.
     */
    fun onSubmit(password: String, confirmPassword: String, isTermsAccepted: Boolean) {
        if (submitJob?.isActive == true) return
        submitJob = viewModelScope.launch {
            if (!isConnectedToInternetUseCase()) {
                snackbarEventQueue.queueMessage(sharedR.string.error_server_connection_problem)
                return@launch
            }
            if (mode is ChangePasswordMode.ChangePassword && !isTermsAccepted) {
                snackbarEventQueue.queueMessage(
                    sharedR.string.settings_change_password_terms_not_accepted_message
                )
                return@launch
            }
            val newPasswordError = if (mode is ChangePasswordMode.ChangePassword) {
                getPasswordError(password)
            } else {
                null
            }
            val newConfirmPasswordError = getConfirmPasswordError(password, confirmPassword)
            passwordError.value = newPasswordError
            confirmPasswordError.value = newConfirmPasswordError
            if (newPasswordError != null || newConfirmPasswordError != null) return@launch

            when (mode) {
                ChangePasswordMode.ChangePassword -> changePassword(password)
                is ChangePasswordMode.ParkAccount ->
                    step.value = ChangePasswordStep.ParkAccountConfirmation
            }
        }
    }

    /**
     * Parks the account with the new password, after the user confirmed that the data is lost.
     */
    fun onParkAccountConfirmed(password: String) {
        val link = (mode as? ChangePasswordMode.ParkAccount)?.link ?: return
        viewModelScope.launch {
            step.value = ChangePasswordStep.Saving
            runCatching { resetPasswordUseCase(link = link, newPassword = password, masterKey = null) }
                .onSuccess { isSuccess ->
                    if (isSuccess) {
                        val isLoggedIn = runCatching { getRootNodeUseCase() != null }
                            .getOrDefault(false)
                        resultEvent.value =
                            triggered(ChangePasswordResult.AccountParked(isLoggedIn = isLoggedIn))
                    } else {
                        onRequestFailed()
                    }
                }
                .onFailure {
                    Timber.e(it, "Park account failed")
                    onRequestFailed()
                }
        }
    }

    /**
     * Returns to the form because the user did not confirm the park account.
     */
    fun onParkAccountConfirmationDismissed() {
        step.value = ChangePasswordStep.Form
    }

    /**
     * Removes the error of the code and changes the password when the code is complete.
     */
    fun onTwoFactorPinChanged(password: String, pin: String) {
        val twoFactorStep = step.value as? ChangePasswordStep.TwoFactorAuthentication ?: return
        if (twoFactorStep.isVerifying) return
        if (pin.length < MULTI_FACTOR_AUTH_PIN_LENGTH) {
            step.value = twoFactorStep.copy(isPinError = false)
            return
        }
        step.value = twoFactorStep.copy(isPinError = false, isVerifying = true)
        viewModelScope.launch {
            runCatching { changePasswordWith2FAUseCase(password, pin) }
                .onSuccess { isSuccess ->
                    if (isSuccess) onPasswordChanged() else onRequestFailed()
                }
                .onFailure {
                    Timber.e(it, "Change password with 2FA failed")
                    if (it is WrongMultiFactorAuthPinException) {
                        step.value = twoFactorStep.copy(isPinError = true, isVerifying = false)
                    } else {
                        onRequestFailed()
                    }
                }
        }
    }

    /**
     * Returns to the form because the user left the two-factor authentication step.
     */
    fun onTwoFactorAuthenticationDismissed() {
        step.value = ChangePasswordStep.Form
    }

    /**
     * Consumes [ChangePasswordUiState.resultEvent].
     */
    fun onResultEventConsumed() {
        resultEvent.value = consumed()
    }

    private suspend fun changePassword(password: String) {
        step.value = ChangePasswordStep.Saving
        runCatching { isMultiFactorAuthEnabledUseCase() }
            .onSuccess { isEnabled ->
                if (isEnabled) {
                    step.value = ChangePasswordStep.TwoFactorAuthentication(
                        isPinError = false,
                        isVerifying = false,
                        recoveryUrl = "https://${getDomainNameUseCase()}/recovery",
                    )
                } else {
                    runCatching { changePasswordUseCase(password) }
                        .onSuccess { isSuccess ->
                            if (isSuccess) onPasswordChanged() else onRequestFailed()
                        }
                        .onFailure {
                            Timber.e(it, "Change password failed")
                            onRequestFailed()
                        }
                }
            }
            .onFailure {
                Timber.e(it, "Two-factor authentication check failed")
                onRequestFailed()
            }
    }

    private suspend fun onPasswordChanged() {
        snackbarEventQueue.queueMessage(sharedR.string.settings_change_password_success_message)
        resultEvent.value = triggered(ChangePasswordResult.PasswordChanged)
    }

    private suspend fun onRequestFailed() {
        step.value = ChangePasswordStep.Form
        snackbarEventQueue.queueMessage(sharedR.string.general_text_error)
    }

    private suspend fun checkPassword(password: String): PasswordCheck {
        if (password.isBlank()) return PasswordCheck.Empty
        if (password.length <= MIN_PASSWORD_LENGTH_TO_CHECK) {
            return PasswordCheck(strength = PasswordStrength.VERY_WEAK, isCurrentPassword = false)
        }
        val strength = runCatching { getPasswordStrengthUseCase(password) }
            .onFailure {
                currentCoroutineContext().ensureActive()
                Timber.e(it, "Password strength check failed")
            }
            .getOrDefault(PasswordStrength.INVALID)
        return PasswordCheck(strength = strength, isCurrentPassword = isCurrentPassword(password))
    }

    private suspend fun getPasswordError(password: String): PasswordError? = when {
        password.isEmpty() -> PasswordError.Empty
        isCurrentPassword(password) -> PasswordError.SameAsCurrent
        runCatching { getPasswordStrengthUseCase(password) }
            .getOrDefault(PasswordStrength.INVALID) <= PasswordStrength.VERY_WEAK -> PasswordError.TooWeak

        else -> null
    }

    private suspend fun isCurrentPassword(password: String): Boolean =
        mode is ChangePasswordMode.ChangePassword &&
                runCatching { isCurrentPasswordUseCase(password) }
                    .onFailure { Timber.e(it, "Current password check failed") }
                    .getOrDefault(false)

    private fun getConfirmPasswordError(
        password: String,
        confirmPassword: String,
    ): ConfirmPasswordError? = when {
        confirmPassword.isBlank() -> ConfirmPasswordError.Empty
        password != confirmPassword -> ConfirmPasswordError.Mismatch
        else -> null
    }

    private data class PasswordCheck(
        val strength: PasswordStrength,
        val isCurrentPassword: Boolean,
    ) {
        companion object {
            val Empty = PasswordCheck(
                strength = PasswordStrength.INVALID,
                isCurrentPassword = false,
            )
        }
    }

    companion object {
        /**
         * The SDK does not grade a password of this length or shorter, so the screen shows it as
         * very weak without a request.
         */
        private const val MIN_PASSWORD_LENGTH_TO_CHECK = 4

        private const val MULTI_FACTOR_AUTH_PIN_LENGTH = 6
    }
}
