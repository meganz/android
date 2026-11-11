package mega.privacy.android.feature.auth.presentation.accountswitch.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class RemoveAccountDialogScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RemoveAccountDialog() {
        AndroidThemeForPreviews {
            RemoveAccountDialog(
                onRemoveClicked = {},
                onDismiss = {},
            )
        }
    }
}
