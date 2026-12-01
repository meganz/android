package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshots for [EditProfilePictureSheetContent].
 */
class EditProfilePictureSheetContentScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun EditProfilePictureSheetContentAllOptions() {
        AndroidThemeForPreviews {
            EditProfilePictureSheetContentForPreview(
                canChooseFromCloudDrive = true,
                canDeletePicture = true,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun EditProfilePictureSheetContentNoPicture() {
        AndroidThemeForPreviews {
            EditProfilePictureSheetContentForPreview(
                canChooseFromCloudDrive = false,
                canDeletePicture = false,
            )
        }
    }
}
