package mega.privacy.android.app.presentation.imagepreview.view

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.privacy.android.shared.original.core.ui.theme.OriginalTheme

/**
 * Baselines for the bottom bar of the media preview, recorded before the floating toolbar
 * revamp (AND-25891) moves the file name and the counter to the top app bar.
 *
 * The top app bar has no golden. It decides which actions show in `produceState`, and a preview
 * does not run effects, so a golden would show only the back button.
 */
class ImagePreviewBottomBarScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ImagePreviewBottomBarOneFile() {
        BottomBar(imageName = "IMG_20261105_101530.jpg", imageIndex = "")
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ImagePreviewBottomBarManyFiles() {
        BottomBar(imageName = "IMG_20261105_101530.jpg", imageIndex = "25 of 10,003")
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun ImagePreviewBottomBarLongFileName() {
        BottomBar(
            imageName = "Holiday in New Zealand with the whole family and friends 2026 - final edit.jpg",
            imageIndex = "3 of 12",
        )
    }

    @Composable
    private fun BottomBar(imageName: String, imageIndex: String) {
        OriginalTheme(isDark = isSystemInDarkTheme()) {
            Surface(color = MaterialTheme.colors.background) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    ImagePreviewBottomBar(imageName = imageName, imageIndex = imageIndex)
                }
            }
        }
    }
}
