package mega.privacy.android.domain.usecase.call

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallChanges
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.ChatSession
import mega.privacy.android.domain.entity.call.ChatSessionStatus
import mega.privacy.android.domain.entity.call.ChatSessionUpdatesResult
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.usecase.GetChatRoomUseCase
import mega.privacy.android.domain.usecase.contact.GetMyUserHandleUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatCallUpdatesUseCase
import mega.privacy.android.domain.usecase.meeting.MonitorChatSessionUpdatesUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorCallRingingOutUseCaseTest {
    private lateinit var underTest: MonitorCallRingingOutUseCase
    private lateinit var callUpdates: MutableSharedFlow<ChatCall>
    private lateinit var sessionUpdates: MutableSharedFlow<ChatSessionUpdatesResult>
    private lateinit var emissions: MutableList<Set<Long>>

    private val monitorChatCallUpdatesUseCase = mock<MonitorChatCallUpdatesUseCase>()
    private val monitorChatSessionUpdatesUseCase = mock<MonitorChatSessionUpdatesUseCase>()
    private val getCallHandleListUseCase = mock<GetCallHandleListUseCase>()
    private val getChatCallUseCase = mock<GetChatCallUseCase>()
    private val getChatRoomUseCase = mock<GetChatRoomUseCase>()
    private val getMyUserHandleUseCase = mock<GetMyUserHandleUseCase>()

    @BeforeEach
    fun setUp() = runTest {
        reset(
            monitorChatCallUpdatesUseCase,
            monitorChatSessionUpdatesUseCase,
            getCallHandleListUseCase,
            getChatCallUseCase,
            getChatRoomUseCase,
            getMyUserHandleUseCase,
        )
        callUpdates = MutableSharedFlow()
        sessionUpdates = MutableSharedFlow()
        emissions = mutableListOf()
        whenever(monitorChatCallUpdatesUseCase()).thenReturn(callUpdates)
        whenever(monitorChatSessionUpdatesUseCase()).thenReturn(sessionUpdates)
        whenever(getCallHandleListUseCase(ChatCallStatus.Unknown)).thenReturn(emptyList())
        whenever(getMyUserHandleUseCase()).thenReturn(MY_USER_HANDLE)
        stubChatRoom(isGroup = false, isMeeting = false)
        underTest = MonitorCallRingingOutUseCase(
            monitorChatCallUpdatesUseCase = monitorChatCallUpdatesUseCase,
            monitorChatSessionUpdatesUseCase = monitorChatSessionUpdatesUseCase,
            getCallHandleListUseCase = getCallHandleListUseCase,
            getChatCallUseCase = getChatCallUseCase,
            getChatRoomUseCase = getChatRoomUseCase,
            getMyUserHandleUseCase = getMyUserHandleUseCase,
        )
    }

    @Test
    fun `test that invoke emits an empty set when there are no calls`() = runMonitorTest {
        assertThat(emissions).containsExactly(emptySet<Long>())
    }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(value = ChatCallStatus::class, names = ["Joining", "InProgress"])
    fun `test that invoke emits the chat id when an outgoing one-to-one call joins`(
        status: ChatCallStatus,
    ) = runMonitorTest {
        callUpdates.emit(outgoingCall(status))

        assertThat(emissions.last()).containsExactly(CHAT_ID)
    }

    @ParameterizedTest(name = "isGroup {0}, isMeeting {1}")
    @MethodSource("provideGroupChatParameters")
    fun `test that invoke does not emit the chat id when the chat is not a one-to-one chat`(
        isGroup: Boolean,
        isMeeting: Boolean,
    ) = runMonitorTest {
        stubChatRoom(isGroup = isGroup, isMeeting = isMeeting)

        callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

        assertThat(emissions.last()).isEmpty()
    }

    @Test
    fun `test that invoke does not emit the chat id when the chat room is not found`() =
        runMonitorTest {
            whenever(getChatRoomUseCase(any())).thenReturn(null)

            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            assertThat(emissions.last()).isEmpty()
        }

    @Test
    fun `test that invoke reads the chat room only once when the call updates again`() =
        runMonitorTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.Joining))
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            verify(getChatRoomUseCase, times(1)).invoke(CHAT_ID)
        }

    @Test
    fun `test that invoke does not emit the chat id when the call is incoming`() = runMonitorTest {
        callUpdates.emit(outgoingCall(ChatCallStatus.InProgress, isOutgoing = false))

        assertThat(emissions.last()).isEmpty()
    }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(value = ChatCallStatus::class, names = ["Connecting", "WaitingRoom"])
    fun `test that invoke does not emit the chat id when the call is not joined yet`(
        status: ChatCallStatus,
    ) = runMonitorTest {
        callUpdates.emit(outgoingCall(status))

        assertThat(emissions.last()).isEmpty()
    }

    @Test
    fun `test that invoke removes the chat id when the session of the other user is in progress`() =
        runMonitorTest {
            val call = outgoingCall(ChatCallStatus.InProgress)
            callUpdates.emit(call)

            sessionUpdates.emit(ChatSessionUpdatesResult(session(OTHER_USER_HANDLE), call))

            assertThat(emissions).containsExactly(emptySet<Long>(), setOf(CHAT_ID), emptySet<Long>())
                .inOrder()
        }

    @Test
    fun `test that invoke does not remove the chat id when the own session from another client is in progress`() =
        runMonitorTest {
            val call = outgoingCall(ChatCallStatus.InProgress)
            callUpdates.emit(call)

            sessionUpdates.emit(ChatSessionUpdatesResult(session(MY_USER_HANDLE), call))

            assertThat(emissions.last()).containsExactly(CHAT_ID)
        }

    @Test
    fun `test that invoke does not remove the chat id when the session of the other user is not in progress`() =
        runMonitorTest {
            val call = outgoingCall(ChatCallStatus.InProgress)
            callUpdates.emit(call)

            sessionUpdates.emit(
                ChatSessionUpdatesResult(
                    session(OTHER_USER_HANDLE, ChatSessionStatus.Invalid),
                    call,
                )
            )

            assertThat(emissions.last()).containsExactly(CHAT_ID)
        }

    @Test
    fun `test that invoke removes the chat id when the call contains a session of the other user in progress`() =
        runMonitorTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.Joining))

            callUpdates.emit(
                outgoingCall(
                    ChatCallStatus.InProgress,
                    sessions = mapOf(CLIENT_ID to session(OTHER_USER_HANDLE)),
                )
            )

            assertThat(emissions.last()).isEmpty()
        }

    @Test
    fun `test that invoke removes the chat id when the outgoing ringing stops`() = runMonitorTest {
        callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

        callUpdates.emit(
            outgoingCall(
                ChatCallStatus.InProgress,
                changes = listOf(ChatCallChanges.OutgoingRingingStop),
            )
        )

        assertThat(emissions.last()).isEmpty()
    }

    @Test
    fun `test that invoke does not emit the chat id again when the call updates after the ringing stops`() =
        runMonitorTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))
            callUpdates.emit(
                outgoingCall(
                    ChatCallStatus.InProgress,
                    changes = listOf(ChatCallChanges.OutgoingRingingStop),
                )
            )

            callUpdates.emit(outgoingCall(ChatCallStatus.Connecting))
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            assertThat(emissions.last()).isEmpty()
        }

    @Test
    fun `test that invoke emits the chat id again when the call reconnects before an answer`() =
        runMonitorTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))
            callUpdates.emit(outgoingCall(ChatCallStatus.Connecting))
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            assertThat(emissions).containsExactly(
                emptySet<Long>(),
                setOf(CHAT_ID),
                emptySet<Long>(),
                setOf(CHAT_ID),
            ).inOrder()
        }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(
        value = ChatCallStatus::class,
        names = ["TerminatingUserParticipation", "Destroyed", "UserNoPresent"],
    )
    fun `test that invoke removes the chat id when the call ends`(
        status: ChatCallStatus,
    ) = runMonitorTest {
        callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

        callUpdates.emit(outgoingCall(status))

        assertThat(emissions.last()).isEmpty()
    }

    @Test
    fun `test that invoke emits the chat id for a new call in the same chat after the previous call stopped ringing`() =
        runMonitorTest {
            callUpdates.emit(
                outgoingCall(
                    ChatCallStatus.InProgress,
                    changes = listOf(ChatCallChanges.OutgoingRingingStop),
                )
            )
            callUpdates.emit(outgoingCall(ChatCallStatus.Destroyed))

            callUpdates.emit(outgoingCall(ChatCallStatus.Joining, callId = OTHER_CALL_ID))

            assertThat(emissions.last()).containsExactly(CHAT_ID)
        }

    @Test
    fun `test that invoke emits the chat id of a call that rings out when the collection starts`() =
        runTest(UnconfinedTestDispatcher()) {
            whenever(getCallHandleListUseCase(ChatCallStatus.Unknown)).thenReturn(listOf(CHAT_ID))
            whenever(getChatCallUseCase(CHAT_ID)).thenReturn(outgoingCall(ChatCallStatus.InProgress))

            backgroundScope.launch { underTest().toList(emissions) }

            assertThat(emissions.last()).containsExactly(CHAT_ID)
        }

    @Test
    fun `test that invoke continues when the current calls cannot be read`() =
        runTest(UnconfinedTestDispatcher()) {
            whenever(getCallHandleListUseCase(ChatCallStatus.Unknown))
                .thenThrow(RuntimeException("error"))
            backgroundScope.launch { underTest().toList(emissions) }

            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            assertThat(emissions.last()).containsExactly(CHAT_ID)
        }

    @Test
    fun `test that invoke continues when an update fails`() = runMonitorTest {
        whenever(getChatRoomUseCase(CHAT_ID)).thenThrow(RuntimeException("error"))
        callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))
        stubChatRoom(isGroup = false, isMeeting = false)

        callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

        assertThat(emissions.last()).containsExactly(CHAT_ID)
    }

    private fun runMonitorTest(block: suspend TestScope.() -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            backgroundScope.launch { underTest().toList(emissions) }
            block()
        }

    private suspend fun stubChatRoom(isGroup: Boolean, isMeeting: Boolean) {
        val chatRoom = mock<ChatRoom> {
            on { this.isGroup }.thenReturn(isGroup)
            on { this.isMeeting }.thenReturn(isMeeting)
        }
        whenever(getChatRoomUseCase(any())).thenReturn(chatRoom)
    }

    private fun outgoingCall(
        status: ChatCallStatus,
        isOutgoing: Boolean = true,
        callId: Long = CALL_ID,
        changes: List<ChatCallChanges> = listOf(ChatCallChanges.Status),
        sessions: Map<Long, ChatSession> = emptyMap(),
    ) = ChatCall(
        chatId = CHAT_ID,
        callId = callId,
        status = status,
        isOutgoing = isOutgoing,
        changes = changes,
        sessionByClientId = sessions,
    )

    private fun session(
        peerId: Long,
        status: ChatSessionStatus = ChatSessionStatus.Progress,
    ) = mock<ChatSession> {
        on { this.peerId }.thenReturn(peerId)
        on { this.status }.thenReturn(status)
    }

    private fun provideGroupChatParameters(): Stream<Arguments> = Stream.of(
        Arguments.of(true, false),
        Arguments.of(false, true),
        Arguments.of(true, true),
    )

    companion object {
        private const val CHAT_ID = 123L
        private const val CALL_ID = 456L
        private const val OTHER_CALL_ID = 789L
        private const val CLIENT_ID = 11L
        private const val MY_USER_HANDLE = 1L
        private const val OTHER_USER_HANDLE = 2L
    }
}
