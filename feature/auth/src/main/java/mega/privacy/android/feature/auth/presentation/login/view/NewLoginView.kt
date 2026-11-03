package mega.privacy.android.feature.auth.presentation.login.view

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import de.palm.composestateevents.EventEffect
import mega.android.core.ui.components.LocalSnackBarHostState
import mega.android.core.ui.components.MegaScaffold
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.snackbar.MegaSnackbar
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.preview.CombinedThemePreviewsTablet
import mega.android.core.ui.theme.AndroidTheme
import mega.android.core.ui.theme.devicetype.DeviceType
import mega.android.core.ui.theme.devicetype.LocalDeviceType
import mega.android.core.ui.theme.values.IconColor
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.entity.account.AccountSession
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.feature.auth.presentation.login.model.LoginError
import mega.privacy.android.feature.auth.presentation.login.model.LoginViewState
import mega.privacy.android.feature.auth.presentation.login.model.MultiFactorAuthState
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.LoginHelpButtonPressedEvent

/**
 * Login fragment view.
 *
 * @param state                     [LoginViewState]
 * @param onEmailChanged            Action when the typed email changes.
 * @param onPasswordChanged         Action when the typed password changes.
 * @param onLoginClicked            Action when Login is pressed.
 * @param onForgotPassword          Action when Forgot password is pressed.
 * @param onCreateAccount           Action when Create account is pressed. Null hides the sign-up link.
 * @param onChangeApiServer         Action when the title is long pressed to change the API server.
 *                                  Null disables the long press.
 * @param onSnackbarMessageConsumed Action when the snackbar message was consumed.
 * @param on2FAChanged              Action when a 2FA code was pasted.
 * @param onLostAuthenticatorDevice Action when Lost authenticator device is pressed.
 * @param onBackPressed             Action when back is pressed.
 * @param modifier                  [Modifier]
 * @param googleSignInButton        Google sign-in button below the login button, or null for no Google section.
 */
@Composable
fun NewLoginView(
    state: LoginViewState,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onLoginClicked: () -> Unit,
    onForgotPassword: () -> Unit,
    onCreateAccount: (() -> Unit)?,
    onChangeApiServer: (() -> Unit)?,
    onSnackbarMessageConsumed: () -> Unit,
    on2FAChanged: (String) -> Unit,
    onLostAuthenticatorDevice: () -> Unit,
    onBackPressed: () -> Unit,
    onReportIssue: () -> Unit,
    onResetAccountBlockedEvent: () -> Unit,
    onResendVerificationEmail: () -> Unit,
    onResetResendVerificationEmailEvent: () -> Unit,
    stopLogin: () -> Unit,
    modifier: Modifier = Modifier,
    googleSignInButton: (@Composable (Modifier) -> Unit)? = null,
    onLoginExceptionConsumed: () -> Unit = {},
) {
    val focusManager = LocalFocusManager.current
    val snackbarHostState = LocalSnackBarHostState.current ?: remember { SnackbarHostState() }
    val orientation = LocalConfiguration.current.orientation
    val isTablet = LocalDeviceType.current == DeviceType.Tablet
    val isPhoneLandscape =
        orientation == Configuration.ORIENTATION_LANDSCAPE && !isTablet
    val requiredLoginScrollState = rememberScrollState()
    val twoFactorAuthScrollState = rememberScrollState()
    var loginTopBarTitle by rememberSaveable {
        mutableStateOf("")
    }
    val loginText = stringResource(sharedR.string.login_text)

    MegaScaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .statusBarsPadding()
            .semantics { testTagsAsResourceId = true },
        snackbarHost = {
            MegaSnackbar(snackbarHostState)
        },
        topBar = {
            if (state.is2FARequired) {
                AnimatedVisibility(
                    visible = !isPhoneLandscape || !twoFactorAuthScrollState.canScrollBackward,
                    enter = slideInVertically(initialOffsetY = { -it }),
                    exit = slideOutVertically(targetOffsetY = { -it }),
                ) {
                    MegaTopAppBar(
                        navigationType = AppBarNavigationType.Back(onBackPressed),
                        title = stringResource(sharedR.string.settings_2fa),
                    )
                }
            } else {
                AnimatedVisibility(
                    visible = !isPhoneLandscape || !requiredLoginScrollState.canScrollBackward,
                    enter = slideInVertically(initialOffsetY = { -it }),
                    exit = slideOutVertically(targetOffsetY = { -it }),
                ) {
                    MegaTopAppBar(
                        title = if (state.isLoginRequired) loginTopBarTitle else "",
                        navigationType = AppBarNavigationType.Back {
                            onBackPressed()
                            focusManager.clearFocus(true)
                        },
                        trailingIcons = {
                            IconButton(
                                onClick = {
                                    onReportIssue()
                                    Analytics.tracker.trackEvent(LoginHelpButtonPressedEvent)
                                },
                            ) {
                                MegaIcon(
                                    painter = rememberVectorPainter(IconPack.Medium.Thin.Outline.HelpCircle),
                                    tint = IconColor.Primary,
                                    contentDescription = "Report issue Icon"
                                )
                            }
                        }
                    )
                }
            }
        },
    ) { paddingValues ->
        with(state) {
            when {
                isLoginRequired -> RequireLogin(
                    state = this,
                    snackbarHostState = snackbarHostState,
                    onEmailChanged = onEmailChanged,
                    onPasswordChanged = onPasswordChanged,
                    onLoginClicked = onLoginClicked,
                    onForgotPassword = onForgotPassword,
                    onCreateAccount = onCreateAccount,
                    onChangeApiServer = onChangeApiServer,
                    onResendVerificationEmail = onResendVerificationEmail,
                    onResetAccountBlockedEvent = onResetAccountBlockedEvent,
                    onResetResendVerificationEmailEvent = onResetResendVerificationEmailEvent,
                    stopLogin = stopLogin,
                    onToggleTitle = { isHidden ->
                        loginTopBarTitle = if (isHidden) loginText else ""
                    },
                    googleSignInButton = googleSignInButton,
                    scrollState = requiredLoginScrollState,
                    paddingValues = paddingValues,
                    onLoginExceptionConsumed = onLoginExceptionConsumed,
                )

                is2FARequired || multiFactorAuthState != null -> NewTwoFactorAuthentication(
                    multiFactorAuthState = multiFactorAuthState,
                    on2FAChanged = on2FAChanged,
                    onLostAuthenticatorDevice = onLostAuthenticatorDevice,
                    modifier = Modifier
                        .verticalScroll(twoFactorAuthScrollState)
                        .padding(paddingValues),
                )
            }
        }

        val resources = LocalResources.current

        EventEffect(
            event = state.snackbarMessage,
            onConsumed = onSnackbarMessageConsumed
        ) {
            snackbarHostState.showSnackbar(
                message = resources.getString(it),
                duration = SnackbarDuration.Short
            )
        }
    }
}

