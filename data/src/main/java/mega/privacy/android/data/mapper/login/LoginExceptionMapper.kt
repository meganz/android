package mega.privacy.android.data.mapper.login

import mega.privacy.android.data.extensions.toException
import mega.privacy.android.domain.exception.LoginBlockedAccount
import mega.privacy.android.domain.exception.LoginException
import mega.privacy.android.domain.exception.LoginLoggedOutFromOtherLocation
import mega.privacy.android.domain.exception.LoginMultiFactorAuthRequired
import mega.privacy.android.domain.exception.LoginRequireValidation
import mega.privacy.android.domain.exception.LoginTooManyAttempts
import mega.privacy.android.domain.exception.LoginUnknownStatus
import mega.privacy.android.domain.exception.LoginWrongEmailOrPassword
import mega.privacy.android.domain.exception.LoginWrongMultiFactorAuth
import nz.mega.sdk.MegaError
import timber.log.Timber
import javax.inject.Inject

/**
 * Maps the error of a failed login request to the [LoginException] that the login screen shows.
 */
internal class LoginExceptionMapper @Inject constructor() {

    /**
     * @param error The error of the login request. It must not be [MegaError.API_OK].
     * @param methodName Name of the request, stored in [LoginUnknownStatus] for an unknown error.
     */
    operator fun invoke(error: MegaError, methodName: String): LoginException =
        when (error.errorCode) {
            MegaError.API_ESID -> LoginLoggedOutFromOtherLocation()
                .also { Timber.w("Logged out from other location.") }

            MegaError.API_EFAILED, MegaError.API_EEXPIRED -> LoginWrongMultiFactorAuth()
                .also { Timber.w("Wrong 2FA code.") }

            MegaError.API_EMFAREQUIRED -> LoginMultiFactorAuthRequired()
                .also { Timber.w("Require 2FA.") }

            MegaError.API_ENOENT -> LoginWrongEmailOrPassword()
                .also { Timber.w("Wrong email or password") }

            MegaError.API_ETOOMANY -> LoginTooManyAttempts()
                .also { Timber.w("Too many attempts") }

            MegaError.API_EINCOMPLETE -> LoginRequireValidation()
                .also { Timber.w("Account not validated") }

            MegaError.API_EBLOCKED -> LoginBlockedAccount()
                .also { Timber.w("Blocked account") }

            else -> LoginUnknownStatus(error.toException(methodName))
                .also { Timber.w("$methodName error $error") }
        }
}
