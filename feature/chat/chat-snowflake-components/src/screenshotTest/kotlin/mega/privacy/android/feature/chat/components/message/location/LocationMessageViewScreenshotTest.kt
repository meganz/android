package mega.privacy.android.feature.chat.components.message.location

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshot tests for [LocationMessageView], covering own and other messages with and without a
 * loaded map, and the edited indicator.
 *
 * Coil does not load images in preview rendering, so a preview handler supplies the map image.
 * While the map loads or when it fails, the message shows the same pin icon as when there is no
 * map, and the unit tests check those states, so no golden is recorded for them.
 */
@OptIn(ExperimentalCoilApi::class)
class LocationMessageViewScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LocationMessageViewNoMapMine() {
        LocationMessage(isMine = true, withMap = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LocationMessageViewNoMapOther() {
        LocationMessage(isMine = false, withMap = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LocationMessageViewMapMine() {
        LocationMessage(isMine = true, withMap = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LocationMessageViewMapOtherEdited() {
        LocationMessage(isMine = false, withMap = true, editedIndicator = "(edited)")
    }

    @Composable
    private fun LocationMessage(
        isMine: Boolean,
        withMap: Boolean,
        editedIndicator: String? = null,
    ) {
        AndroidThemeForPreviews {
            CompositionLocalProvider(
                LocalAsyncImagePreviewHandler provides mapHandler,
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    LocationMessageView(
                        isMine = isMine,
                        geolocation = "41°8'50'' N 8°37'4'' W",
                        mapPreview = MAP_MODEL.takeIf { withMap },
                        editedIndicator = editedIndicator,
                    )
                }
            }
        }
    }

    private val mapHandler = AsyncImagePreviewHandler { gradientBitmap().asImage() }

    private fun gradientBitmap(): Bitmap =
        Bitmap.createBitmap(512, 240, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawPaint(
                Paint().apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        512f,
                        240f,
                        0xFF8BC34A.toInt(),
                        0xFF2BA6DE.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        }

    private companion object {
        const val MAP_MODEL = "file:///map.png"
    }
}
