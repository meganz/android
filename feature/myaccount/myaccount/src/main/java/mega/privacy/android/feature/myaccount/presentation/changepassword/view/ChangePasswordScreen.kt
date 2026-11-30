package mega.privacy.android.feature.myaccount.presentation.changepassword.view

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import de.palm.composestateevents.consumed
import mega.android.core.ui.components.LinkSpannedText
import mega.android.core.ui.components.MegaScaffoldWithTopAppBarScrollBehavior
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.checkbox.Checkbox
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.inputfields.HelpTextError
import mega.android.core.ui.components.inputfields.HelpTextSuccess
import mega.android.core.ui.components.inputfields.HelpTextWarning
import mega.android.core.ui.components.inputfields.PasswordTextInputField
import mega.android.core.ui.components.toolbar.AppBarNavigationType
import mega.android.core.ui.components.toolbar.MegaTopAppBar
import mega.android.core.ui.model.MegaSpanStyle
import mega.android.core.ui.model.SpanIndicator
import mega.android.core.ui.model.SpanStyleWithAnnotation
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.spacing.LocalSpacing
import mega.android.core.ui.theme.values.LinkColor
import mega.privacy.android.core.sharedcomponents.text.TextChangeEffect
import mega.privacy.android.domain.entity.changepassword.PasswordStrength
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordMode
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordStep
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordUiState
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ConfirmPasswordError
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.PasswordError
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Change password screen.
 *
 * The screen keeps the text of the fields, and gives it to each action, so that the ViewModel does
 * not keep the new password.
 *
 * @param uiState The state of the screen.
 * @param onBack Called when the user leaves the screen.
 * @param onPasswordChanged Called with the new password when the user edits it.
 * @param onPasswordFocusLost Called with the new password when the field loses the focus after an
 * edit.
 * @param onConfirmPasswordChanged Called when the user edits the confirm password field.
 * @param onSubmit Called with the new password, the confirmed password and the acknowledgement when
 * the user taps the button.
 * @param onParkAccountConfirmed Called with the new password when the user confirms the park
 * account.
 * @param onParkAccountConfirmationDismissed Called when the user cancels the park account.
 * @param onTwoFactorPinChanged Called with the new password and the code when the user edits the
 * two-factor authentication code.
 * @param onTwoFactorAuthenticationDismissed Called when the user leaves the two-factor
 * authentication step.
 * @param onEncryptionInfoClick Called when the user taps the link about end-to-end encryption.
 * @param onLostAuthenticatorDeviceClick Called with the help URL when the user taps the link for a
 * lost authenticator device.
 */
@Composable
fun ChangePasswordScreen(
    uiState: ChangePasswordUiState,
    onBack: () -> Unit,
    onPasswordChanged: (String) -> Unit,
    onPasswordFocusLost: (String) -> Unit,
    onConfirmPasswordChanged: () -> Unit,
    onSubmit: (password: String, confirmPassword: String, isTermsAccepted: Boolean) -> Unit,
    onParkAccountConfirmed: (String) -> Unit,
    onParkAccountConfirmationDismissed: () -> Unit,
    onTwoFactorPinChanged: (password: String, pin: String) -> Unit,
    onTwoFactorAuthenticationDismissed: () -> Unit,
    onEncryptionInfoClick: () -> Unit,
    onLostAuthenticatorDeviceClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val passwordState = rememberTextFieldState()
    val confirmPasswordState = rememberTextFieldState()
    var isTermsAccepted by rememberSaveable { mutableStateOf(false) }
    var pin by rememberSaveable { mutableStateOf("") }
    val step = uiState.step
    val isTwoFactorStep = step is ChangePasswordStep.TwoFactorAuthentication
    val dismissTwoFactorAuthentication = {
        pin = ""
        onTwoFactorAuthenticationDismissed()
    }

    BackHandler(enabled = isTwoFactorStep, onBack = dismissTwoFactorAuthentication)

    MegaScaffoldWithTopAppBarScrollBehavior(
        modifier = modifier.testTag(CHANGE_PASSWORD_SCREEN_TAG),
        topBar = {
            MegaTopAppBar(
                title = if (isTwoFactorStep) {
                    stringResource(sharedR.string.settings_2fa)
                } else {
                    stringResource(uiState.mode.titleRes)
                },
                navigationType = AppBarNavigationType.Back(
                    if (isTwoFactorStep) dismissTwoFactorAuthentication else onBack
                ),
            )
        },
    ) { paddingValues ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LocalSpacing.current.x16)
        if (step is ChangePasswordStep.TwoFactorAuthentication) {
            TwoFactorPinInput(
                modifier = contentModifier,
                pin = pin,
                isPinError = step.isPinError,
                isVerifying = step.isVerifying,
                onPinChange = {
                    pin = it
                    onTwoFactorPinChanged(passwordState.text.toString(), it)
                },
                onLostAuthenticatorDeviceClick = { onLostAuthenticatorDeviceClick(step.recoveryUrl) },
            )
        } else {
            ChangePasswordForm(
                modifier = contentModifier,
                uiState = uiState,
                passwordState = passwordState,
                confirmPasswordState = confirmPasswordState,
                isTermsAccepted = isTermsAccepted,
                onPasswordChanged = onPasswordChanged,
                onPasswordFocusLost = { onPasswordFocusLost(passwordState.text.toString()) },
                onConfirmPasswordChanged = onConfirmPasswordChanged,
                onTermsAcceptedChanged = { isTermsAccepted = it },
                onSubmit = {
                    pin = ""
                    onSubmit(
                        passwordState.text.toString(),
                        confirmPasswordState.text.toString(),
                        isTermsAccepted,
                    )
                },
                onEncryptionInfoClick = onEncryptionInfoClick,
            )
        }
    }

    if (step is ChangePasswordStep.ParkAccountConfirmation) {
        BasicDialog(
            modifier = Modifier.testTag(CHANGE_PASSWORD_PARK_ACCOUNT_DIALOG_TAG),
            title = stringResource(sharedR.string.park_account_screen_start_button),
            description = stringResource(sharedR.string.park_account_screen_acknowledge),
            positiveButtonText = stringResource(sharedR.string.general_ok_only),
            onPositiveButtonClicked = { onParkAccountConfirmed(passwordState.text.toString()) },
            negativeButtonText = stringResource(sharedR.string.general_dialog_cancel_button),
            onNegativeButtonClicked = onParkAccountConfirmationDismissed,
            onDismiss = onParkAccountConfirmationDismissed,
        )
    }
}

