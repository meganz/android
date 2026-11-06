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
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.PendingMessageState
import mega.privacy.android.domain.entity.chat.messages.PendingFileAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingVoiceClipMessage
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import kotlin.time.Duration.Companion.seconds

/**
 * Screenshot tests for the rows of attachments that the current user sent and that are not sent
 * yet. Coil does not load images in preview rendering, so a preview handler supplies the image
 * preview.
 */
@OptIn(ExperimentalCoilApi::class)
class PendingAttachmentMessageRowScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PendingFileAttachmentMessageRowNotStarted() {
        FileRow(uploadProgress = null)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PendingFileAttachmentMessageRowUploading() {
        FileRow(uploadProgress = 0.6f)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PendingFileAttachmentMessageRowTransfersPaused() {
        FileRow(uploadProgress = 0.6f, showPausedTransfersWarning = true)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PendingFileAttachmentMessageRowImageUploading() {
        FileRow(
            uploadProgress = 0.3f,
            fileName = "Beach.jpg",
            fileType = StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg"),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PendingVoiceClipMessageRowUploading() {
        VoiceClipRow(showPausedTransfersWarning = false)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PendingVoiceClipMessageRowTransfersPaused() {
        VoiceClipRow(showPausedTransfersWarning = true)
    }

    @Composable
    private fun FileRow(
        uploadProgress: Float?,
        showPausedTransfersWarning: Boolean = false,
        fileName: String = "Report.pdf",
        fileType: FileTypeInfo = PdfFileTypeInfo,
    ) {
        val message = PendingFileAttachmentMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = true,
            isEditable = false,
            userHandle = 3L,
            fileType = fileType,
            reactions = emptyList(),
            status = ChatMessageStatus.SENDING,
            content = null,
            transferUniqueId = null,
            state = PendingMessageState.UPLOADING,
            nodeId = null,
            fileName = fileName,
            fileSize = 31_457_280L,
            uriPath = UriPath("/storage/$fileName"),
            pitagTrigger = PitagTrigger.Picker,
        )
        AndroidThemeForPreviews {
            CompositionLocalProvider(
                LocalInspectionMode provides true,
                LocalAsyncImagePreviewHandler provides if (fileType is StaticImageFileTypeInfo) {
                    imagePreviewHandler
                } else {
                    LocalAsyncImagePreviewHandler.current
                },
            ) {
                PendingFileAttachmentMessageRow(
                    item = ChatMessageItem.UserMessageItem(
                        message = message,
                        reactions = persistentListOf(),
                        showsForwardIcon = false,
                    ),
                    message = message,
                    uploadProgress = uploadProgress,
                    showPausedTransfersWarning = showPausedTransfersWarning,
                    isSelectMode = false,
                    isSelected = false,
                    senderAvatar = null,
                    callbacks = callbacks,
                )
            }
        }
    }

    @Composable
    private fun VoiceClipRow(showPausedTransfersWarning: Boolean) {
        val message = PendingVoiceClipMessage(
            chatId = 1L,
            msgId = 2L,
            time = 0L,
            isDeletable = true,
            isEditable = false,
            userHandle = 3L,
            fileType = AudioFileTypeInfo(
                mimeType = "audio/mp4",
                extension = "m4a",
                duration = 49.seconds,
            ),
            reactions = emptyList(),
            status = ChatMessageStatus.SENDING,
            content = null,
            transferUniqueId = null,
            state = PendingMessageState.UPLOADING,
            nodeId = null,
            fileName = "voice.m4a",
            uriPath = UriPath("/storage/voice.m4a"),
        )
        AndroidThemeForPreviews {
            PendingVoiceClipMessageRow(
                item = ChatMessageItem.UserMessageItem(
                    message = message,
                    reactions = persistentListOf(),
                    showsForwardIcon = false,
                ),
                message = message,
                uploadProgress = 0.4f,
                showPausedTransfersWarning = showPausedTransfersWarning,
                isSelectMode = false,
                isSelected = false,
                senderAvatar = null,
                callbacks = callbacks,
            )
        }
    }

    private val callbacks = ChatMessageRowCallbacks(
        onLongClick = {},
        onSelectionChanged = { _, _ -> },
        onForwardClick = {},
        onNotSentClick = {},
        onReactionClick = { _, _ -> },
        onReactionLongClick = { _, _ -> },
        onMoreReactionsClick = {},
    )

    private val imagePreviewHandler = AsyncImagePreviewHandler { gradientBitmap().asImage() }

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
}
