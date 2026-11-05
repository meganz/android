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
import mega.privacy.android.domain.entity.chat.RichPreview
import mega.privacy.android.domain.entity.chat.messages.meta.RichPreviewMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar

/**
 * Screenshot tests for the row of a chat room message with a rich link preview.
 *
 * Coil does not load images in preview rendering, so a preview handler supplies the image and
 * the icon of the preview.
 */
@OptIn(ExperimentalCoilApi::class)
class RichPreviewMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RichPreviewMessageRowOtherWithImage() {
        Row(isMine = false, withImages = true, isEdited = false, hasPreview = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RichPreviewMessageRowMineEditedWithoutImage() {
        Row(isMine = true, withImages = false, isEdited = true, hasPreview = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RichPreviewMessageRowOtherPreviewNotLoaded() {
        Row(isMine = false, withImages = false, isEdited = false, hasPreview = false)
    }

    @Composable
    private fun Row(isMine: Boolean, withImages: Boolean, isEdited: Boolean, hasPreview: Boolean) {
        val message = RichPreviewMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = true,
            isEditable = true,
            isMine = isMine,
            userHandle = 3L,
            reactions = emptyList(),
            status = ChatMessageStatus.SEEN,
            content = "Have a look at https://mega.io",
            rowId = 4L,
            chatRichPreviewInfo = RichPreview(
                title = "MEGA",
                description = "MEGA provides free cloud storage with convenient and powerful always-on privacy.",
                image = IMAGE.takeIf { withImages },
                imageFormat = null,
                icon = IMAGE.takeIf { withImages },
                iconFormat = null,
                url = "https://mega.io",
                domainName = "mega.io",
            ).takeIf { hasPreview },
            isEdited = isEdited,
        )
        AndroidThemeForPreviews {
            CompositionLocalProvider(LocalAsyncImagePreviewHandler provides previewHandler) {
                RichPreviewMessageRow(
                    item = ChatMessageItem.UserMessageItem(
                        message = message,
                        reactions = persistentListOf(),
                        showsForwardIcon = true,
                    ),
                    message = message,
                    links = persistentListOf("https://mega.io"),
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
                )
            }
        }
    }

    private val previewHandler = AsyncImagePreviewHandler { gradientBitmap().asImage() }

    private fun gradientBitmap(): Bitmap =
        Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawPaint(
                Paint().apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        240f,
                        240f,
                        0xFFD32F2F.toInt(),
                        0xFF7B1FA2.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        }

    private companion object {
        const val IMAGE = "AQIDBA=="
    }
}
