package mega.privacy.android.domain.entity.login

/**
 * Progress of an account switch.
 */
sealed interface AccountSwitchStatus {

    /**
     * Progress of the login to the account that the app signs in to.
     *
     * @property status Status of the login.
     */
    data class Login(val status: LoginStatus) : AccountSwitchStatus

    /**
     * The local logout or the login to the account to switch to failed, so the app logs in to the
     * previous account again. [Login] statuses of that login follow.
     */
    data object ReturningToPreviousAccount : AccountSwitchStatus
}
