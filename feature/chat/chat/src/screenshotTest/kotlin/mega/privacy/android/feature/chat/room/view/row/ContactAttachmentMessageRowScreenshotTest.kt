package mega.privacy.android.feature.chat.room.view.row

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.ContactAttachmentMessage
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar

/**
 * Screenshot tests for the row of a chat room message with an attached contact.
 */
@OptIn(ExperimentalCoilApi::class)
class ContactAttachmentMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ContactAttachmentMessageRowOtherOnline() {
        Row(isMine = false, status = ContactItemStatus.Online, isVerified = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ContactAttachmentMessageRowMineNoStatus() {
        Row(isMine = true, status = ContactItemStatus.Unknown, isVerified = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ContactAttachmentMessageRowOtherVerified() {
        Row(isMine = false, status = ContactItemStatus.Online, isVerified = true)
    }

    @Composable
    private fun Row(isMine: Boolean, status: ContactItemStatus, isVerified: Boolean) {
        val message = ContactAttachmentMessage(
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
            contactEmail = "contact@mega.co.nz",
            contactUserName = "Contact Name",
            contactHandle = 5L,
            isMe = false,
            isContact = true,
            isVerified = isVerified,
        )
        AndroidThemeForPreviews {
            CompositionLocalProvider(
                LocalInspectionMode provides true,
                LocalAsyncImagePreviewHandler provides imageHandler,
            ) {
                ContactAttachmentMessageRow(
                    item = ChatMessageItem.UserMessageItem(
                        message = message,
                        reactions = persistentListOf(),
                        showsForwardIcon = true,
                    ),
                    message = message,
                    contactName = "Contact Name",
                    contactStatus = status,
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
                    onContactClick = {},
                )
            }
        }
    }

    private val imageHandler = AsyncImagePreviewHandler { gradientBitmap().asImage() }

    private fun gradientBitmap(): Bitmap =
        Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawPaint(
                Paint().apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        80f,
                        80f,
                        0xFF2BA6DE.toInt(),
                        0xFFF2C94C.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        }
}
