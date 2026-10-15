package mega.privacy.android.feature.chat.components.message.giphy

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot tests for [GiphyMessagePlaceHolder], covering the loading and the GIF icon states.
 */
class GiphyMessagePlaceHolderScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GiphyMessagePlaceHolderLoading() {
        PlaceHolder(isLoading = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GiphyMessagePlaceHolderGifIcon() {
        PlaceHolder(isLoading = false)
    }

    @Composable
    private fun PlaceHolder(isLoading: Boolean) {
        AndroidThemeForPreviews {
            Box(modifier = Modifier.padding(12.dp)) {
                GiphyMessagePlaceHolder(width = 256.dp, height = 144.dp, isLoading = isLoading)
            }
        }
    }
}
