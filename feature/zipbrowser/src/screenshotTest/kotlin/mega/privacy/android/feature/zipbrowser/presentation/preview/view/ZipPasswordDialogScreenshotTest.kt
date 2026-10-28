package mega.privacy.android.feature.zipbrowser.presentation.preview.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * The rejected state adds an error line and recolours the field. It is only reachable after a
 * password has actually been refused, which no preview of the default state shows.
 */
class ZipPasswordDialogScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipPasswordDialogDefault() {
        AndroidThemeForPreviews {
            ZipPasswordDialog(onPasswordEntered = {}, onDismiss = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipPasswordDialogRejected() {
        AndroidThemeForPreviews {
            ZipPasswordDialog(
                onPasswordEntered = {},
                onDismiss = {},
                isPasswordIncorrect = true,
            )
        }
    }
}
