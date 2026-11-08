package mega.privacy.android.app.myAccount

/**
 * Result of a request to change the email of the account
 */
sealed interface ChangeEmailRequestResult {

    /**
     * The new email is the same as the current email
     */
    data object SameAsCurrentEmail : ChangeEmailRequestResult

    /**
     * The new email does not have a valid email format
     */
    data object InvalidEmail : ChangeEmailRequestResult

    /**
     * Two-factor authentication (2FA) is enabled, so the user must verify the 2FA code before the
     * email is changed
     *
     * @property newEmail
     */
    data class Requires2FA(val newEmail: String) : ChangeEmailRequestResult

    /**
     * The request to change the email is started. When it completes, the result is set in
     * [MyAccountUiState.changeEmailResult].
     */
    data object Started : ChangeEmailRequestResult
}