@Composable
private fun ChangePasswordForm(
    uiState: ChangePasswordUiState,
    passwordState: TextFieldState,
    confirmPasswordState: TextFieldState,
    isTermsAccepted: Boolean,
    onPasswordChanged: (String) -> Unit,
    onPasswordFocusLost: () -> Unit,
    onConfirmPasswordChanged: () -> Unit,
    onTermsAcceptedChanged: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onEncryptionInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var isPasswordEdited by rememberSaveable { mutableStateOf(false) }
    var isPasswordFocused by rememberSaveable { mutableStateOf(false) }
    val passwordErrorText = when {
        uiState.isCurrentPassword -> PasswordError.SameAsCurrent
        else -> uiState.passwordError
    }?.let { stringResource(it.messageRes) }
    val submit = {
        keyboardController?.hide()
        onSubmit()
    }

    TextChangeEffect(passwordState) {
        isPasswordEdited = true
        onPasswordChanged(it)
    }
    TextChangeEffect(confirmPasswordState) { onConfirmPasswordChanged() }

    Column(modifier = modifier) {
        PasswordTextInputField(
            state = passwordState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = spacing.x24)
                .testTag(CHANGE_PASSWORD_PASSWORD_FIELD_TAG),
            label = stringResource(sharedR.string.settings_change_password_new_password_label),
            imeAction = ImeAction.Next,
            contentType = ContentType.NewPassword,
            errorText = passwordErrorText,
            onFocusChanged = { isFocused ->
                if (isPasswordFocused && !isFocused && isPasswordEdited) onPasswordFocusLost()
                isPasswordFocused = isFocused
            },
        )
        if (passwordErrorText == null) {
            PasswordStrengthHelpText(
                modifier = Modifier.padding(top = spacing.x4),
                strength = uiState.passwordStrength,
            )
        }
        PasswordTextInputField(
            state = confirmPasswordState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = spacing.x16)
                .testTag(CHANGE_PASSWORD_CONFIRM_PASSWORD_FIELD_TAG),
            label = stringResource(sharedR.string.settings_change_password_confirm_password_label),
            imeAction = ImeAction.Done,
            contentType = ContentType.NewPassword,
            onKeyboardAction = { submit() },
            errorText = uiState.confirmPasswordError?.let { stringResource(it.messageRes) },
        )
        if (uiState.mode is ChangePasswordMode.ChangePassword) {
            EncryptionAcknowledgement(
                modifier = Modifier.padding(top = spacing.x24),
                isChecked = isTermsAccepted,
                onCheckedChange = onTermsAcceptedChanged,
                onEncryptionInfoClick = onEncryptionInfoClick,
            )
        }
        PrimaryFilledButton(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = spacing.x24)
                .testTag(CHANGE_PASSWORD_BUTTON_TAG),
            text = stringResource(sharedR.string.edit_profile_change_password_option),
            enabled = !uiState.isCurrentPassword,
            isLoading = uiState.step == ChangePasswordStep.Saving,
            onClick = submit,
        )
    }
}

