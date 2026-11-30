package mega.privacy.android.app.presentation.imagepreview.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemeScreenshotPreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * The top app bar of the media preview when the floating toolbar flag is enabled. The bar is drawn
 * over a gradient so that the screenshot shows its translucent surface, because in the app the bar
 * is drawn over the photo.
 */
class ImagePreviewTopAppBarScreenshotTest {

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun FavouriteManyFiles() {
        TopAppBarOverPhoto(isFavourite = true, currentPage = 25, pageCount = 10_003)
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun NotFavouriteManyFiles() {
        TopAppBarOverPhoto(isFavourite = false, currentPage = 25, pageCount = 10_003)
    }

    @PreviewTest
    @CombinedThemeScreenshotPreviews
    @Composable
    fun NotFavouriteOneFile() {
        TopAppBarOverPhoto(isFavourite = false, currentPage = 1, pageCount = 1)
    }

    @Composable
    private fun TopAppBarOverPhoto(isFavourite: Boolean, currentPage: Int, pageCount: Int) {
        AndroidThemeForPreviews {
            Box(
                modifier = Modifier.background(
                    Brush.horizontalGradient(listOf(Color(0xFF1B5E20), Color(0xFFFFB74D)))
                )
            ) {
                ImagePreviewTopAppBar(
                    fileName = "IMG_20261130_101530.jpg",
                    currentPage = currentPage,
                    pageCount = pageCount,
                    isFavourite = isFavourite,
                    showFavourite = true,
                    showInfo = true,
                    showMore = true,
                    onClickBack = {},
                    onClickFavourite = {},
                    onClickInfo = {},
                    onClickMore = {},
                )
            }
        }
    }
}
