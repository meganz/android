package mega.privacy.android.feature.myaccount.presentation.twofactorauth.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEvent
import kotlinx.collections.immutable.ImmutableList

/**
 * UI state of the flow that enables two-factor authentication.
 *
 * @property step The step of the flow that the screen shows.
 * @property seed The seed that the user adds to the authenticator app.
 * @property pin The code that the user entered on the [TwoFactorAuthenticationStep.Verify] step.
 * @property authenticationState The state of the verification of [pin].
 * @property isMasterKeyExported True if the user exported the recovery key before. The
 * [TwoFactorAuthenticationStep.Completed] step lets the user leave without an export only then.
 * @property recoveryKeyExportedEvent Event sent when the recovery key is exported, so that the
 * screen can leave.
 */
@Stable
data class TwoFactorAuthenticationUiState(
    val step: TwoFactorAuthenticationStep,
    val seed: TwoFactorAuthenticationSeed,
    val pin: String,
    val authenticationState: AuthenticationState,
    val isMasterKeyExported: Boolean,
    val recoveryKeyExportedEvent: StateEvent,
)

/**
 * Step of the flow that enables two-factor authentication.
 */
enum class TwoFactorAuthenticationStep {
    /**
     * The screen explains two-factor authentication.
     */
    Intro,

    /**
     * The screen shows the QR code and the seed for the authenticator app.
     */
    Setup,

    /**
     * The user enters the code from the authenticator app.
     */
    Verify,

    /**
     * Two-factor authentication is enabled. The screen asks the user to export the recovery key.
     */
    Completed,
}

/**
 * State of the verification of the code that enables two-factor authentication.
 */
enum class AuthenticationState {
    /**
     * The user edits the code.
     */
    Fixed,

    /**
     * The code is verified.
     */
    Checking,

    /**
     * The code is correct and two-factor authentication is enabled.
     */
    Passed,

    /**
     * The code is not correct.
     */
    Failed,

    /**
     * The verification failed because of an error that is not related to the code.
     */
    Error,
}

/**
 * Seed that the user adds to the authenticator app.
 */
sealed interface TwoFactorAuthenticationSeed {

    /**
     * The seed is requested.
     */
    data object Loading : TwoFactorAuthenticationSeed

    /**
     * The request of the seed failed.
     */
    data object Failed : TwoFactorAuthenticationSeed

    /**
     * The seed is available.
     *
     * @property seed The seed.
     * @property seedGroups The seed in groups of 4 characters, in the order that the screen shows
     * them.
     * @property authenticatorUrl The otpauth URL that the QR code shows and that opens the
     * authenticator app.
     */
    data class Loaded(
        val seed: String,
        val seedGroups: ImmutableList<String>,
        val authenticatorUrl: String,
    ) : TwoFactorAuthenticationSeed {
        override fun toString() = "Loaded()"
    }
}
