package mega.privacy.android.feature.myaccount.navigation

import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import de.palm.composestateevents.EventEffect
import mega.privacy.android.feature.myaccount.presentation.changepassword.ChangePasswordViewModel
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordMode
import mega.privacy.android.feature.myaccount.presentation.changepassword.view.ChangePasswordScreen
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.ChangePasswordNavKey
import mega.privacy.android.navigation.destination.WebSiteNavKey

/**
 * Wires the [ChangePasswordScreen] to a [ChangePasswordViewModel] that changes the password of the
 * signed-in user. The screen closes when the password changed; the ViewModel shows the
 * confirmation in the app snackbar, so that it stays visible on the previous screen.
 */
internal fun EntryProviderScope<NavKey>.changePassword(navigationHandler: NavigationHandler) {
    entry<ChangePasswordNavKey> {
        val viewModel = hiltViewModel<ChangePasswordViewModel, ChangePasswordViewModel.Factory>(
            creationCallback = { factory -> factory.create(ChangePasswordMode.ChangePassword) }
        )
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

        EventEffect(
            event = uiState.resultEvent,
            onConsumed = viewModel::onResultEventConsumed,
        ) {
            navigationHandler.back()
        }

        ChangePasswordScreen(
            uiState = uiState,
            onBack = navigationHandler::back,
            onPasswordChanged = viewModel::onPasswordChanged,
            onPasswordFocusLost = viewModel::onPasswordFocusLost,
            onConfirmPasswordChanged = viewModel::onConfirmPasswordChanged,
            onSubmit = viewModel::onSubmit,
            onParkAccountConfirmed = viewModel::onParkAccountConfirmed,
            onParkAccountConfirmationDismissed = viewModel::onParkAccountConfirmationDismissed,
            onTwoFactorPinChanged = viewModel::onTwoFactorPinChanged,
            onTwoFactorAuthenticationDismissed = viewModel::onTwoFactorAuthenticationDismissed,
            onEncryptionInfoClick = {
                navigationHandler.navigate(WebSiteNavKey(url = ENCRYPTION_INFO_URL))
            },
            onLostAuthenticatorDeviceClick = { url ->
                navigationHandler.navigate(WebSiteNavKey(url = url))
            },
        )
    }
}

private const val ENCRYPTION_INFO_URL = "https://mega.io/security"
