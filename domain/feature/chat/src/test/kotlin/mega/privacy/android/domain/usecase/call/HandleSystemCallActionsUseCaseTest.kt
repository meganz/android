package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.SystemCallAction
import mega.privacy.android.domain.entity.call.SystemCallDisconnectReason
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.repository.SystemCallRepository
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.chat.HoldChatCallUseCase
import mega.privacy.android.domain.usecase.meeting.EnableOrDisableAudioUseCase
import mega.privacy.android.domain.usecase.meeting.SetPendingToHangUpCallUseCase
import mega.privacy.android.domain.usecase.permisison.HasRecordAudioPermissionUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HandleSystemCallActionsUseCaseTest {
    private lateinit var underTest: HandleSystemCallActionsUseCase

    private val systemCallRepository = mock<SystemCallRepository>()
    private val getChatCallUseCase = mock<GetChatCallUseCase>()
    private val getChatRoomUseCase = mock<GetChatRoomUseCase>()
    private val answerChatCallUseCase = mock<AnswerChatCallUseCase>()
    private val hangChatCallByChatIdUseCase = mock<HangChatCallByChatIdUseCase>()
    private val setPendingToHangUpCallUseCase = mock<SetPendingToHangUpCallUseCase>()
    private val setIgnoredCallUseCase = mock<SetIgnoredCallUseCase>()
    private val ignoreIncomingCallAlertUseCase = mock<IgnoreIncomingCallAlertUseCase>()
    private val holdChatCallUseCase = mock<HoldChatCallUseCase>()
    private val enableOrDisableAudioUseCase = mock<EnableOrDisableAudioUseCase>()
    private val hasRecordAudioPermissionUseCase = mock<HasRecordAudioPermissionUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = HandleSystemCallActionsUseCase(
            systemCallRepository = systemCallRepository,
            getChatCallUseCase = getChatCallUseCase,
            getChatRoomUseCase = getChatRoomUseCase,
            answerChatCallUseCase = answerChatCallUseCase,
            hangChatCallByChatIdUseCase = hangChatCallByChatIdUseCase,
            setPendingToHangUpCallUseCase = setPendingToHangUpCallUseCase,
            setIgnoredCallUseCase = setIgnoredCallUseCase,
            ignoreIncomingCallAlertUseCase = ignoreIncomingCallAlertUseCase,
            holdChatCallUseCase = holdChatCallUseCase,
            enableOrDisableAudioUseCase = enableOrDisableAudioUseCase,
            hasRecordAudioPermissionUseCase = hasRecordAudioPermissionUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            systemCallRepository,
            getChatCallUseCase,
            getChatRoomUseCase,
            answerChatCallUseCase,
            hangChatCallByChatIdUseCase,
            setPendingToHangUpCallUseCase,
            setIgnoredCallUseCase,
            ignoreIncomingCallAlertUseCase,
            holdChatCallUseCase,
            enableOrDisableAudioUseCase,
            hasRecordAudioPermissionUseCase,
        )
        whenever(hasRecordAudioPermissionUseCase()).thenReturn(true)
    }

    @ParameterizedTest(name = "isMeeting: {0}, audio: {1}, isVideo: {2}")
    @MethodSource("provideAnswerParameters")
    fun `test that invoke answers the call with the call type of the system when the action is Answer`(
        isMeeting: Boolean?,
        expectedAudio: Boolean,
        isVideo: Boolean,
    ) = runTest {
        stubActions(SystemCallAction.Answer(CHAT_ID, isVideo))
        stubChatRoom(isGroup = isMeeting == true, isMeeting = isMeeting)

        underTest()

        verify(answerChatCallUseCase).invoke(
            chatId = CHAT_ID,
            video = isVideo,
            audio = expectedAudio,
        )
        verify(systemCallRepository, never()).disconnect(any(), any())
    }

    @ParameterizedTest(name = "isVideo: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke disconnects the system call and does not answer when the action is Answer and the record audio permission is not granted`(
        isVideo: Boolean,
    ) = runTest {
        stubActions(SystemCallAction.Answer(CHAT_ID, isVideo))
        stubChatRoom(isGroup = false, isMeeting = false)
        whenever(hasRecordAudioPermissionUseCase()).thenReturn(false)

        underTest()

        verify(systemCallRepository).disconnect(CHAT_ID, SystemCallDisconnectReason.Error)
        verifyNoInteractions(
            answerChatCallUseCase,
            hangChatCallByChatIdUseCase,
            setIgnoredCallUseCase,
            ignoreIncomingCallAlertUseCase,
        )
    }

    @ParameterizedTest(name = "status: {0}")
    @EnumSource(ChatCallStatus::class)
    fun `test that invoke hangs up the call when the action is Disconnect and the chat is not a group`(
        status: ChatCallStatus,
    ) = runTest {
        stubActions(SystemCallAction.Disconnect(CHAT_ID))
        whenever(getChatCallUseCase(CHAT_ID)).thenReturn(ChatCall(CHAT_ID, CALL_ID, status))
        stubChatRoom(isGroup = false, isMeeting = false)

        underTest()

        verify(hangChatCallByChatIdUseCase).invoke(CHAT_ID)
        verifyNoInteractions(setIgnoredCallUseCase, ignoreIncomingCallAlertUseCase)
    }

    @ParameterizedTest(name = "status: {0}")
    @EnumSource(ChatCallStatus::class, names = ["UserNoPresent"], mode = EnumSource.Mode.EXCLUDE)
    fun `test that invoke hangs up the call when the action is Disconnect and the local user joined the group call`(
        status: ChatCallStatus,
    ) = runTest {
        stubActions(SystemCallAction.Disconnect(CHAT_ID))
        whenever(getChatCallUseCase(CHAT_ID)).thenReturn(ChatCall(CHAT_ID, CALL_ID, status))
        stubChatRoom(isGroup = true, isMeeting = false)

        underTest()

        verify(hangChatCallByChatIdUseCase).invoke(CHAT_ID)
        verifyNoInteractions(setIgnoredCallUseCase, ignoreIncomingCallAlertUseCase)
    }

    @Test
    fun `test that invoke ignores the call when the action is Disconnect and the group call is ringing`() =
        runTest {
            stubActions(SystemCallAction.Disconnect(CHAT_ID))
            whenever(getChatCallUseCase(CHAT_ID)).thenReturn(
                ChatCall(CHAT_ID, CALL_ID, ChatCallStatus.UserNoPresent, isRinging = true)
            )
            stubChatRoom(isGroup = true, isMeeting = false)

            underTest()

            verify(setIgnoredCallUseCase).invoke(CHAT_ID)
            verify(ignoreIncomingCallAlertUseCase).invoke(CHAT_ID)
            verify(systemCallRepository).disconnect(CHAT_ID, SystemCallDisconnectReason.Rejected)
            verifyNoInteractions(hangChatCallByChatIdUseCase, setPendingToHangUpCallUseCase)
        }

    @ParameterizedTest(name = "isGroup: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke sets the call pending to hang up when the action is Disconnect and the call is not retrieved yet`(
        isGroup: Boolean,
    ) = runTest {
        stubActions(SystemCallAction.Disconnect(CHAT_ID))
        whenever(getChatCallUseCase(CHAT_ID)).thenReturn(null)
        stubChatRoom(isGroup = isGroup, isMeeting = false)

        underTest()

        verify(setPendingToHangUpCallUseCase).invoke(chatId = CHAT_ID, add = true)
        verify(ignoreIncomingCallAlertUseCase).invoke(CHAT_ID)
        verify(systemCallRepository).disconnect(CHAT_ID, SystemCallDisconnectReason.Rejected)
        verifyNoInteractions(hangChatCallByChatIdUseCase, setIgnoredCallUseCase)
    }

    @ParameterizedTest(name = "setOnHold: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke changes the hold state when the action is SetInactive or SetActive`(
        setOnHold: Boolean,
    ) = runTest {
        stubActions(
            if (setOnHold) SystemCallAction.SetInactive(CHAT_ID) else SystemCallAction.SetActive(CHAT_ID)
        )

        underTest()

        verify(holdChatCallUseCase).invoke(chatId = CHAT_ID, setOnHold = setOnHold)
    }

    @ParameterizedTest(name = "isMuted: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke enables or disables the audio when the action is Mute`(
        isMuted: Boolean,
    ) = runTest {
        stubActions(SystemCallAction.Mute(CHAT_ID, isMuted))

        underTest()

        verify(enableOrDisableAudioUseCase).invoke(chatId = CHAT_ID, enable = !isMuted)
    }

    @Test
    fun `test that invoke applies the next action when an action fails`() = runTest {
        stubActions(SystemCallAction.SetInactive(CHAT_ID), SystemCallAction.Mute(CHAT_ID, true))
        whenever(holdChatCallUseCase(any(), any())).thenThrow(RuntimeException("hold failed"))

        underTest()

        verify(enableOrDisableAudioUseCase).invoke(chatId = CHAT_ID, enable = false)
    }

    private fun stubActions(vararg actions: SystemCallAction) {
        whenever(systemCallRepository.monitorActions()).thenReturn(flowOf(*actions))
    }

    private suspend fun stubChatRoom(isGroup: Boolean, isMeeting: Boolean?) {
        val chatRoom = isMeeting?.let {
            mock<ChatRoom> {
                on { this.isGroup } doReturn isGroup
                on { this.isMeeting } doReturn isMeeting
            }
        }
        whenever(getChatRoomUseCase(CHAT_ID)).thenReturn(chatRoom)
    }

    private fun provideAnswerParameters(): Stream<Arguments> = Stream.of(
        Arguments.of(false, true, false),
        Arguments.of(false, true, true),
        Arguments.of(true, false, false),
        Arguments.of(true, false, true),
        Arguments.of(null, true, false),
        Arguments.of(null, true, true),
    )

    companion object {
        private const val CHAT_ID = 123L
        private const val CALL_ID = 456L
    }
}
