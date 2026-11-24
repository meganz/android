package mega.privacy.android.data.repository.call

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.ChatCall
import mega.privacy.android.domain.entity.call.ChatCallChanges
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.ChatSession
import mega.privacy.android.domain.entity.call.ChatSessionStatus
import mega.privacy.android.domain.entity.call.ChatSessionUpdatesResult
import mega.privacy.android.domain.entity.call.OutgoingCallsState
import mega.privacy.android.domain.entity.call.UnansweredOutgoingCall
import mega.privacy.android.domain.entity.chat.ChatRoom
import mega.privacy.android.domain.repository.CallRepository
import mega.privacy.android.domain.repository.ChatRepository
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
class OutgoingCallRepositoryImplTest {
    private lateinit var underTest: OutgoingCallRepositoryImpl
    private lateinit var callUpdates: MutableSharedFlow<ChatCall>
    private lateinit var sessionUpdates: MutableSharedFlow<ChatSessionUpdatesResult>

    private val callRepository = mock<CallRepository>()
    private val chatRepository = mock<ChatRepository>()

    private val state: OutgoingCallsState
        get() = underTest.monitorOutgoingCallsState().value

    @BeforeEach
    fun setUp() = runTest {
        reset(callRepository, chatRepository)
        callUpdates = MutableSharedFlow()
        sessionUpdates = MutableSharedFlow()
        whenever(callRepository.monitorChatCallUpdates()).thenReturn(callUpdates)
        whenever(callRepository.monitorChatSessionUpdates()).thenReturn(sessionUpdates)
        whenever(callRepository.getCallChatIdList(ChatCallStatus.Unknown)).thenReturn(emptyList())
        whenever(chatRepository.getMyUserHandle()).thenReturn(MY_USER_HANDLE)
        stubChatRoom(isGroup = false, isMeeting = false)
    }

    @Test
    fun `test that monitorOutgoingCallsState has an empty state when there are no calls`() =
        runRepositoryTest {
            assertThat(state).isEqualTo(OutgoingCallsState())
        }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(
        value = ChatCallStatus::class,
        names = ["Connecting", "WaitingRoom", "Joining", "InProgress"],
    )
    fun `test that monitorOutgoingCallsState contains the call when an outgoing one-to-one call participates`(
        status: ChatCallStatus,
    ) = runRepositoryTest {
        callUpdates.emit(outgoingCall(status))

        assertThat(state.unansweredCalls).containsExactly(unansweredCall(status, isOneToOne = true))
    }

    @ParameterizedTest(name = "isGroup {0}, isMeeting {1}")
    @MethodSource("provideGroupChatParameters")
    fun `test that monitorOutgoingCallsState contains the call as not one-to-one when the chat is a group chat or a meeting`(
        isGroup: Boolean,
        isMeeting: Boolean,
    ) = runRepositoryTest {
        stubChatRoom(isGroup = isGroup, isMeeting = isMeeting)

        callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

        assertThat(state.unansweredCalls)
            .containsExactly(unansweredCall(ChatCallStatus.InProgress, isOneToOne = false))
    }

