package mega.privacy.android.domain.usecase.call

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.ChatCallStatus
import mega.privacy.android.domain.entity.call.UnansweredOutgoingCall
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorCallRingingOutUseCaseTest {
    private lateinit var underTest: MonitorCallRingingOutUseCase

    private val monitorUnansweredOutgoingCallsUseCase =
        mock<MonitorUnansweredOutgoingCallsUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorCallRingingOutUseCase(
            monitorUnansweredOutgoingCallsUseCase = monitorUnansweredOutgoingCallsUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorUnansweredOutgoingCallsUseCase)
    }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(value = ChatCallStatus::class, names = ["Joining", "InProgress"])
    fun `test that invoke emits the chat id when a one-to-one call is joined`(
        status: ChatCallStatus,
    ) = runTest {
        val updates = MutableSharedFlow<Set<UnansweredOutgoingCall>>(replay = 1)
        whenever(monitorUnansweredOutgoingCallsUseCase()).thenReturn(updates)

        underTest().test {
            updates.emit(setOf(unansweredCall(status)))

            assertThat(awaitItem()).containsExactly(CHAT_ID)
        }
    }

    @ParameterizedTest(name = "status {0}")
    @EnumSource(value = ChatCallStatus::class, names = ["Connecting", "WaitingRoom"])
    fun `test that invoke does not emit the chat id when the call is not joined yet`(
        status: ChatCallStatus,
    ) = runTest {
        val updates = MutableSharedFlow<Set<UnansweredOutgoingCall>>(replay = 1)
        whenever(monitorUnansweredOutgoingCallsUseCase()).thenReturn(updates)

        underTest().test {
            updates.emit(setOf(unansweredCall(status)))

            assertThat(awaitItem()).isEmpty()
        }
    }

    @Test
    fun `test that invoke does not emit the chat id when the chat is not a one-to-one chat`() =
        runTest {
            val updates = MutableSharedFlow<Set<UnansweredOutgoingCall>>(replay = 1)
            whenever(monitorUnansweredOutgoingCallsUseCase()).thenReturn(updates)

            underTest().test {
                updates.emit(setOf(unansweredCall(ChatCallStatus.InProgress, isOneToOne = false)))

                assertThat(awaitItem()).isEmpty()
            }
        }

    @Test
    fun `test that invoke does not emit again when only the status of a joined call changes`() =
        runTest {
            val updates = MutableSharedFlow<Set<UnansweredOutgoingCall>>(replay = 1)
            whenever(monitorUnansweredOutgoingCallsUseCase()).thenReturn(updates)

            underTest().test {
                updates.emit(setOf(unansweredCall(ChatCallStatus.Joining)))
                assertThat(awaitItem()).containsExactly(CHAT_ID)

                updates.emit(setOf(unansweredCall(ChatCallStatus.InProgress)))

                expectNoEvents()
            }
        }

    @Test
    fun `test that invoke emits only the chat ids of the joined one-to-one calls when the set is mixed`() =
        runTest {
            val updates = MutableSharedFlow<Set<UnansweredOutgoingCall>>(replay = 1)
            whenever(monitorUnansweredOutgoingCallsUseCase()).thenReturn(updates)

            underTest().test {
                updates.emit(
                    setOf(
                        unansweredCall(ChatCallStatus.InProgress),
                        unansweredCall(
                            ChatCallStatus.Joining,
                            chatId = OTHER_CHAT_ID,
                            callId = OTHER_CALL_ID,
                        ),
                        unansweredCall(
                            ChatCallStatus.InProgress,
                            isOneToOne = false,
                            chatId = GROUP_CHAT_ID,
                            callId = GROUP_CALL_ID,
                        ),
                        unansweredCall(
                            ChatCallStatus.Connecting,
                            chatId = CONNECTING_CHAT_ID,
                            callId = CONNECTING_CALL_ID,
                        ),
                    )
                )

                assertThat(awaitItem()).containsExactly(CHAT_ID, OTHER_CHAT_ID)
            }
        }

    @Test
    fun `test that invoke removes the chat id when the call leaves the unanswered calls`() =
        runTest {
            val updates = MutableSharedFlow<Set<UnansweredOutgoingCall>>(replay = 1)
            whenever(monitorUnansweredOutgoingCallsUseCase()).thenReturn(updates)

            underTest().test {
                updates.emit(setOf(unansweredCall(ChatCallStatus.InProgress)))
                assertThat(awaitItem()).containsExactly(CHAT_ID)

                updates.emit(emptySet())

                assertThat(awaitItem()).isEmpty()
            }
        }

    private fun unansweredCall(
        status: ChatCallStatus,
        isOneToOne: Boolean = true,
        chatId: Long = CHAT_ID,
        callId: Long = CALL_ID,
    ) = UnansweredOutgoingCall(
        chatId = chatId,
        callId = callId,
        status = status,
        isOneToOne = isOneToOne,
    )

    companion object {
        private const val CHAT_ID = 123L
        private const val CALL_ID = 456L
        private const val OTHER_CHAT_ID = 124L
        private const val OTHER_CALL_ID = 457L
        private const val GROUP_CHAT_ID = 125L
        private const val GROUP_CALL_ID = 458L
        private const val CONNECTING_CHAT_ID = 126L
        private const val CONNECTING_CALL_ID = 459L
    }
}
