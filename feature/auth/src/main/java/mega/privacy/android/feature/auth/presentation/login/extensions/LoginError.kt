package mega.privacy.android.feature.auth.presentation.login.extensions

import mega.privacy.android.feature.auth.presentation.login.model.LoginError
import mega.privacy.android.shared.resources.R as shareR

internal val LoginError.newError: Int
    get() = when (this) {
        LoginError.EmptyEmail,
        LoginError.NotValidEmail,
            -> shareR.string.login_invalid_email_error_message

        LoginError.EmptyPassword -> shareR.string.login_invalid_password_error_message
    }
