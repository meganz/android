package mega.privacy.android.app.presentation.login.model

import android.os.Parcelable
import de.palm.composestateevents.StateEventWithContent
import de.palm.composestateevents.consumed
import kotlinx.parcelize.Parcelize
import mega.privacy.android.domain.entity.account.AccountBlockedType
import mega.privacy.android.domain.entity.account.AccountSession
import mega.privacy.android.domain.exception.LoginException
import mega.privacy.android.feature.auth.presentation.login.model.MultiFactorAuthState

/**
 * State of the login view.
 *
 * @property accountSession                [AccountSession] with the typed email.
 * @property emailError                    [LoginError] of the email, null if none.
 * @property password                      Typed password.
 * @property passwordError                 [LoginError] of the password, null if none.
 * @property is2FARequired                 True if 2FA needs to be requested, false otherwise.
 * @property multiFactorAuthState          [MultiFactorAuthState]
 * @property isLoginRequired               True if should ask for login, false otherwise.
 * @property isLoginInProgress             True if a login is in progress, false otherwise.
 * @property loginException                [LoginException].
 * @property snackbarMessage               Message to show in Snackbar.
 * @property accountBlockedEvent           Event to show the account blocked dialog.
 * @property resendVerificationEmailEvent  Event with the result of resending the verification email.
 */
data class LoginViewState(
    val accountSession: AccountSession? = null,
    val emailError: LoginError? = null,
    val password: String? = null,
    val passwordError: LoginError? = null,
    val is2FARequired: Boolean = false,
    val multiFactorAuthState: MultiFactorAuthState? = null,
    val isLoginRequired: Boolean = false,
    val isLoginInProgress: Boolean = false,
    val loginException: LoginException? = null,
    val snackbarMessage: StateEventWithContent<Int> = consumed(),
    val accountBlockedEvent: StateEventWithContent<AccountBlockedUiState> = consumed(),
    val resendVerificationEmailEvent: StateEventWithContent<Boolean> = consumed(),
)

/**
 * Account blocked dialog content.
 *
 * @property type [AccountBlockedType]
 * @property text Text that explains why the account is blocked.
 */
@Parcelize
data class AccountBlockedUiState(
    val type: AccountBlockedType,
    val text: String,
) : Parcelable
