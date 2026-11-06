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
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.AttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.reactions.Reaction
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.model.ChatSenderAvatar
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Screenshot tests for the row of a file that a participant attached to the chat room.
 *
 * The node attachment message cannot be created outside the domain module, so the tests draw the
 * file row that [NodeAttachmentMessageRow] uses, with a test message that has the same file data.
 * Coil does not load images in preview rendering, so a preview handler supplies the preview.
 */
@OptIn(ExperimentalCoilApi::class)
class NodeAttachmentMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun NodeAttachmentMessageRowFileOther() {
        Row(isMine = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun NodeAttachmentMessageRowFileMine() {
        Row(isMine = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun NodeAttachmentMessageRowImagePreviewMine() {
        Row(
            isMine = true,
            fileName = "Beach.jpg",
            fileType = StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg"),
            hasPreview = true,
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun NodeAttachmentMessageRowVideoPreviewOther() {
        val duration = 94.seconds
        Row(
            isMine = false,
            fileName = "Holiday.mp4",
            fileType = VideoFileTypeInfo(
                mimeType = "video/mp4",
                extension = "mp4",
                duration = duration,
            ),
            duration = duration,
            hasPreview = true,
        )
    }

    @Composable
    private fun Row(
        isMine: Boolean,
        fileName: String = "Report.pdf",
        fileType: FileTypeInfo = PdfFileTypeInfo,
        duration: Duration? = null,
        hasPreview: Boolean = false,
    ) {
        val message = TestAttachmentMessage(
            isMine = isMine,
            fileName = fileName,
            fileType = fileType,
            duration = duration,
        )
        AndroidThemeForPreviews {
            CompositionLocalProvider(
                LocalInspectionMode provides true,
                LocalAsyncImagePreviewHandler provides previewHandler,
            ) {
                FileAttachmentMessageRow(
                    item = ChatMessageItem.UserMessageItem(
                        message = message,
                        reactions = persistentListOf(),
                        showsForwardIcon = true,
                    ),
                    message = message,
                    preview = PREVIEW_MODEL.takeIf { hasPreview },
                    loadProgress = null,
                    showPausedTransfersWarning = false,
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
                    onClick = {},
                )
            }
        }
    }

    private val previewHandler = AsyncImagePreviewHandler { gradientBitmap().asImage() }

    private fun gradientBitmap(): Bitmap =
        Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawPaint(
                Paint().apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        600f,
                        400f,
                        0xFF2BA6DE.toInt(),
                        0xFFF2C94C.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        }

    private data class TestAttachmentMessage(
        override val isMine: Boolean,
        override val fileName: String,
        override val fileType: FileTypeInfo,
        override val duration: Duration?,
    ) : AttachmentMessage {
        override val fileSize = 31_457_280L
        override val chatId = 1L
        override val msgId = 2L
        override val time = 0L
        override val isDeletable = true
        override val isEditable = false
        override val userHandle = 3L
        override val reactions = emptyList<Reaction>()
        override val status = ChatMessageStatus.SEEN
        override val content: String? = null
        override val rowId = 4L
    }

    private companion object {
        const val PREVIEW_MODEL = "file:///preview.jpg"
    }
}
