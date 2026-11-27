package mega.privacy.android.feature.myaccount.presentation.changepassword.model

import androidx.compose.runtime.Stable
import de.palm.composestateevents.StateEventWithContent
import mega.privacy.android.domain.entity.changepassword.PasswordStrength

/**
 * UI state of the Change password screen.
 *
 * @property mode The flow that the screen runs.
 * @property passwordStrength Strength of the new password. [PasswordStrength.INVALID] when the
 * field is empty.
 * @property isCurrentPassword True if the new password is the same as the current password.
 * @property passwordError Error of the new password field, or null when the field has no error.
 * @property confirmPasswordError Error of the confirm password field, or null when the field has no
 * error.
 * @property step The step of the flow that the screen shows.
 * @property resultEvent Event sent when the flow completes, so that the screen can leave.
 */
@Stable
data class ChangePasswordUiState(
    val mode: ChangePasswordMode,
    val passwordStrength: PasswordStrength,
    val isCurrentPassword: Boolean,
    val passwordError: PasswordError?,
    val confirmPasswordError: ConfirmPasswordError?,
    val step: ChangePasswordStep,
    val resultEvent: StateEventWithContent<ChangePasswordResult>,
)

/**
 * The flow that the Change password screen runs.
 */
sealed interface ChangePasswordMode {

    /**
     * The signed-in user changes the password. The user must accept that a lost password can cause
     * data loss, and must enter the two-factor authentication code when it is enabled.
     */
    data object ChangePassword : ChangePasswordMode

    /**
     * The user parks the account from a park-account link and sets a new password. The data of the
     * account is lost, so the user must confirm before the reset.
     *
     * @property link The park-account link.
     */
    data class ParkAccount(val link: String) : ChangePasswordMode {
        override fun toString() = "ParkAccount()"
    }
}

/**
 * Step of the Change password flow.
 */
sealed interface ChangePasswordStep {

    /**
     * The user enters the new password.
     */
    data object Form : ChangePasswordStep

    /**
     * The request that changes the password is in progress.
     */
    data object Saving : ChangePasswordStep

    /**
     * The user must confirm that the account is parked and that its data is lost.
     */
    data object ParkAccountConfirmation : ChangePasswordStep

    /**
     * The user must enter the two-factor authentication code before the password changes.
     *
     * @property isPinError True if the code that the user entered is not correct.
     * @property isVerifying True while the code is verified.
     * @property recoveryUrl URL of the help page for a user who lost the authenticator device.
     */
    data class TwoFactorAuthentication(
        val isPinError: Boolean,
        val isVerifying: Boolean,
        val recoveryUrl: String,
    ) : ChangePasswordStep
}

/**
 * Error of the new password field.
 */
enum class PasswordError {
    /**
     * The field is empty.
     */
    Empty,

    /**
     * The new password is the same as the current password.
     */
    SameAsCurrent,

    /**
     * The new password is too weak.
     */
    TooWeak,
}

/**
 * Error of the confirm password field.
 */
enum class ConfirmPasswordError {
    /**
     * The field is empty.
     */
    Empty,

    /**
     * The confirmed password is not the same as the new password.
     */
    Mismatch,
}

/**
 * Result of a completed Change password flow.
 */
sealed interface ChangePasswordResult {

    /**
     * The password of the signed-in user changed.
     */
    data object PasswordChanged : ChangePasswordResult

    /**
     * The account is parked and has the new password.
     *
     * @property isLoggedIn True if a user is signed in on the app.
     */
    data class AccountParked(val isLoggedIn: Boolean) : ChangePasswordResult
}