@Composable
private fun PasswordStrengthHelpText(
    strength: PasswordStrength,
    modifier: Modifier = Modifier,
) {
    val tagged = modifier.testTag(CHANGE_PASSWORD_STRENGTH_TAG)
    when (strength) {
        PasswordStrength.VERY_WEAK -> HelpTextError(
            modifier = tagged,
            text = stringResource(sharedR.string.password_strength_very_weak),
        )

        PasswordStrength.WEAK -> HelpTextWarning(
            modifier = tagged,
            text = stringResource(sharedR.string.password_strength_weak),
        )

        PasswordStrength.MEDIUM -> HelpTextSuccess(
            modifier = tagged,
            text = stringResource(sharedR.string.password_strength_medium),
        )

        PasswordStrength.GOOD -> HelpTextSuccess(
            modifier = tagged,
            text = stringResource(sharedR.string.password_strength_good),
        )

        PasswordStrength.STRONG -> HelpTextSuccess(
            modifier = tagged,
            text = stringResource(sharedR.string.password_strength_strong),
        )

        PasswordStrength.INVALID -> Unit
    }
}

@Composable
private fun EncryptionAcknowledgement(
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onEncryptionInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            modifier = Modifier.testTag(CHANGE_PASSWORD_TERMS_CHECKBOX_TAG),
            checked = isChecked,
            onCheckStateChanged = onCheckedChange,
        )
        LinkSpannedText(
            value = stringResource(sharedR.string.settings_change_password_encryption_acknowledgement),
            spanStyles = mapOf(
                SpanIndicator('A') to SpanStyleWithAnnotation(
                    megaSpanStyle = MegaSpanStyle.LinkColorStyle(SpanStyle(), LinkColor.Primary),
                    annotation = ENCRYPTION_INFO_ANNOTATION,
                ),
                SpanIndicator('B') to SpanStyleWithAnnotation(
                    megaSpanStyle = MegaSpanStyle.DefaultColorStyle(
                        SpanStyle(fontWeight = FontWeight.Bold)
                    ),
                    annotation = null,
                ),
            ),
            onAnnotationClick = { onEncryptionInfoClick() },
            baseStyle = AppTheme.typography.bodySmall,
        )
    }
}

private val ChangePasswordMode.titleRes: Int
    get() = when (this) {
        ChangePasswordMode.ChangePassword -> sharedR.string.edit_profile_change_password_option
        is ChangePasswordMode.ParkAccount -> sharedR.string.park_account_screen_title
    }

private val PasswordError.messageRes: Int
    get() = when (this) {
        PasswordError.Empty -> sharedR.string.settings_change_password_empty_password_error
        PasswordError.SameAsCurrent -> sharedR.string.settings_change_password_same_password_error
        PasswordError.TooWeak -> sharedR.string.settings_change_password_weak_password_error
    }

private val ConfirmPasswordError.messageRes: Int
    get() = when (this) {
        ConfirmPasswordError.Empty -> sharedR.string.settings_change_password_empty_password_error
        ConfirmPasswordError.Mismatch -> sharedR.string.sign_up_confirm_password_not_match_error_message
    }

@CombinedThemePreviews
@Composable
private fun ChangePasswordScreenPreview() {
    AndroidThemeForPreviews {
        ChangePasswordScreen(
            uiState = ChangePasswordUiState(
                mode = ChangePasswordMode.ChangePassword,
                passwordStrength = PasswordStrength.MEDIUM,
                isCurrentPassword = false,
                passwordError = null,
                confirmPasswordError = null,
                step = ChangePasswordStep.Form,
                resultEvent = consumed(),
            ),
            onBack = {},
            onPasswordChanged = {},
            onPasswordFocusLost = {},
            onConfirmPasswordChanged = {},
            onSubmit = { _, _, _ -> },
            onParkAccountConfirmed = {},
            onParkAccountConfirmationDismissed = {},
            onTwoFactorPinChanged = { _, _ -> },
            onTwoFactorAuthenticationDismissed = {},
            onEncryptionInfoClick = {},
            onLostAuthenticatorDeviceClick = {},
        )
    }
}

private const val ENCRYPTION_INFO_ANNOTATION = "encryption_info"

internal const val CHANGE_PASSWORD_SCREEN_TAG = "change_password_screen"
internal const val CHANGE_PASSWORD_PASSWORD_FIELD_TAG = "change_password_screen:input_password"
internal const val CHANGE_PASSWORD_CONFIRM_PASSWORD_FIELD_TAG =
    "change_password_screen:input_confirm_password"
internal const val CHANGE_PASSWORD_STRENGTH_TAG = "change_password_screen:text_password_strength"
internal const val CHANGE_PASSWORD_TERMS_CHECKBOX_TAG = "change_password_screen:checkbox_terms"
internal const val CHANGE_PASSWORD_BUTTON_TAG = "change_password_screen:button_change_password"
internal const val CHANGE_PASSWORD_PARK_ACCOUNT_DIALOG_TAG =
    "change_password_screen:dialog_park_account"
