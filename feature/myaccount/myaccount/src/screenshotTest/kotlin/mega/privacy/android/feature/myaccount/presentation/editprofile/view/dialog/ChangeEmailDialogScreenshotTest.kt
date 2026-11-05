package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshots for [ChangeEmailDialog] with the current email address.
 */
class ChangeEmailDialogScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChangeEmailDialogDefault() {
        AndroidThemeForPreviews {
            ChangeEmailDialog(
                email = "alice@example.com",
                onConfirm = {},
                onDismiss = {},
            )
        }
    }
}
