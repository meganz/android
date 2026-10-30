package mega.privacy.android.feature.chat.room.view.row

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.Giphy
import mega.privacy.android.domain.entity.chat.messages.meta.GiphyMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar

/**
 * Screenshot tests for the row of a chat room giphy message.
 *
 * Coil does not load images in preview rendering, so a preview handler supplies the giphy. The
 * spinner while the giphy loads is checked by the unit tests.
 */
@OptIn(ExperimentalCoilApi::class)
class GiphyMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GiphyMessageRowOtherLoaded() {
        Row(isMine = false, webpSize = SMALL_SIZE, width = 480, height = 270)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GiphyMessageRowMineLoaded() {
        Row(isMine = true, webpSize = SMALL_SIZE, width = 200, height = 200)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GiphyMessageRowOtherNotAutoPlayed() {
        Row(isMine = false, webpSize = LARGE_SIZE, width = 200, height = 150)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun GiphyMessageRowOtherInvalidSize() {
        Row(isMine = false, webpSize = LARGE_SIZE, width = 0, height = -1)
    }

    @Composable
    private fun Row(isMine: Boolean, webpSize: Int, width: Int, height: Int) {
        val message = GiphyMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = true,
            isEditable = false,
            isMine = isMine,
            userHandle = 3L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = null,
            rowId = 4L,
            chatGifInfo = Giphy(
                mp4Src = null,
                webpSrc = "giphy://media/abc/200.webp",
                title = "Cat",
                mp4Size = 0,
                webpSize = webpSize,
                width = width,
                height = height,
            ),
        )
        AndroidThemeForPreviews {
            CompositionLocalProvider(LocalAsyncImagePreviewHandler provides previewHandler) {
                GiphyMessageRow(
                    item = ChatMessageItem.UserMessageItem(
                        message = message,
                        reactions = persistentListOf(),
                        showsForwardIcon = true,
                    ),
                    message = message,
                    isSelectMode = false,
                    isSelected = false,
                    senderAvatar = ChatSenderAvatar(
                        name = "Ann",
                        imageFilePath = null,
                        color = 0xFF00ACC1.toInt(),
                    ),
                    callbacks = ChatMessageRowCallbacks(
                        onLongClick = {},
                        onSelectionChanged = { _, _ -> },
                        onForwardClick = {},
                        onNotSentClick = {},
                        onReactionClick = { _, _ -> },
                        onReactionLongClick = { _, _ -> },
                        onMoreReactionsClick = {},
                    ),
                    onGiphyClick = { _, _ -> },
                )
            }
        }
    }

    private val previewHandler = AsyncImagePreviewHandler { gradientBitmap().asImage() }

    private fun gradientBitmap(): Bitmap =
        Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawPaint(
                Paint().apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        480f,
                        270f,
                        0xFFE91E63.toInt(),
                        0xFFFFC107.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        }

    private companion object {
        const val SMALL_SIZE = 1024
        const val LARGE_SIZE = 5 * 1024 * 1024
    }
}
