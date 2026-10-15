package mega.privacy.android.feature.chat.sharedfiles.mapper

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.entity.chat.messages.NodeAttachmentMessage
import mega.privacy.android.domain.entity.node.chat.ChatDefaultFile
import mega.privacy.android.domain.entity.node.chat.ChatFile
import mega.privacy.android.domain.usecase.contact.GetParticipantFullNameUseCase
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFileSender
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyNoInteractions

class SharedFileMessageMapperTest {

    private lateinit var underTest: SharedFileMessageMapper

    private val getParticipantFullNameUseCase = mock<GetParticipantFullNameUseCase>()

    @BeforeEach
    fun setUp() {
        underTest = SharedFileMessageMapper(
            getParticipantFullNameUseCase = getParticipantFullNameUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(getParticipantFullNameUseCase)
    }

    @Test
    fun `test that invoke maps the message fields`() = runTest {
        val file = mock<ChatDefaultFile>()
        val message = message(isMine = false, file = file)

        val actual = underTest(message, chatRoom(isGroup = true))

        assertThat(actual.messageId).isEqualTo(MESSAGE_ID)
        assertThat(actual.timestamp).isEqualTo(TIMESTAMP)
        assertThat(actual.isDeletable).isTrue()
        assertThat(actual.file).isEqualTo(file)
    }

    @Test
    fun `test that invoke sets the sender to me when the current user sent the message`() =
        runTest {
            val actual = underTest(message(isMine = true), chatRoom(isGroup = true))

            assertThat(actual.sender).isEqualTo(SharedFileSender.Me)
            assertThat(actual.isMine).isTrue()
            verifyNoInteractions(getParticipantFullNameUseCase)
        }

    @Test
    fun `test that invoke sets the participant name as sender when the chat is a group`() =
        runTest {
            getParticipantFullNameUseCase.stub {
                on { invoke(OTHER_HANDLE) } doReturn PARTICIPANT_NAME
            }

            val actual = underTest(message(isMine = false), chatRoom(isGroup = true))

            assertThat(actual.sender).isEqualTo(SharedFileSender.Participant(PARTICIPANT_NAME))
            assertThat(actual.isMine).isFalse()
        }

    @Test
    fun `test that invoke sets an unknown participant as sender when the name lookup fails`() =
        runTest {
            getParticipantFullNameUseCase.stub {
                on { invoke(any()) } doThrow RuntimeException("boom")
            }

            val actual = underTest(message(isMine = false), chatRoom(isGroup = true))

            assertThat(actual.sender).isEqualTo(SharedFileSender.Participant(null))
        }

    @Test
    fun `test that invoke sets the chat title as sender when the chat is one to one`() =
        runTest {
            val actual = underTest(message(isMine = false), chatRoom(isGroup = false))

            assertThat(actual.sender).isEqualTo(SharedFileSender.Participant(CHAT_TITLE))
            verifyNoInteractions(getParticipantFullNameUseCase)
        }

    private fun message(isMine: Boolean, file: ChatFile = mock<ChatDefaultFile>()) =
        mock<NodeAttachmentMessage> {
            on { this.msgId } doReturn MESSAGE_ID
            on { this.userHandle } doReturn OTHER_HANDLE
            on { this.time } doReturn TIMESTAMP
            on { this.isDeletable } doReturn true
            on { this.isMine } doReturn isMine
            on { this.fileNode } doReturn file
        }

    private fun chatRoom(isGroup: Boolean) = mock<ChatRoom> {
        on { this.chatId } doReturn CHAT_ID
        on { this.isGroup } doReturn isGroup
        on { this.title } doReturn CHAT_TITLE
    }

    companion object {
        private const val CHAT_ID = 1L
        private const val MESSAGE_ID = 2L
        private const val OTHER_HANDLE = 4L
        private const val TIMESTAMP = 5L
        private const val CHAT_TITLE = "Chat title"
        private const val PARTICIPANT_NAME = "Participant"
    }
}
