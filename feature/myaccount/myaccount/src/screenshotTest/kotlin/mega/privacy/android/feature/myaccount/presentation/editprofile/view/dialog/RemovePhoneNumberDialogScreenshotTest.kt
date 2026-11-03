package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshots for [RemovePhoneNumberDialog], one for the removal and one for the modification of
 * the phone number.
 */
class RemovePhoneNumberDialogScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RemovePhoneNumberDialogRemove() {
        AndroidThemeForPreviews {
            RemovePhoneNumberDialog(isModify = false, onConfirm = {}, onDismiss = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RemovePhoneNumberDialogModify() {
        AndroidThemeForPreviews {
            RemovePhoneNumberDialog(isModify = true, onConfirm = {}, onDismiss = {})
        }
    }
}
