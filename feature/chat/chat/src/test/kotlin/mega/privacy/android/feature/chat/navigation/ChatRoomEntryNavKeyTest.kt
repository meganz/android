package mega.privacy.android.feature.chat.navigation

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.feature.chat.files.mapper.ChatFileNavKeyMapper
import mega.privacy.android.feature.chat.room.actions.model.ChatRoomActionEvent
import mega.privacy.android.feature.chat.room.info.model.ChatRoomInfoUiState
import mega.privacy.android.feature.chat.room.view.previewChatRoomInfoUiState
import mega.privacy.android.navigation.destination.ChatInfoNavKey
import mega.privacy.android.navigation.destination.ContactInfoNavKey
import mega.privacy.android.navigation.destination.GroupChatInfoNavKey
import mega.privacy.android.navigation.destination.LegacyChatImageViewerNavKey
import mega.privacy.android.navigation.destination.LegacyMediaPlayerNavKey
import mega.privacy.android.navigation.destination.LegacyTextEditorNavKey
import mega.privacy.android.navigation.destination.PdfViewerNavKey
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ChatRoomEntryNavKeyTest {

    private val content = NodeContentUri.RemoteContentUri("http://127.0.0.1/file", false)
    private val message = mock<NodeAttachmentMessage>()

    @Test
    fun `test that chatInfoNavKey opens the chat info when the chat room is a note to self chat`() {
        val state = infoState(isNoteToSelf = true, isGroup = true, scheduledMeetingId = SCHED_ID)

        assertThat(state.chatInfoNavKey()).isEqualTo(ChatInfoNavKey(chatId = CHAT_ID))
    }

    @Test
    fun `test that chatInfoNavKey opens the chat info with the scheduled meeting id when the scheduled meeting is pending`() {
        val state = infoState(
            isGroup = true,
            isScheduledMeetingPending = true,
            scheduledMeetingId = SCHED_ID,
        )

        assertThat(state.chatInfoNavKey())
            .isEqualTo(ChatInfoNavKey(chatId = CHAT_ID, scheduledMeetingId = SCHED_ID))
    }

    @Test
    fun `test that chatInfoNavKey opens the group chat info when the scheduled meeting has ended`() {
        val state = infoState(isGroup = true, scheduledMeetingId = SCHED_ID)

        assertThat(state.chatInfoNavKey()).isEqualTo(GroupChatInfoNavKey(chatId = CHAT_ID))
    }

    @Test
    fun `test that chatInfoNavKey opens the group chat info when the meeting chat room is not active`() {
        val state = infoState(
            isGroup = true,
            isActive = false,
            isScheduledMeetingPending = true,
            scheduledMeetingId = SCHED_ID,
        )

        assertThat(state.chatInfoNavKey()).isEqualTo(GroupChatInfoNavKey(chatId = CHAT_ID))
    }

    @Test
    fun `test that chatInfoNavKey opens the group chat info when the chat room is a group`() {
        assertThat(infoState(isGroup = true).chatInfoNavKey())
            .isEqualTo(GroupChatInfoNavKey(chatId = CHAT_ID))
    }

    @Test
    fun `test that chatInfoNavKey opens the contact info when the chat room is a 1to1 chat`() {
        assertThat(infoState(isGroup = false).chatInfoNavKey())
            .isEqualTo(ContactInfoNavKey(chatId = CHAT_ID))
    }

    @Test
    fun `test that openFileNavKey opens the image viewer of the chat for an image`() {
        val messageIds = persistentListOf(1L, 2L)
        val navKey = LegacyChatImageViewerNavKey(chatId = CHAT_ID, nodeHandle = 3L)
        val mapper = mock<ChatFileNavKeyMapper> {
            on { invoke(message, FileNodeContent.ImageForChat(messageIds), false) } doReturn navKey
        }

        assertThat(
            ChatRoomActionEvent.OpenImageViewer(message, messageIds).openFileNavKey(mapper)
        ).isEqualTo(navKey)
    }

    @Test
    fun `test that openFileNavKey opens the media player for an audio or video file`() {
        val navKey = mock<LegacyMediaPlayerNavKey>()
        val mapper = mock<ChatFileNavKeyMapper> {
            on { invoke(message, FileNodeContent.AudioOrVideo(content), false) } doReturn navKey
        }

        assertThat(
            ChatRoomActionEvent.OpenMediaPlayer(message, content).openFileNavKey(mapper)
        ).isEqualTo(navKey)
    }

    @Test
    fun `test that openFileNavKey opens the PDF viewer for a PDF file`() {
        val navKey = mock<PdfViewerNavKey>()
        val mapper = mock<ChatFileNavKeyMapper> {
            on { invoke(message, FileNodeContent.Pdf(content), false) } doReturn navKey
        }

        assertThat(ChatRoomActionEvent.OpenPdf(message, content).openFileNavKey(mapper))
            .isEqualTo(navKey)
    }

    @Test
    fun `test that openFileNavKey opens the text editor of the chat message for a text file`() {
        val mapper = mock<ChatFileNavKeyMapper>()

        assertThat(
            ChatRoomActionEvent.OpenTextEditor(chatId = CHAT_ID, messageId = 4L)
                .openFileNavKey(mapper)
        ).isEqualTo(LegacyTextEditorNavKey(chatId = CHAT_ID, messageId = 4L))
        verifyNoInteractions(mapper)
    }

    @Test
    fun `test that openFileNavKey returns null when the event does not open a file`() {
        val mapper = mock<ChatFileNavKeyMapper>()

        assertThat(ChatRoomActionEvent.CopyText("text").openFileNavKey(mapper)).isNull()
        verifyNoInteractions(mapper)
    }

    private fun infoState(
        isGroup: Boolean,
        isNoteToSelf: Boolean = false,
        isActive: Boolean = true,
        isScheduledMeetingPending: Boolean = false,
        scheduledMeetingId: Long? = null,
    ): ChatRoomInfoUiState.Data {
        val state = previewChatRoomInfoUiState(isGroup = isGroup)
        return state.copy(
            chatRoom = state.chatRoom.copy(
                chatId = CHAT_ID,
                isNoteToSelf = isNoteToSelf,
                isActive = isActive,
            ),
            isScheduledMeetingPending = isScheduledMeetingPending,
            scheduledMeetingId = scheduledMeetingId,
        )
    }

    private companion object {
        const val CHAT_ID = 100L
        const val SCHED_ID = 200L
    }
}
