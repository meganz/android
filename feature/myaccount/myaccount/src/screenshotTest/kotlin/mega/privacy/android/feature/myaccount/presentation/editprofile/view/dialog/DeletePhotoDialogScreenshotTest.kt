package mega.privacy.android.feature.myaccount.presentation.editprofile.view.dialog

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot for [DeletePhotoDialog].
 */
class DeletePhotoDialogScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun DeletePhotoDialogDefault() {
        AndroidThemeForPreviews {
            DeletePhotoDialog(onConfirm = {}, onDismiss = {})
        }
    }
}
