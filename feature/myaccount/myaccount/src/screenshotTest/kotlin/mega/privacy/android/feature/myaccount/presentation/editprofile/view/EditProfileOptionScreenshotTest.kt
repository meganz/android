package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot for [EditProfileOption].
 */
class EditProfileOptionScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun EditProfileOptionDefault() {
        AndroidThemeForPreviews {
            EditProfileOption(
                text = "Change name",
                onClick = {},
            )
        }
    }
}
