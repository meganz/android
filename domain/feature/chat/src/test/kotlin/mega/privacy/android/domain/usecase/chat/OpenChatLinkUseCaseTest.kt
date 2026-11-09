package mega.privacy.android.domain.usecase.chat

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.ChatRequest
import mega.privacy.android.domain.entity.ChatRequestType
import mega.privacy.android.domain.entity.ChatRoomPermission
import mega.privacy.android.domain.entity.chat.ChatPreview
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.exception.ChatRoomDoesNotExistException
import mega.privacy.android.domain.usecase.CheckChatLinkUseCase
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.chat.link.JoinPublicChatUseCase
import mega.privacy.android.domain.usecase.chat.link.OpenChatPreviewUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.mock
import org.mockito.Mockito.reset
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OpenChatLinkUseCaseTest {
    private lateinit var underTest: OpenChatLinkUseCase

    private val openChatPreviewUseCase = mock<OpenChatPreviewUseCase>()
    private val joinPublicChatUseCase = mock<JoinPublicChatUseCase>()
    private val checkChatLinkUseCase = mock<CheckChatLinkUseCase>()
    private val getChatRoomUseCase = mock<GetChatRoomUseCase>()
    private val setChatOpeningWithLinkUseCase = mock<SetChatOpeningWithLinkUseCase>()

    @BeforeAll
    fun setup() {
        underTest = OpenChatLinkUseCase(
            openChatPreviewUseCase = openChatPreviewUseCase,
            joinPublicChatUseCase = joinPublicChatUseCase,
            checkChatLinkUseCase = checkChatLinkUseCase,
            getChatRoomUseCase = getChatRoomUseCase,
            setChatOpeningWithLinkUseCase = setChatOpeningWithLinkUseCase,
        )
    }

    @BeforeEach
    fun reset() {
        reset(
            openChatPreviewUseCase,
            joinPublicChatUseCase,
            checkChatLinkUseCase,
            getChatRoomUseCase,
            setChatOpeningWithLinkUseCase
        )
    }

    @Test
    fun `test that invoke rejoins the chat when the user previously joined it`() = runTest {
        val chatLink = "chatLink"
        val chatId = 1L
        val chatPublicHandle = 2L

        val chatRequest = ChatRequest(
            type = ChatRequestType.LoadPreview,
            requestString = null,
            tag = 0,
            number = 0,
            numRetry = 0,
            flag = false,
            peersList = null,
            chatHandle = chatId,
            userHandle = chatPublicHandle,
            privilege = 0,
            text = null,
            link = null,
            peersListByChatHandle = null,
            handleList = null,
            paramType = null
        )

        val chatRoom = ChatRoom(
            chatId = chatId,
            ownPrivilege = ChatRoomPermission.Standard,
            numPreviewers = 0,
            peerPrivilegesByHandles = emptyMap(),
            peerCount = 0,
            peerHandlesList = emptyList(),
            peerPrivilegesList = emptyList(),
            isGroup = false,
            isPublic = true,
            isPreview = false,
            authorizationToken = null,
            title = "Chat Room",
            hasCustomTitle = false,
            unreadCount = 0,
            userTyping = 0,
            userHandle = 0,
            isActive = false,
            isArchived = false,
            retentionTime = 0,
            creationTime = 0,
            isMeeting = false,
            isWaitingRoom = false,
            isOpenInvite = false,
            isNoteToSelf = false,
            isSpeakRequest = false
        )

        whenever(openChatPreviewUseCase(chatLink)).thenReturn(ChatPreview(chatRequest, true))
        whenever(getChatRoomUseCase(chatId)).thenReturn(chatRoom)
        whenever(joinPublicChatUseCase(chatId)).thenReturn(Unit)

        underTest.invoke(chatLink, null)

        verify(openChatPreviewUseCase).invoke(chatLink)
        verify(getChatRoomUseCase).invoke(chatId)
        verify(setChatOpeningWithLinkUseCase).invoke(chatId)
        verify(joinPublicChatUseCase).invoke(chatId, chatPublicHandle)
    }

    @Test
    fun `test that exception is thrown when chat room does not exist`() = runTest {
        val chatId = 1L
        val chatPublicHandle = 2L
        val chatLink = "chatLink"
        val chatRequest = ChatRequest(
            type = ChatRequestType.LoadPreview,
            requestString = null,
            tag = 0,
            number = 0,
            numRetry = 0,
            flag = false,
            peersList = null,
            chatHandle = chatId,
            userHandle = chatPublicHandle,
            privilege = 0,
            text = null,
            link = null,
            peersListByChatHandle = null,
            handleList = null,
            paramType = null
        )

        val chatPreview = ChatPreview(chatRequest, false)

        whenever(checkChatLinkUseCase(chatLink)).thenReturn(chatRequest)
        whenever(getChatRoomUseCase(chatId)).thenReturn(null)
        whenever(openChatPreviewUseCase(chatLink)).thenReturn(chatPreview)

        assertThrows<ChatRoomDoesNotExistException> {
            underTest.invoke(chatLink)
        }
    }

    @Test
    fun `test that invoke does not join the chat when the user did not previously join it`() =
        runTest {
            val chatLink = "chatLink"
            val chatId = 1L
            whenever(openChatPreviewUseCase(chatLink)).thenReturn(
                ChatPreview(createChatRequest(chatId = chatId, chatPublicHandle = 2L), false)
            )
            whenever(getChatRoomUseCase(chatId)).thenReturn(createChatRoom(chatId = chatId))

            val actual = underTest.invoke(chatLink, chatId)

            assertThat(actual).isEqualTo(chatId)
            verify(setChatOpeningWithLinkUseCase, never()).invoke(any())
            verify(joinPublicChatUseCase, never()).invoke(any(), anyOrNull())
        }

    private fun createChatRequest(chatId: Long, chatPublicHandle: Long) = ChatRequest(
        type = ChatRequestType.LoadPreview,
        requestString = null,
        tag = 0,
        number = 0,
        numRetry = 0,
        flag = false,
        peersList = null,
        chatHandle = chatId,
        userHandle = chatPublicHandle,
        privilege = 0,
        text = null,
        link = null,
        peersListByChatHandle = null,
        handleList = null,
        paramType = null
    )

    private fun createChatRoom(chatId: Long) = ChatRoom(
        chatId = chatId,
        ownPrivilege = ChatRoomPermission.ReadOnly,
        numPreviewers = 0,
        peerPrivilegesByHandles = emptyMap(),
        peerCount = 0,
        peerHandlesList = emptyList(),
        peerPrivilegesList = emptyList(),
        isGroup = true,
        isPublic = true,
        isPreview = true,
        authorizationToken = null,
        title = "Chat Room",
        hasCustomTitle = false,
        unreadCount = 0,
        userTyping = 0,
        userHandle = 0,
        isActive = false,
        isArchived = false,
        retentionTime = 0,
        creationTime = 0,
        isMeeting = false,
        isWaitingRoom = false,
        isOpenInvite = false,
        isNoteToSelf = false,
        isSpeakRequest = false
    )
}
