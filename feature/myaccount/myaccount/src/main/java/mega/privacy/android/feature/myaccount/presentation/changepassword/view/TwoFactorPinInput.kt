package mega.privacy.android.feature.myaccount.presentation.changepassword.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.MegaClickableText
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.indicators.LargeHUD
import mega.android.core.ui.components.inputfields.VerificationTextInputField
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.spacing.LocalSpacing
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Input of the 6-digit two-factor authentication code.
 *
 * The caller keeps the code, so that the input can show the same code after the code is verified.
 *
 * @param pin The code that the user entered.
 * @param isPinError True if the code is not correct.
 * @param isVerifying True while the code is verified. The input shows a progress indicator.
 * @param onPinChange Called with the new code when the user edits it.
 * @param onLostAuthenticatorDeviceClick Called when the user taps the link for a lost
 * authenticator device.
 */
@Composable
fun TwoFactorPinInput(
    pin: String,
    isPinError: Boolean,
    isVerifying: Boolean,
    onPinChange: (String) -> Unit,
    onLostAuthenticatorDeviceClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MegaText(
                modifier = Modifier.padding(vertical = spacing.x24),
                text = stringResource(sharedR.string.multi_factor_auth_login_verification_content),
                textColor = TextColor.Secondary,
                style = AppTheme.typography.bodyLarge,
            )
            VerificationTextInputField(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag(TWO_FACTOR_PIN_INPUT_FIELD_TAG),
                value = pin,
                isCodeCorrect = if (isPinError) false else null,
                cursorIndex = if (isPinError) 0 else -1,
                isEnabled = !isVerifying,
                errorText = stringResource(
                    sharedR.string.multi_factor_auth_login_verification_input_error_text
                ),
                onValueChange = { value ->
                    onPinChange(value.filter(Char::isDigit).take(TWO_FACTOR_PIN_LENGTH))
                },
            )
            MegaClickableText(
                modifier = Modifier
                    .padding(top = spacing.x24)
                    .testTag(TWO_FACTOR_PIN_INPUT_LOST_DEVICE_TAG),
                text = stringResource(sharedR.string.account_2fa_lost_authenticator_device_link),
                style = AppTheme.typography.bodyMedium,
                onClick = onLostAuthenticatorDeviceClick,
            )
        }
        if (isVerifying) {
            LargeHUD(
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag(TWO_FACTOR_PIN_INPUT_PROGRESS_TAG),
            )
        }
    }
}

@CombinedThemePreviews
@Composable
private fun TwoFactorPinInputPreview() {
    AndroidThemeForPreviews {
        TwoFactorPinInput(
            pin = "123",
            isPinError = false,
            isVerifying = false,
            onPinChange = {},
            onLostAuthenticatorDeviceClick = {},
        )
    }
}

private const val TWO_FACTOR_PIN_LENGTH = 6

internal const val TWO_FACTOR_PIN_INPUT_FIELD_TAG = "two_factor_pin_input:input_pin"
internal const val TWO_FACTOR_PIN_INPUT_LOST_DEVICE_TAG = "two_factor_pin_input:link_lost_device"
internal const val TWO_FACTOR_PIN_INPUT_PROGRESS_TAG = "two_factor_pin_input:progress"
