package mega.privacy.android.app.presentation.login

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.dialogs.BasicInputDialog
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.R
import mega.privacy.android.app.constants.IntentConstants
import mega.privacy.android.app.extensions.launchUrl
import mega.privacy.android.app.presentation.apiserver.view.NewChangeApiServerDialog
import mega.privacy.android.app.presentation.changepassword.ChangePasswordActivity
import mega.privacy.android.app.presentation.login.model.LoginScreen
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.core.sharedcomponents.text.TextChangeEffect
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.feature.auth.presentation.login.view.NewLoginView
import mega.privacy.android.feature.payment.presentation.billing.BillingViewModel
import mega.privacy.android.feature.signin.external.ui.GoogleSignInButton
import mega.privacy.android.feature.signin.external.ui.rememberGoogleSignInLauncher
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.LoginScreenEvent
import nz.mega.sdk.MegaError
import timber.log.Timber

/**
 * Login fragment.
 *
 */
@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    billingViewModel: BillingViewModel,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val onBackPressedDispatcher =
        LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val googleSignInLauncher = rememberGoogleSignInLauncher(
        onIdToken = viewModel::onGoogleSignIn,
        onError = viewModel::onGoogleSignInError,
    )
    val onGoogleSignInClicked = remember(googleSignInLauncher) { googleSignInLauncher::invoke }
    val keyboardController = LocalSoftwareKeyboardController.current
    var showIncorrectRkDialog by rememberSaveable { mutableStateOf(false) }
    var showChangeApiServerDialog by rememberSaveable { mutableStateOf(false) }
    val recoveryKeyState = rememberSaveable(uiState.recoveryKeyLink, saver = TextFieldState.Saver) {
        TextFieldState()
    }
    var recoveryKeyError by rememberSaveable(uiState.recoveryKeyLink) {
        mutableStateOf<String?>(null)
    }

    TextChangeEffect(recoveryKeyState) { recoveryKeyError = null }

    EventEffect(uiState.checkRecoveryKeyEvent, viewModel::onCheckRecoveryKeyEventConsumed) {
        if (it.isSuccess) {
            val data = it.getOrThrow()
            navigateToChangePassword(
                context = context,
                link = data.link,
                value = data.recoveryKey
            )
        } else {
            val e = it.exceptionOrNull()
            Timber.e(e)
            when ((e as? MegaException)?.errorCode ?: Int.MIN_VALUE) {
                MegaError.API_EKEY -> showIncorrectRkDialog = true
                MegaError.API_EBLOCKED -> viewModel.setSnackbarMessageId(R.string.error_reset_account_blocked)
                else -> viewModel.setSnackbarMessageId(sharedR.string.general_text_error)
            }
        }
    }

    EventEffect(uiState.openUrlEvent, viewModel::onOpenUrlEventConsumed) {
        Timber.d("Open url $it")
        context.launchUrl(it)
    }

    val needsBackOverride = with(uiState.viewState) {
        Constants.ACTION_REFRESH_API_SERVER == activity?.intent?.action ||
                is2FARequired || multiFactorAuthState != null ||
                viewModel.loginMutex.isLocked || isLoginInProgress
    }

    BackHandler(enabled = needsBackOverride) {
        with(uiState.viewState) {
            when {
                Constants.ACTION_REFRESH_API_SERVER == activity?.intent?.action ->
                    return@BackHandler

                is2FARequired || multiFactorAuthState != null -> {
                    viewModel.stopLogin()
                }

                viewModel.loginMutex.isLocked || isLoginInProgress ->
                    activity?.moveTaskToBack(true)
            }
        }
    }

    LaunchedEffect(Unit) {
        Analytics.tracker.trackEvent(LoginScreenEvent)
    }
    NewLoginView(
        state = uiState.viewState,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onLoginClicked = {
            viewModel.onLoginClicked(false)
            billingViewModel.loadPurchases()
        },
        onForgotPassword = viewModel::onForgotPassword,
        onCreateAccount = {
            viewModel.setPendingFragmentToShow(LoginScreen.CreateAccount)
        },
        onChangeApiServer = { showChangeApiServerDialog = true },
        onSnackbarMessageConsumed = viewModel::onSnackbarMessageConsumed,
        on2FAChanged = viewModel::on2FAChanged,
        onLostAuthenticatorDevice = viewModel::onLostAuthenticationDevice,
        onBackPressed = {
            onBackPressedDispatcher?.onBackPressed()
        },
        onReportIssue = {
            openLoginIssueHelpdeskPage(context)
        },
        onLoginExceptionConsumed = viewModel::setLoginErrorConsumed,
        onResetAccountBlockedEvent = viewModel::resetAccountBlockedEvent,
        onResendVerificationEmail = viewModel::resendVerificationEmail,
        onResetResendVerificationEmailEvent = viewModel::resetResendVerificationEmailEvent,
        stopLogin = viewModel::stopLogin,
        googleSignInButton = { modifier ->
            GoogleSignInButton(
                onClick = onGoogleSignInClicked,
                isLoading = uiState.viewState.isLoginInProgress,
                modifier = modifier,
            )
        },
    )

    if (showChangeApiServerDialog) {
        NewChangeApiServerDialog(onDismissRequest = { showChangeApiServerDialog = false })
    }

    if (uiState.ongoingTransfersExist == true) {
        BasicDialog(
            modifier = Modifier.testTag(LOGIN_SCREEN_CANCELLING_TRANSFER_CONFIRMATION_TAG),
            title = "",
            description = stringResource(id = R.string.login_warning_abort_transfers),
            positiveButtonText = stringResource(id = sharedR.string.login_text),
            onPositiveButtonClicked = {
                viewModel.onLoginClicked(true)
                viewModel.resetOngoingTransfers()
            },
            negativeButtonText = stringResource(id = sharedR.string.general_dialog_cancel_button),
            onNegativeButtonClicked = {
                viewModel.resetOngoingTransfers()
            },
            dismissOnClickOutside = false,
            dismissOnBackPress = false
        )
    }

    if (showIncorrectRkDialog) {
        BasicDialog(
            modifier = Modifier.testTag(LOGIN_SCREEN_RECOVERY_KEY_ERROR_TAG),
            title = stringResource(id = sharedR.string.recovery_key_error_title),
            description = stringResource(id = sharedR.string.recovery_key_error_description),
            positiveButtonText = stringResource(id = sharedR.string.general_ok),
            onPositiveButtonClicked = {
                showIncorrectRkDialog = false
            }
        )
    }

    val recoveryKeyLink = uiState.recoveryKeyLink
    if (recoveryKeyLink != null) {
        BasicInputDialog(
            modifier = Modifier.testTag(LOGIN_SCREEN_PASSWORD_RESET_TAG),
            title = stringResource(id = R.string.title_dialog_insert_MK),
            description = stringResource(id = R.string.text_dialog_insert_MK),
            inputLabel = stringResource(id = R.string.edit_text_insert_mk),
            state = recoveryKeyState,
            errorText = recoveryKeyError,
            positiveButtonText = stringResource(id = sharedR.string.general_ok),
            onPositiveButtonClicked = {
                val value = recoveryKeyState.text.toString().trim()
                if (value.isEmpty()) {
                    recoveryKeyError = context.getString(sharedR.string.general_invalid_string)
                } else {
                    keyboardController?.hide()
                    viewModel.checkRecoveryKey(recoveryKeyLink, value)
                    viewModel.onRecoveryKeyConsumed()
                }
            },
            negativeButtonText = stringResource(id = sharedR.string.general_dialog_cancel_button),
            onNegativeButtonClicked = {
                viewModel.onRecoveryKeyConsumed()
            },
        )
    }

}

private fun openLoginIssueHelpdeskPage(context: Context) {
    context.launchUrl("https://help.mega.io/accounts/login-issues")
}

private fun navigateToChangePassword(context: Context, link: String, value: String) {
    val intent = Intent(context, ChangePasswordActivity::class.java)
    intent.action = Constants.ACTION_RESET_PASS_FROM_LINK
    intent.data = link.toUri()
    intent.putExtra(IntentConstants.EXTRA_MASTER_KEY, value)
    context.startActivity(intent)
}

internal const val LOGIN_SCREEN_CANCELLING_TRANSFER_CONFIRMATION_TAG =
    "login_screen:dialog_cancelling_transfer_confirmation"
internal const val LOGIN_SCREEN_RECOVERY_KEY_ERROR_TAG = "login_screen:dialog_recovery_key_error"
internal const val LOGIN_SCREEN_PASSWORD_RESET_TAG = "login_screen:dialog_password_reset"
