package mega.privacy.android.feature.auth.presentation.addaccount

import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.feature.auth.presentation.login.view.NewLoginView
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.AddAccountLoginNavKey

/**
 * Entry of the login screen that adds another account to the account switcher.
 *
 * No sign-up link or Google sign-in button, because the screen adds an existing account.
 * No change API server action, because the current account stays logged in.
 */
fun EntryProviderScope<NavKey>.addAccountLoginScreen(
    navigationHandler: NavigationHandler,
) {
    entry<AddAccountLoginNavKey> {
        val viewModel = hiltViewModel<AddAccountLoginViewModel>()
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        NewLoginView(
            state = state,
            onEmailChanged = viewModel::onEmailChanged,
            onPasswordChanged = viewModel::onPasswordChanged,
            onLoginClicked = {},
            onForgotPassword = {},
            onCreateAccount = null,
            onChangeApiServer = null,
            onSnackbarMessageConsumed = {},
            on2FAChanged = {},
            onLostAuthenticatorDevice = {},
            onBackPressed = navigationHandler::back,
            onReportIssue = {},
            onResetAccountBlockedEvent = {},
            onResendVerificationEmail = {},
            onResetResendVerificationEmailEvent = {},
            stopLogin = {},
        )
    }
}
