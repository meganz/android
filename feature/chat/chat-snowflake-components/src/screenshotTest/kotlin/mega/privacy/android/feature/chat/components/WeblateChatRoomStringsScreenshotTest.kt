package mega.privacy.android.feature.chat.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.components.contact.state.ContactItemStatus
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.tokens.theme.DSTokens
import mega.privacy.android.core.test.weblate.WeblateContentDescriptionScreenshot
import mega.privacy.android.feature.chat.components.composer.ChatInputTextToolbar
import mega.privacy.android.feature.chat.components.message.contact.ContactAttachmentMessageView
import mega.privacy.android.feature.chat.components.message.file.FileMessageView
import mega.privacy.android.feature.chat.components.message.voiceclip.VoiceClipMessageView
import mega.privacy.android.feature.chat.components.reaction.AddReactionsSheetItem
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Weblate translator-reference screenshots for the chat room strings that no other golden shows.
 *
 * Content descriptions have no visible text, and the tap and hold hint shows in a popup that the
 * screenshot engine cannot capture. [WeblateContentDescriptionScreenshot] renders each component
 * with a tooltip bubble whose caret points at the control that the text belongs to.
 */
@OptIn(ExperimentalCoilApi::class)
class WeblateChatRoomStringsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ForwardContentDescription() = Frame(
        textId = sharedR.string.chat_message_forward_content_description,
        tooltipAlignment = Alignment.TopEnd,
        tooltipOffset = DpOffset(x = (-137).dp, y = 34.dp),
    ) {
        ChatMessageContainerSample(ChatMessageContainerPreviewParameter(isMine = true))
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ScrollToBottomContentDescription() = Frame(
        textId = sharedR.string.chat_scroll_to_bottom_content_description,
        tooltipOffset = DpOffset(x = 25.dp, y = 62.dp),
    ) {
        ScrollToBottomFab(
            unreadCount = 3,
            onClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun AddMoreReactionsContentDescription() = Frame(
        textId = sharedR.string.chat_add_more_reactions_content_description,
        tooltipAlignment = Alignment.TopEnd,
        tooltipOffset = DpOffset(x = (-23).dp, y = 64.dp),
    ) {
        AddReactionsSheetItem(
            onReactionClicked = {},
            onMoreReactionsClicked = {},
            modifier = Modifier.padding(16.dp),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun FilePreviewContentDescription() = Frame(
        textId = sharedR.string.chat_file_message_preview_content_description,
        height = 260.dp,
        tooltipOffset = DpOffset(x = 40.dp, y = 120.dp),
    ) {
        PreviewFileMessage(duration = null)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PlayVideoContentDescription() = Frame(
        textId = sharedR.string.chat_file_message_play_video_content_description,
        height = 260.dp,
        tooltipOffset = DpOffset(x = 105.dp, y = 110.dp),
    ) {
        PreviewFileMessage(duration = "01:34")
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PlayVoiceClipContentDescription() = Frame(
        textId = sharedR.string.chat_voice_clip_message_play_content_description,
        tooltipOffset = DpOffset(x = 31.dp, y = 64.dp),
    ) {
        VoiceClipMessageView(
            isMine = false,
            timestamp = "00:49",
            modifier = Modifier.padding(16.dp),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun PauseVoiceClipContentDescription() = Frame(
        textId = sharedR.string.chat_voice_clip_message_pause_content_description,
        tooltipOffset = DpOffset(x = 31.dp, y = 64.dp),
    ) {
        VoiceClipMessageView(
            isMine = false,
            timestamp = "00:24",
            isPlaying = true,
            playProgress = 0.5f,
            modifier = Modifier.padding(16.dp),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VerifiedContactContentDescription() = Frame(
        textId = sharedR.string.chat_contact_attachment_verified_content_description,
        tooltipOffset = DpOffset(x = 41.dp, y = 50.dp),
    ) {
        ContactAttachmentMessageView(
            isMine = false,
            userName = "User Name",
            email = "user@mega.co.nz",
            status = ContactItemStatus.Online,
            avatar = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(DSTokens.colors.background.inverse, CircleShape),
                )
            },
            isVerified = true,
            modifier = Modifier.padding(16.dp),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RecordVoiceClipContentDescription() = Frame(
        textId = sharedR.string.chat_composer_record_voice_clip_content_description,
        tooltipAlignment = Alignment.TopEnd,
        tooltipOffset = DpOffset(x = (-14).dp, y = 52.dp),
    ) {
        Composer()
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun TapAndHoldToRecordHint() = Frame(
        textId = sharedR.string.recording_less_than_second,
        tooltipAlignment = Alignment.TopEnd,
        tooltipOffset = DpOffset(x = (-14).dp, y = 52.dp),
    ) {
        Composer()
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun EmojiContentDescription() = Frame(
        textId = sharedR.string.chat_composer_emoji_content_description,
        tooltipAlignment = Alignment.TopEnd,
        tooltipOffset = DpOffset(x = (-57).dp, y = 52.dp),
    ) {
        Composer()
    }

    @Composable
    private fun Frame(
        @StringRes textId: Int,
        tooltipOffset: DpOffset,
        tooltipAlignment: Alignment = Alignment.TopStart,
        height: Dp = 160.dp,
        content: @Composable BoxScope.() -> Unit,
    ) {
        AndroidThemeForPreviews {
            WeblateContentDescriptionScreenshot(
                description = stringResource(textId),
                tooltipAlignment = tooltipAlignment,
                tooltipOffset = tooltipOffset,
            ) {
                Box(
                    modifier = Modifier
                        .width(360.dp)
                        .height(height)
                        .background(DSTokens.colors.background.pageBackground),
                    content = content,
                )
            }
        }
    }

    @Composable
    private fun Composer() {
        ChatInputTextToolbar(
            state = rememberTextFieldState(),
            placeholder = "Write message to “Team”…",
            showEmojiPicker = false,
            onAttachmentClick = {},
            onSendClick = {},
            onEmojiClick = {},
            onVoiceClipEvent = {},
            onRecordAudioPermissionDenied = {},
        )
    }

    @Composable
    private fun PreviewFileMessage(duration: String?) {
        CompositionLocalProvider(LocalAsyncImagePreviewHandler provides previewHandler) {
            FileMessageView(
                isMine = false,
                fileTypeResId = iconPackR.drawable.ic_video_medium_solid,
                preview = PREVIEW_MODEL,
                duration = duration,
                fileName = "Holiday.mp4",
                fileSize = "30 MB",
                modifier = Modifier.padding(16.dp),
            )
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

    private companion object {
        const val PREVIEW_MODEL = "file:///preview.jpg"
    }
}
