package mega.privacy.android.feature.auth.presentation.login.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.account.AccountSession
import mega.privacy.android.feature.auth.presentation.login.model.LoginError
import mega.privacy.android.feature.auth.presentation.login.model.LoginViewState
import mega.privacy.android.feature.auth.presentation.login.model.MultiFactorAuthState

/**
 * Screenshot tests for [NewLoginView], covering the login form, the empty field errors, the
 * 2FA step after a wrong code and the add account mode without the sign-up link.
 */
class NewLoginViewScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun NewLoginViewForm() {
        Content(
            LoginViewState(
                isLoginRequired = true,
                accountSession = AccountSession(email = "john.doe@example.com"),
                password = "Password",
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun NewLoginViewEmptyFields() {
        Content(
            LoginViewState(
                isLoginRequired = true,
                emailError = LoginError.EmptyEmail,
                passwordError = LoginError.EmptyPassword,
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun NewLoginViewMultiFactorAuthFailed() {
        Content(
            LoginViewState(
                is2FARequired = true,
                multiFactorAuthState = MultiFactorAuthState.Failed,
            )
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun NewLoginViewAddAccount() {
        Content(
            state = LoginViewState(isLoginRequired = true),
            onCreateAccount = null,
        )
    }

    @Composable
    private fun Content(
        state: LoginViewState,
        onCreateAccount: (() -> Unit)? = {},
    ) {
        AndroidThemeForPreviews {
            NewLoginView(
                state = state,
                onEmailChanged = {},
                onPasswordChanged = {},
                onLoginClicked = {},
                onForgotPassword = {},
                onCreateAccount = onCreateAccount,
                onChangeApiServer = {},
                onSnackbarMessageConsumed = {},
                on2FAChanged = {},
                onLostAuthenticatorDevice = {},
                onBackPressed = {},
                onReportIssue = {},
                onResetAccountBlockedEvent = {},
                onResendVerificationEmail = {},
                onResetResendVerificationEmailEvent = {},
                stopLogin = {},
            )
        }
    }
}
