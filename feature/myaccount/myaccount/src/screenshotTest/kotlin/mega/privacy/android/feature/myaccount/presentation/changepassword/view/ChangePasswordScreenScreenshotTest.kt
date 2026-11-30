package mega.privacy.android.feature.myaccount.presentation.changepassword.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot
import mega.privacy.android.domain.entity.changepassword.PasswordStrength
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordMode
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordStep
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ChangePasswordUiState
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.ConfirmPasswordError
import mega.privacy.android.feature.myaccount.presentation.changepassword.model.PasswordError
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Screenshots of [ChangePasswordScreen] in each step and mode.
 */
class ChangePasswordScreenScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordScreenForm() {
        Screen(state(passwordStrength = PasswordStrength.INVALID))
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordScreenStrength() {
        Screen(state(passwordStrength = PasswordStrength.MEDIUM))
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordScreenErrors() {
        Screen(
            state(
                passwordStrength = PasswordStrength.VERY_WEAK,
                passwordError = PasswordError.TooWeak,
                confirmPasswordError = ConfirmPasswordError.Mismatch,
            )
        )
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordScreenEmptyFields() {
        Screen(
            state(
                passwordError = PasswordError.Empty,
                confirmPasswordError = ConfirmPasswordError.Empty,
            )
        )
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordScreenTermsNotAcceptedSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(
                    sharedR.string.settings_change_password_terms_not_accepted_message
                ),
            ) {
                ScreenContent(state(passwordStrength = PasswordStrength.STRONG))
            }
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordScreenPasswordChangedSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(sharedR.string.settings_change_password_success_message),
            ) {
                ScreenContent(state(passwordStrength = PasswordStrength.STRONG))
            }
        }
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordScreenCurrentPassword() {
        Screen(state(passwordStrength = PasswordStrength.GOOD, isCurrentPassword = true))
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordScreenSaving() {
        Screen(state(passwordStrength = PasswordStrength.STRONG, step = ChangePasswordStep.Saving))
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordScreenParkAccount() {
        Screen(
            state(
                mode = ChangePasswordMode.ParkAccount("link"),
                passwordStrength = PasswordStrength.STRONG,
            )
        )
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordScreenTwoFactorAuthentication() {
        Screen(state(step = twoFactorStep(isPinError = false)))
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ChangePasswordScreenTwoFactorAuthenticationError() {
        Screen(state(step = twoFactorStep(isPinError = true)))
    }

    private fun twoFactorStep(isPinError: Boolean) = ChangePasswordStep.TwoFactorAuthentication(
        isPinError = isPinError,
        isVerifying = false,
        recoveryUrl = "https://mega.app/recovery",
    )

    private fun state(
        mode: ChangePasswordMode = ChangePasswordMode.ChangePassword,
        passwordStrength: PasswordStrength = PasswordStrength.INVALID,
        isCurrentPassword: Boolean = false,
        passwordError: PasswordError? = null,
        confirmPasswordError: ConfirmPasswordError? = null,
        step: ChangePasswordStep = ChangePasswordStep.Form,
    ) = ChangePasswordUiState(
        mode = mode,
        passwordStrength = passwordStrength,
        isCurrentPassword = isCurrentPassword,
        passwordError = passwordError,
        confirmPasswordError = confirmPasswordError,
        step = step,
        resultEvent = consumed(),
    )

    @Composable
    private fun Screen(uiState: ChangePasswordUiState) {
        AndroidThemeForPreviews {
            ScreenContent(uiState)
        }
    }

    @Composable
    private fun ScreenContent(uiState: ChangePasswordUiState) {
        ChangePasswordScreen(
            uiState = uiState,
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
