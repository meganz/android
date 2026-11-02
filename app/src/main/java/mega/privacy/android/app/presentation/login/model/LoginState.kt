package mega.privacy.android.app.presentation.login.model

import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import mega.privacy.android.domain.entity.ThemeMode
import mega.privacy.android.feature.auth.presentation.login.model.LoginViewState


/**
 * Data class defining the state of [mega.privacy.android.app.presentation.login.LoginFragment].
 *
 * @property intentState                [LoginIntentState]
 * @property viewState                  [LoginViewState] that the login view reads.
 * @property isAccountConfirmed         True if account is confirmed after creation, false otherwise.
 * @property temporalEmail              Temporal email used for account creation.
 * @property ongoingTransfersExist      True if exist ongoing transfers, false if not. Null if pending to check.
 * @property isPendingToShowFragment    [LoginScreen] if pending, null otherwise.
 * @property themeMode                 [ThemeMode] of the app.
 * @property checkRecoveryKeyEvent
 * @property openUrlEvent
 * @property savePasswordCredentialEvent Event to offer saving the credentials of a successful
 *                                       password login to the user's password manager.
 * @property isCredentialManagerEnabled Whether the Credential Manager feature flag is enabled.
 * @property miscFlagLoaded
 * @property recoveryKeyLink
 */
data class LoginState(
    val intentState: LoginIntentState? = null,
    val viewState: LoginViewState = LoginViewState(),
    val isAccountConfirmed: Boolean = false,
    val temporalEmail: String? = null,
    val ongoingTransfersExist: Boolean? = null,
    val isPendingToShowFragment: StateEventWithContent<LoginScreen> = consumed(),
    val themeMode: ThemeMode = ThemeMode.System,
    val checkRecoveryKeyEvent: StateEventWithContent<Result<RkLink>> = consumed(),
    val openUrlEvent: StateEventWithContent<String> = consumed(),
    val savePasswordCredentialEvent: StateEventWithContent<PasswordCredential> = consumed(),
    val isCredentialManagerEnabled: Boolean = false,
    val miscFlagLoaded: Boolean = false,
    val recoveryKeyLink: String? = null,
)