internal object LoginTestTags {
    private const val LOGIN_SCREEN = "login_screen"
    const val EMAIL_INPUT = "${LOGIN_SCREEN}:email_input"
    const val PASSWORD_INPUT = "${LOGIN_SCREEN}:password_input"
    const val LOGIN_BUTTON = "${LOGIN_SCREEN}:login_button"
    const val FORGOT_PASSWORD_BUTTON = "${LOGIN_SCREEN}:forgot_password_button"
    const val SIGN_UP_BUTTON = "${LOGIN_SCREEN}:sign_up_button"
    const val ACCOUNT_BLOCKED_DIALOG = "${LOGIN_SCREEN}:account_blocked_dialog"
    const val ACCOUNT_LOCKED_DIALOG = "${LOGIN_SCREEN}:account_locked_dialog"
    const val WRONG_CREDENTIAL_BANNER = "${LOGIN_SCREEN}:wrong_credential_banner"
    const val TOO_MANY_ATTEMPTS_BANNER = "${LOGIN_SCREEN}:too_many_attempts_banner"
}

@CombinedThemePreviews
@Composable
private fun EmptyLoginViewPreview() {
    AndroidTheme(isDark = isSystemInDarkTheme()) {
        var state by remember { mutableStateOf(LoginViewState(isLoginRequired = true)) }

        RequireLogin(
            state = state,
            snackbarHostState = SnackbarHostState(),
            onEmailChanged = {
                state = state.copy(accountSession = AccountSession(email = it))
            },
            onPasswordChanged = { state = state.copy(password = it) },
            onLoginClicked = {},
            onForgotPassword = {},
            onCreateAccount = {},
            onChangeApiServer = {},
            onResendVerificationEmail = {},
            onResetAccountBlockedEvent = {},
            onResetResendVerificationEmailEvent = {},
            stopLogin = {},
            onToggleTitle = {}
        )
    }
}

@CombinedThemePreviews
@Composable
private fun LoginViewPreview(
    @PreviewParameter(LoginViewStateProvider::class) state: LoginViewState,
) {
    AndroidTheme(isDark = isSystemInDarkTheme()) {
        NewLoginView(
            state = state,
            onEmailChanged = {},
            onPasswordChanged = {},
            onLoginClicked = {},
            onForgotPassword = {},
            onCreateAccount = {},
            onChangeApiServer = {},
            onSnackbarMessageConsumed = {},
            on2FAChanged = {},
            onLostAuthenticatorDevice = {},
            onBackPressed = {},
            onReportIssue = {},
            onResetAccountBlockedEvent = {},
            onResetResendVerificationEmailEvent = {},
            onResendVerificationEmail = {},
            stopLogin = {}
        )
    }
}

@CombinedThemePreviewsTablet
@Composable
private fun LandscapeLoginViewPreview(
    @PreviewParameter(LoginViewStateProvider::class) state: LoginViewState,
) {
    AndroidTheme(isDark = isSystemInDarkTheme()) {
        NewLoginView(
            state = state,
            onEmailChanged = {},
            onPasswordChanged = {},
            onLoginClicked = {},
            onForgotPassword = {},
            onCreateAccount = {},
            onChangeApiServer = {},
            onSnackbarMessageConsumed = {},
            on2FAChanged = {},
            onLostAuthenticatorDevice = {},
            onBackPressed = {},
            onReportIssue = {},
            onResetAccountBlockedEvent = {},
            onResetResendVerificationEmailEvent = {},
            onResendVerificationEmail = {},
            stopLogin = {}
        )
    }
}


/**
 * LoginViewState parameter provider for compose previews.
 */
private class LoginViewStateProvider : PreviewParameterProvider<LoginViewState> {
    override val values = listOf(
        LoginViewState(
            isLoginRequired = true,
            accountSession = AccountSession(email = "email@email.es"),
            password = "Password",
        ),
        LoginViewState(
            isLoginRequired = true,
            accountSession = AccountSession(email = ""),
            emailError = LoginError.EmptyEmail,
            password = "",
            passwordError = LoginError.EmptyPassword
        ),
        LoginViewState(
            isLoginInProgress = true,
        ),
        LoginViewState(
            is2FARequired = true,
        ),
        LoginViewState(
            multiFactorAuthState = MultiFactorAuthState.Failed,
        ),
        LoginViewState(
            multiFactorAuthState = MultiFactorAuthState.Checking,
        ),
    ).asSequence()
}
