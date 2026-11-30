package mega.privacy.android.app.presentation.testpassword.view

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.privacy.android.app.presentation.testpassword.model.TestPasswordUIState
import mega.privacy.android.shared.original.core.ui.preview.CombinedThemePreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme

/**
 * Screenshot baselines for the Test password mode of [TestPasswordComposeView], which shows the
 * label of the password field.
 */
class TestPasswordComposeViewScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TestPasswordComposeViewTestPasswordMode() {
        OriginalTheme(isDark = isSystemInDarkTheme()) {
            TestPasswordComposeView(
                uiState = TestPasswordUIState(isUITestPasswordMode = true),
                onResetUserMessage = {},
                onCheckCurrentPassword = {},
                onTestPasswordClick = {},
                onCheckboxValueChanged = {},
                onDismiss = {},
                onResetPasswordVerificationState = {},
                onUserLogout = {},
                onResetUserLogout = {},
                onFinishedCopyingRecoveryKey = {},
                onResetFinishedCopyingRecoveryKey = {},
                onExhaustedPasswordAttempts = {},
                onResetExhaustedPasswordAttempts = {},
                onPrintRecoveryKey = {},
                onCopyRecoveryKey = {},
                onSaveRecoveryKey = {},
                onPrintRecoveryKeyConsumed = {},
                onPrintRecoveryKeyCompleted = {},
                onResetTimeoutError = {},
            )
        }
    }
}