    @Test
    fun `test that monitorOutgoingCallsState updates the status when the call status changes`() =
        runRepositoryTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.Connecting))
            assertThat(state.unansweredCalls)
                .containsExactly(unansweredCall(ChatCallStatus.Connecting))

            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            assertThat(state.unansweredCalls)
                .containsExactly(unansweredCall(ChatCallStatus.InProgress))
        }

    @Test
    fun `test that monitorOutgoingCallsState does not contain the call when the chat room is not found`() =
        runRepositoryTest {
            whenever(chatRepository.getChatRoom(any())).thenReturn(null)

            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            assertThat(state.unansweredCalls).isEmpty()
        }

    @Test
    fun `test that monitorOutgoingCallsState reads the chat room only once when the call updates again`() =
        runRepositoryTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.Joining))
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            verify(chatRepository, times(1)).getChatRoom(CHAT_ID)
        }

    @Test
    fun `test that monitorOutgoingCallsState does not contain the call when the call is incoming`() =
        runRepositoryTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress, isOutgoing = false))

            assertThat(state.unansweredCalls).isEmpty()
        }

    @Test
    fun `test that monitorOutgoingCallsState marks the call as answered when the session of the other user is in progress`() =
        runRepositoryTest {
            val call = outgoingCall(ChatCallStatus.InProgress)
            callUpdates.emit(call)
            assertThat(state.unansweredCalls)
                .containsExactly(unansweredCall(ChatCallStatus.InProgress))

            sessionUpdates.emit(ChatSessionUpdatesResult(session(OTHER_USER_HANDLE), call))

            assertThat(state).isEqualTo(OutgoingCallsState(answeredCallIds = setOf(CALL_ID)))
        }

    @Test
    fun `test that monitorOutgoingCallsState marks the group call as answered when the session of another user is in progress`() =
        runRepositoryTest {
            stubChatRoom(isGroup = true, isMeeting = false)
            val call = outgoingCall(ChatCallStatus.InProgress)
            callUpdates.emit(call)

            sessionUpdates.emit(ChatSessionUpdatesResult(session(OTHER_USER_HANDLE), call))

            assertThat(state).isEqualTo(OutgoingCallsState(answeredCallIds = setOf(CALL_ID)))
        }

    @Test
    fun `test that monitorOutgoingCallsState keeps the call when the own session from another client is in progress`() =
        runRepositoryTest {
            val call = outgoingCall(ChatCallStatus.InProgress)
            callUpdates.emit(call)

            sessionUpdates.emit(ChatSessionUpdatesResult(session(MY_USER_HANDLE), call))

            assertThat(state.unansweredCalls)
                .containsExactly(unansweredCall(ChatCallStatus.InProgress))
            assertThat(state.answeredCallIds).isEmpty()
        }

    @Test
    fun `test that monitorOutgoingCallsState keeps the call when the session of the other user is not in progress`() =
        runRepositoryTest {
            val call = outgoingCall(ChatCallStatus.InProgress)
            callUpdates.emit(call)

            sessionUpdates.emit(
                ChatSessionUpdatesResult(
                    session(OTHER_USER_HANDLE, ChatSessionStatus.Invalid),
                    call,
                )
            )

            assertThat(state.unansweredCalls)
                .containsExactly(unansweredCall(ChatCallStatus.InProgress))
        }

    @Test
    fun `test that monitorOutgoingCallsState marks the call as answered when the call contains a session of the other user in progress`() =
        runRepositoryTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.Joining))

            callUpdates.emit(
                outgoingCall(
                    ChatCallStatus.InProgress,
                    sessions = mapOf(CLIENT_ID to session(OTHER_USER_HANDLE)),
                )
            )

            assertThat(state).isEqualTo(OutgoingCallsState(answeredCallIds = setOf(CALL_ID)))
        }

    @Test
    fun `test that monitorOutgoingCallsState marks the call as ringing stopped when the outgoing ringing stops`() =
        runRepositoryTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            callUpdates.emit(
                outgoingCall(
                    ChatCallStatus.InProgress,
                    changes = listOf(ChatCallChanges.OutgoingRingingStop),
                )
            )

            assertThat(state).isEqualTo(OutgoingCallsState(ringingStoppedCallIds = setOf(CALL_ID)))
        }

    @Test
    fun `test that monitorOutgoingCallsState does not contain the call again when the call updates after an answer`() =
        runRepositoryTest {
            val call = outgoingCall(ChatCallStatus.InProgress)
            callUpdates.emit(call)
            sessionUpdates.emit(ChatSessionUpdatesResult(session(OTHER_USER_HANDLE), call))

            callUpdates.emit(outgoingCall(ChatCallStatus.Connecting))
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            assertThat(state.unansweredCalls).isEmpty()
            assertThat(state.answeredCallIds).containsExactly(CALL_ID)
        }

    @Test
    fun `test that monitorOutgoingCallsState does not contain the call again when the call updates after the ringing stops`() =
        runRepositoryTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))
            callUpdates.emit(
                outgoingCall(
                    ChatCallStatus.InProgress,
                    changes = listOf(ChatCallChanges.OutgoingRingingStop),
                )
            )

            callUpdates.emit(outgoingCall(ChatCallStatus.Connecting))
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            assertThat(state.unansweredCalls).isEmpty()
            assertThat(state.ringingStoppedCallIds).containsExactly(CALL_ID)
        }

    @Test
    fun `test that monitorOutgoingCallsState keeps the call when the call reconnects before an answer`() =
        runRepositoryTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))
            callUpdates.emit(outgoingCall(ChatCallStatus.Connecting))
            assertThat(state.unansweredCalls)
                .containsExactly(unansweredCall(ChatCallStatus.Connecting))

            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            assertThat(state.unansweredCalls)
                .containsExactly(unansweredCall(ChatCallStatus.InProgress))
        }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(
        value = ChatCallStatus::class,
        names = ["TerminatingUserParticipation", "Destroyed", "UserNoPresent"],
    )
    fun `test that monitorOutgoingCallsState removes the call and its history when the call ends`(
        status: ChatCallStatus,
    ) = runRepositoryTest {
        val call = outgoingCall(ChatCallStatus.InProgress)
        callUpdates.emit(call)
        sessionUpdates.emit(ChatSessionUpdatesResult(session(OTHER_USER_HANDLE), call))

        callUpdates.emit(outgoingCall(status))

        assertThat(state).isEqualTo(OutgoingCallsState())
    }

    @Test
    fun `test that monitorOutgoingCallsState contains a new call in the same chat after the previous call stopped ringing`() =
        runRepositoryTest {
            callUpdates.emit(
                outgoingCall(
                    ChatCallStatus.InProgress,
                    changes = listOf(ChatCallChanges.OutgoingRingingStop),
                )
            )
            callUpdates.emit(outgoingCall(ChatCallStatus.Destroyed))

            callUpdates.emit(outgoingCall(ChatCallStatus.Joining, callId = OTHER_CALL_ID))

            assertThat(state.unansweredCalls).containsExactly(
                unansweredCall(ChatCallStatus.Joining, callId = OTHER_CALL_ID)
            )
        }

    @Test
    fun `test that monitorOutgoingCallsState contains a new call in the same chat after the previous call was answered`() =
        runRepositoryTest {
            val call = outgoingCall(ChatCallStatus.InProgress)
            callUpdates.emit(call)
            sessionUpdates.emit(ChatSessionUpdatesResult(session(OTHER_USER_HANDLE), call))
            callUpdates.emit(outgoingCall(ChatCallStatus.Destroyed))

            callUpdates.emit(outgoingCall(ChatCallStatus.Joining, callId = OTHER_CALL_ID))

            assertThat(state.unansweredCalls).containsExactly(
                unansweredCall(ChatCallStatus.Joining, callId = OTHER_CALL_ID)
            )
        }

    @Test
    fun `test that monitorOutgoingCallsState contains a call that waits for an answer when the repository starts`() =
        runTest(UnconfinedTestDispatcher()) {
            whenever(callRepository.getCallChatIdList(ChatCallStatus.Unknown))
                .thenReturn(listOf(CHAT_ID))
            whenever(callRepository.getChatCall(CHAT_ID))
                .thenReturn(outgoingCall(ChatCallStatus.InProgress))

            createUnderTest()

            assertThat(state.unansweredCalls)
                .containsExactly(unansweredCall(ChatCallStatus.InProgress))
        }

    @Test
    fun `test that monitorOutgoingCallsState marks a call that was answered before the repository starts as answered`() =
        runTest(UnconfinedTestDispatcher()) {
            whenever(callRepository.getCallChatIdList(ChatCallStatus.Unknown))
                .thenReturn(listOf(CHAT_ID))
            val answeredCall = outgoingCall(
                ChatCallStatus.InProgress,
                sessions = mapOf(CLIENT_ID to session(OTHER_USER_HANDLE)),
            )
            whenever(callRepository.getChatCall(CHAT_ID)).thenReturn(answeredCall)

            createUnderTest()

            assertThat(state).isEqualTo(OutgoingCallsState(answeredCallIds = setOf(CALL_ID)))
        }

    @Test
    fun `test that monitorOutgoingCallsState continues when the current calls cannot be read`() =
        runTest(UnconfinedTestDispatcher()) {
            whenever(callRepository.getCallChatIdList(ChatCallStatus.Unknown))
                .thenThrow(RuntimeException("error"))
            createUnderTest()

            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

            assertThat(state.unansweredCalls)
                .containsExactly(unansweredCall(ChatCallStatus.InProgress))
        }

    @Test
    fun `test that monitorOutgoingCallsState continues when an update fails`() = runRepositoryTest {
        whenever(chatRepository.getChatRoom(CHAT_ID)).thenThrow(RuntimeException("error"))
        callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))
        stubChatRoom(isGroup = false, isMeeting = false)

        callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

        assertThat(state.unansweredCalls)
            .containsExactly(unansweredCall(ChatCallStatus.InProgress))
    }

    @Test
    fun `test that a collection that starts after the ringing stopped does not get the call as unanswered`() =
        runRepositoryTest {
            callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))
            callUpdates.emit(
                outgoingCall(
                    ChatCallStatus.InProgress,
                    changes = listOf(ChatCallChanges.OutgoingRingingStop),
                )
            )

            underTest.monitorOutgoingCallsState().test {
                val actual = awaitItem()
                assertThat(actual.unansweredCalls).isEmpty()
                assertThat(actual.isAnsweredOrRingingStopped(CALL_ID)).isTrue()

                callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

                expectNoEvents()
            }
        }

    @Test
    fun `test that a collection that starts after an answer does not get the group call as unanswered when the other users left`() =
        runRepositoryTest {
            stubChatRoom(isGroup = true, isMeeting = false)
            val call = outgoingCall(ChatCallStatus.InProgress)
            callUpdates.emit(call)
            sessionUpdates.emit(ChatSessionUpdatesResult(session(OTHER_USER_HANDLE), call))
            sessionUpdates.emit(
                ChatSessionUpdatesResult(
                    session(OTHER_USER_HANDLE, ChatSessionStatus.Destroyed),
                    call,
                )
            )

            underTest.monitorOutgoingCallsState().test {
                val actual = awaitItem()
                assertThat(actual.unansweredCalls).isEmpty()
                assertThat(actual.answeredCallIds).containsExactly(CALL_ID)

                callUpdates.emit(outgoingCall(ChatCallStatus.InProgress))

                expectNoEvents()
            }
        }

    private fun runRepositoryTest(block: suspend TestScope.() -> Unit) =
        runTest(UnconfinedTestDispatcher()) {
            createUnderTest()
            block()
        }

    private fun TestScope.createUnderTest() {
        underTest = OutgoingCallRepositoryImpl(
            callRepository = callRepository,
            chatRepository = chatRepository,
            applicationScope = backgroundScope,
        )
    }

    private suspend fun stubChatRoom(isGroup: Boolean, isMeeting: Boolean) {
        val chatRoom = mock<ChatRoom> {
            on { this.isGroup }.thenReturn(isGroup)
            on { this.isMeeting }.thenReturn(isMeeting)
        }
        whenever(chatRepository.getChatRoom(any())).thenReturn(chatRoom)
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

    private fun unansweredCall(
        status: ChatCallStatus,
        isOneToOne: Boolean = true,
        callId: Long = CALL_ID,
    ) = UnansweredOutgoingCall(
        chatId = CHAT_ID,
        callId = callId,
        status = status,
        isOneToOne = isOneToOne,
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
