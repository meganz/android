package mega.privacy.android.feature.chat.room.view.row

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.domain.entity.chat.ChatMessageStatus
import mega.privacy.android.domain.entity.chat.messages.VoiceClipMessage
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.feature.chat.components.message.voiceclip.VOICE_CLIP_MESSAGE_VIEW_LOAD_PROGRESS_TAG
import mega.privacy.android.feature.chat.components.message.voiceclip.VOICE_CLIP_MESSAGE_VIEW_PAUSE_ICON_TAG
import mega.privacy.android.feature.chat.components.message.voiceclip.VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG
import mega.privacy.android.feature.chat.components.message.voiceclip.VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG
import mega.privacy.android.feature.chat.room.model.ChatMessageItem
import mega.privacy.android.feature.chat.room.voiceclip.model.VoiceClipUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class VoiceClipMessageRowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val onShown = mock<() -> Unit>()
    private val onPlayOrPauseClick = mock<() -> Unit>()
    private val onSeek = mock<(Float) -> Unit>()
    private val onUnavailableClick = mock<() -> Unit>()

    private fun setRow(
        voiceClip: VoiceClipUiState?,
        message: VoiceClipMessage = voiceClipMessage(),
        isSelectMode: Boolean = false,
    ) {
        composeRule.setContent {
            Row(message = message, voiceClip = voiceClip, isSelectMode = isSelectMode)
        }
    }

    @Composable
    private fun Row(
        message: VoiceClipMessage,
        voiceClip: VoiceClipUiState?,
        isSelectMode: Boolean = false,
    ) {
        VoiceClipMessageRow(
            item = ChatMessageItem.UserMessageItem(
                message = message,
                reactions = persistentListOf(),
                showsForwardIcon = message.exists,
            ),
            message = message,
            voiceClip = voiceClip,
            isSelectMode = isSelectMode,
            isSelected = false,
            senderAvatar = null,
            callbacks = ChatMessageRowCallbacks(
                onLongClick = {},
                onSelectionChanged = { _, _ -> },
                onForwardClick = {},
                onNotSentClick = {},
                onReactionClick = { _, _ -> },
                onReactionLongClick = { _, _ -> },
                onMoreReactionsClick = {},
            ),
            onShown = onShown,
            onPlayOrPauseClick = onPlayOrPauseClick,
            onSeek = onSeek,
            onUnavailableClick = onUnavailableClick,
        )
    }

    @Test
    fun `test that the row asks to load the voice clip when it is shown`() {
        setRow(voiceClip = null)

        verify(onShown).invoke()
    }

    @Test
    fun `test that the row asks to load the voice clip again when the message changes`() {
        var message by mutableStateOf(voiceClipMessage())
        composeRule.setContent { Row(message = message, voiceClip = null) }

        message = voiceClipMessage(exists = false)
        composeRule.waitForIdle()

        verify(onShown, times(2)).invoke()
    }

    @Test
    fun `test that the row shows the load progress before the voice clip starts to load`() {
        setRow(voiceClip = null)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_LOAD_PROGRESS_TAG).assertExists()
        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun `test that the play button tap plays the voice clip when it is loaded`() {
        setRow(voiceClip = loaded())

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG).performClick()

        verify(onPlayOrPauseClick).invoke()
        verify(onUnavailableClick, never()).invoke()
    }

    @Test
    fun `test that the row shows the timestamp and the pause icon while the voice clip plays`() {
        setRow(voiceClip = loaded(isPlaying = true, timestamp = "0:12"))

        composeRule.onNodeWithText("0:12").assertExists()
        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PAUSE_ICON_TAG, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun `test that the play button tap tells that the voice clip is not available when it cannot load`() {
        setRow(voiceClip = VoiceClipUiState.Unavailable)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG).performClick()

        verify(onUnavailableClick).invoke()
        verify(onPlayOrPauseClick, never()).invoke()
    }

    @Test
    fun `test that the play button tap tells that the voice clip is not available when the message has no file`() {
        setRow(voiceClip = loaded(), message = voiceClipMessage(exists = false))

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG).performClick()

        verify(onUnavailableClick).invoke()
        verify(onPlayOrPauseClick, never()).invoke()
    }

    @Test
    fun `test that the waveform tap seeks the voice clip`() {
        setRow(voiceClip = loaded())

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_WAVEFORM_TAG, useUnmergedTree = true)
            .performClick()

        verify(onSeek).invoke(any())
    }

    @Test
    fun `test that the play button does not react in select mode`() {
        setRow(voiceClip = loaded(), isSelectMode = true)

        composeRule.onNodeWithTag(VOICE_CLIP_MESSAGE_VIEW_PLAY_BUTTON_TAG).assertIsNotEnabled()
    }

    private fun loaded(isPlaying: Boolean = false, timestamp: String = "0:30") =
        VoiceClipUiState.Loaded(
            duration = 30.seconds,
            position = 12.seconds.takeIf { isPlaying },
            isPlaying = isPlaying,
            timestamp = timestamp,
        )

    private fun voiceClipMessage(exists: Boolean = true) = VoiceClipMessage(
        chatId = 1L,
        msgId = 2L,
        time = 0L,
        isDeletable = true,
        isEditable = false,
        isMine = false,
        userHandle = 3L,
        reactions = emptyList(),
        status = ChatMessageStatus.SEEN,
        content = null,
        exists = exists,
        rowId = 4L,
        fileNode = mock<ChatDefaultFile>(),
        name = "voice_clip.m4a",
        size = 8L,
        duration = 30.seconds,
    )
}
