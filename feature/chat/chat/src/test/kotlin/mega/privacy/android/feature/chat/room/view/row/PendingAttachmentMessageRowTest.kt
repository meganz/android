package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.PendingMessageState
import mega.privacy.android.domain.entity.chat.messages.PendingFileAttachmentMessage
import mega.privacy.android.domain.entity.chat.messages.PendingVoiceClipMessage
import mega.privacy.android.domain.entity.pitag.PitagTrigger
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.chat.components.message.file.FILE_MESSAGE_VIEW_FILE_NAME_TAG
import mega.privacy.android.feature.chat.components.message.file.FILE_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG
import mega.privacy.android.feature.chat.components.message.file.FILE_MESSAGE_VIEW_PROGRESS_TAG
import mega.privacy.android.feature.chat.components.message.file.FILE_MESSAGE_VIEW_ROOT_TAG
import mega.privacy.android.feature.chat.components.message.voiceclip.VOICE_CLIP_MESSAGE_VIEW_LOAD_PROGRESS_TAG
import mega.privacy.android.feature.chat.components.message.voiceclip.VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG
import mega.privacy.android.feature.chat.components.message.voiceclip.VOICE_CLIP_MESSAGE_VIEW_TAG
import mega.privacy.android.feature.chat.components.message.voiceclip.VOICE_CLIP_MESSAGE_VIEW_TIMESTAMP_TAG
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class PendingAttachmentMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onNotSentClick = mock<(ChatMessageItem) -> Unit>()

    private val callbacks = ChatMessageRowCallbacks(
        onLongClick = {},
        onSelectionChanged = { _, _ -> },
        onForwardClick = {},
        onNotSentClick = onNotSentClick,
        onReactionClick = { _, _ -> },
        onReactionLongClick = { _, _ -> },
        onMoreReactionsClick = {},
    )

    private fun setFileRow(
        item: ChatMessageItem.UserMessageItem,
        message: PendingFileAttachmentMessage,
        uploadProgress: Float? = null,
        showPausedTransfersWarning: Boolean = false,
    ) {
        composeRule.setContent {
            PendingFileAttachmentMessageRow(
                item = item,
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

    private fun setVoiceClipRow(
        item: ChatMessageItem.UserMessageItem,
        message: PendingVoiceClipMessage,
        uploadProgress: Float? = null,
    ) {
        composeRule.setContent {
            PendingVoiceClipMessageRow(
                item = item,
                message = message,
                uploadProgress = uploadProgress,
                showPausedTransfersWarning = false,
                isSelectMode = false,
                isSelected = false,
                senderAvatar = null,
                callbacks = callbacks,
            )
        }
    }

    @Test
    fun `test that a tap on a pending file invokes onNotSentClick`() {
        val message = fileMessage()
        val item = item(message)
        setFileRow(item, message)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_ROOT_TAG, useUnmergedTree = true)
            .performClick()

        verify(onNotSentClick).invoke(item)
    }

    @Test
    fun `test that the pending file row shows the name and the progress when the upload has not started`() {
        val message = fileMessage()
        setFileRow(item(message), message)

        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_FILE_NAME_TAG, useUnmergedTree = true)
            .assertTextEquals("Report.pdf")
        composeRule.onNodeWithTag(FILE_MESSAGE_VIEW_PROGRESS_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `test that the pending file row shows the paused transfers warning when transfers are paused`() {
        val message = fileMessage()
        setFileRow(item(message), message, uploadProgress = 0.5f, showPausedTransfersWarning = true)

        composeRule.onNodeWithTag(
            FILE_MESSAGE_VIEW_PAUSED_TRANSFERS_WARNING_TAG,
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `test that a tap on a pending voice clip invokes onNotSentClick`() {
        val message = voiceClipMessage()
        val item = item(message)
        setVoiceClipRow(item, message)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_TAG, useUnmergedTree = true)
            .performClick()

        verify(onNotSentClick).invoke(item)
    }

    @Test
    fun `test that the pending voice clip row shows the duration, the progress and no enabled play button`() {
        val message = voiceClipMessage()
        setVoiceClipRow(item(message), message, uploadProgress = 0.3f)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_TIMESTAMP_TAG, useUnmergedTree = true)
            .assertTextEquals("0:49")
        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_LOAD_PROGRESS_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG, useUnmergedTree = true)
            .assertIsNotEnabled()
    }

    private fun item(message: PendingFileAttachmentMessage) = ChatMessageItem.UserMessageItem(
        message = message,
        reactions = persistentListOf(),
        showsForwardIcon = false,
    )

    private fun item(message: PendingVoiceClipMessage) = ChatMessageItem.UserMessageItem(
        message = message,
        reactions = persistentListOf(),
        showsForwardIcon = false,
    )

    private fun fileMessage() = PendingFileAttachmentMessage(
        chatId = 1L,
        msgId = 2L,
        time = 0L,
        isDeletable = true,
        isEditable = false,
        userHandle = 3L,
        fileType = PdfFileTypeInfo,
        reactions = emptyList(),
        status = ChatMessageStatus.SENDING,
        content = null,
        transferUniqueId = null,
        state = PendingMessageState.UPLOADING,
        nodeId = null,
        fileName = "Report.pdf",
        fileSize = 2048L,
        uriPath = UriPath("/storage/Report.pdf"),
        pitagTrigger = PitagTrigger.Picker,
    )

    private fun voiceClipMessage() = PendingVoiceClipMessage(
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
}
