package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.exception.ChangeEmailException

/**
 * Screenshots for [ChangeEmailResultDialog], one for each result of the request to change the
 * email address.
 */
class ChangeEmailResultDialogScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChangeEmailResultDialogSuccess() {
        AndroidThemeForPreviews {
            ChangeEmailResultDialog(result = Result.success("alice@example.com"), onDismiss = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChangeEmailResultDialogEmailInUse() {
        AndroidThemeForPreviews {
            ChangeEmailResultDialog(
                result = Result.failure(ChangeEmailException.EmailInUse),
                onDismiss = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChangeEmailResultDialogAlreadyRequested() {
        AndroidThemeForPreviews {
            ChangeEmailResultDialog(
                result = Result.failure(ChangeEmailException.AlreadyRequested),
                onDismiss = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChangeEmailResultDialogTooManyAttempts() {
        AndroidThemeForPreviews {
            ChangeEmailResultDialog(
                result = Result.failure(ChangeEmailException.TooManyAttemptsException),
                onDismiss = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChangeEmailResultDialogError() {
        AndroidThemeForPreviews {
            ChangeEmailResultDialog(
                result = Result.failure(ChangeEmailException.Unknown(-1)),
                onDismiss = {},
            )
        }
    }
}
