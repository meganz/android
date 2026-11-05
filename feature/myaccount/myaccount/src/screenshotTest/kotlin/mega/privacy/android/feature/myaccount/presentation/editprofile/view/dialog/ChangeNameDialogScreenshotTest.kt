package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshots for [ChangeNameDialog] with the current first name and last name.
 */
class ChangeNameDialogScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChangeNameDialogDefault() {
        AndroidThemeForPreviews {
            ChangeNameDialog(
                firstName = "Alice",
                lastName = "Anderson",
                onConfirm = { _, _ -> },
                onDismiss = {},
            )
        }
    }
}
