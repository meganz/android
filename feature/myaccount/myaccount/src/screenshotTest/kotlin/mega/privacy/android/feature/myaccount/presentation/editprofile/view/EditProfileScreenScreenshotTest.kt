package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshots for [EditProfileScreen], for an account that can change the name and the email and
 * for a business sub-user, which cannot.
 */
class EditProfileScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun EditProfileScreenDefault() {
        AndroidThemeForPreviews {
            EditProfileScreenForPreview(
                name = "Alice Anderson",
                email = "alice@example.com",
                canEditNameAndEmail = true,
                isPhoneNumberRegistered = true,
                canAddPhoneNumber = false,
                offlineFilesExist = true,
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun EditProfileScreenBusinessSubUser() {
        AndroidThemeForPreviews {
            EditProfileScreenForPreview(
                name = "Bob Brown",
                email = "bob@example.com",
                canEditNameAndEmail = false,
                isPhoneNumberRegistered = false,
                canAddPhoneNumber = true,
                offlineFilesExist = false,
            )
        }
    }
}
