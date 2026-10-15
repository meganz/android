package mega.privacy.android.feature.chat.components.message.richlink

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
import mega.privacy.android.feature.chat.components.ChatBubble

/**
 * Screenshot tests for [ChatRichLinkMessage] and [RichLinkContentView], covering own and other
 * messages, a small image, and a card without an image or a description.
 *
 * Coil does not load images in preview rendering, so a preview handler supplies the image and
 * the icon. The unit tests check the loading and error states, because the card then only
 * removes the image area.
 */
@OptIn(ExperimentalCoilApi::class)
class ChatRichLinkMessageScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRichLinkMessageMine() {
        RichLinkMessage(isMine = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ChatRichLinkMessageOther() {
        RichLinkMessage(isMine = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RichLinkContentViewSmallImage() {
        RichLinkContent(
            contentTitle = "Holiday photos",
            contentDescription = "2 folders and 34 files\n120 MB",
            image = IMAGE_MODEL,
            isFullImage = false,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RichLinkContentViewWithoutImageAndDescription() {
        RichLinkContent(
            contentTitle = "This chat link is no longer available",
            contentDescription = null,
            image = null,
            isFullImage = true,
        )
    }

    @Composable
    private fun RichLinkMessage(isMine: Boolean) {
        PreviewContent {
            ChatRichLinkMessage(
                isMine = isMine,
                title = "MEGA",
                contentTitle = "MEGA: Protect your Online Privacy",
                contentDescription = "MEGA provides free cloud storage with convenient and " +
                        "powerful always-on privacy. Claim your free 20 GB now.",
                content = "Look at this https://mega.io",
                links = listOf("https://mega.io"),
                editedIndicator = null,
                host = "mega.io",
                image = IMAGE_MODEL,
                icon = ICON_MODEL,
            )
        }
    }

    @Composable
    private fun RichLinkContent(
        contentTitle: String,
        contentDescription: String?,
        image: Any?,
        isFullImage: Boolean,
    ) {
        PreviewContent {
            ChatBubble(
                isMine = false,
                subContent = {
                    RichLinkContentView(
                        contentTitle = contentTitle,
                        contentDescription = contentDescription,
                        host = "mega.app",
                        image = image,
                        icon = ICON_MODEL,
                        isFullImage = isFullImage,
                    )
                },
            ) {}
        }
    }

    @Composable
    private fun PreviewContent(content: @Composable () -> Unit) {
        AndroidThemeForPreviews {
            CompositionLocalProvider(LocalAsyncImagePreviewHandler provides imageHandler) {
                Box(modifier = Modifier.padding(12.dp)) {
                    content()
                }
            }
        }
    }

    private val imageHandler = AsyncImagePreviewHandler { gradientBitmap().asImage() }

    private fun gradientBitmap(): Bitmap =
        Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawPaint(
                Paint().apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        200f,
                        200f,
                        0xFF2BA6DE.toInt(),
                        0xFFF2C94C.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        }

    private companion object {
        const val IMAGE_MODEL = "file:///image.jpg"
        const val ICON_MODEL = "file:///icon.png"
    }
}
