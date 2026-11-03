package mega.privacy.android.domain.usecase.chat

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.chat.ChatConnectionState
import mega.privacy.android.domain.entity.chat.ChatConnectionStatus
import mega.privacy.android.domain.usecase.call.IsChatStatusConnectedForCallUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorChatRoomConnectedUseCaseTest {

    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val monitorChatConnectionStateUseCase = mock<MonitorChatConnectionStateUseCase>()
    private val isChatStatusConnectedForCallUseCase = mock<IsChatStatusConnectedForCallUseCase>()

    private val underTest = MonitorChatRoomConnectedUseCase(
        monitorConnectivityUseCase = monitorConnectivityUseCase,
        monitorChatConnectionStateUseCase = monitorChatConnectionStateUseCase,
        isChatStatusConnectedForCallUseCase = isChatStatusConnectedForCallUseCase,
    )

    @BeforeEach
    fun resetMocks() {
        reset(
            monitorConnectivityUseCase,
            monitorChatConnectionStateUseCase,
            isChatStatusConnectedForCallUseCase,
        )
        monitorConnectivityUseCase.stub { on { invoke() } doReturn emptyFlow() }
        monitorChatConnectionStateUseCase.stub { on { invoke() } doReturn emptyFlow() }
    }

    @Test
    fun `test that invoke emits true when the chat room is connected`() = runTest {
        whenever(isChatStatusConnectedForCallUseCase(CHAT_ID)).thenReturn(true)

        underTest(CHAT_ID).test {
            assertThat(awaitItem()).isTrue()
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke emits false when the chat room is not connected`() = runTest {
        whenever(isChatStatusConnectedForCallUseCase(CHAT_ID)).thenReturn(false)

        underTest(CHAT_ID).test {
            assertThat(awaitItem()).isFalse()
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke emits false when the network is lost`() = runTest {
        val connectivity = MutableSharedFlow<Boolean>()
        monitorConnectivityUseCase.stub { on { invoke() } doReturn connectivity }
        whenever(isChatStatusConnectedForCallUseCase(CHAT_ID)).thenReturn(true)

        underTest(CHAT_ID).test {
            assertThat(awaitItem()).isTrue()
            connectivity.emit(false)
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that invoke emits true when the network returns and the chat room is connected again`() =
        runTest {
            val connectivity = MutableSharedFlow<Boolean>()
            monitorConnectivityUseCase.stub { on { invoke() } doReturn connectivity }
            whenever(isChatStatusConnectedForCallUseCase(CHAT_ID)).thenReturn(false)

            underTest(CHAT_ID).test {
                assertThat(awaitItem()).isFalse()
                whenever(isChatStatusConnectedForCallUseCase(CHAT_ID)).thenReturn(true)
                connectivity.emit(true)
                assertThat(awaitItem()).isTrue()
            }
        }

    @Test
    fun `test that invoke emits false when the chat connection of the chat room goes offline`() =
        runTest {
            val connectionStates = MutableSharedFlow<ChatConnectionState>()
            monitorChatConnectionStateUseCase.stub { on { invoke() } doReturn connectionStates }
            whenever(isChatStatusConnectedForCallUseCase(CHAT_ID)).thenReturn(true)

            underTest(CHAT_ID).test {
                assertThat(awaitItem()).isTrue()
                connectionStates.emit(ChatConnectionState(CHAT_ID, ChatConnectionStatus.Offline))
                assertThat(awaitItem()).isFalse()
            }
        }

    @Test
    fun `test that invoke ignores the chat connection changes of other chat rooms`() = runTest {
        val connectionStates = MutableSharedFlow<ChatConnectionState>()
        monitorChatConnectionStateUseCase.stub { on { invoke() } doReturn connectionStates }
        whenever(isChatStatusConnectedForCallUseCase(CHAT_ID)).thenReturn(true)

        underTest(CHAT_ID).test {
            assertThat(awaitItem()).isTrue()
            connectionStates.emit(ChatConnectionState(OTHER_CHAT_ID, ChatConnectionStatus.Offline))
            expectNoEvents()
        }
    }

    @Test
    fun `test that invoke emits true when the chat connection of the chat room goes online`() =
        runTest {
            val connectionStates = MutableSharedFlow<ChatConnectionState>()
            monitorChatConnectionStateUseCase.stub { on { invoke() } doReturn connectionStates }
            whenever(isChatStatusConnectedForCallUseCase(CHAT_ID)).thenReturn(false)

            underTest(CHAT_ID).test {
                assertThat(awaitItem()).isFalse()
                whenever(isChatStatusConnectedForCallUseCase(CHAT_ID)).thenReturn(true)
                connectionStates.emit(ChatConnectionState(CHAT_ID, ChatConnectionStatus.Online))
                assertThat(awaitItem()).isTrue()
            }
        }

    @Test
    fun `test that invoke emits false when the initial connection check fails`() = runTest {
        whenever(isChatStatusConnectedForCallUseCase(CHAT_ID)).thenThrow(RuntimeException())

        underTest(CHAT_ID).test {
            assertThat(awaitItem()).isFalse()
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke emits false and keeps emitting when a connection check fails`() =
        runTest {
            val connectivity = MutableSharedFlow<Boolean>()
            val connectionStates = MutableSharedFlow<ChatConnectionState>()
            monitorConnectivityUseCase.stub { on { invoke() } doReturn connectivity }
            monitorChatConnectionStateUseCase.stub { on { invoke() } doReturn connectionStates }
            whenever(isChatStatusConnectedForCallUseCase(CHAT_ID))
                .thenThrow(RuntimeException())
                .thenReturn(true)
                .thenThrow(RuntimeException())
                .thenReturn(true)

            underTest(CHAT_ID).test {
                assertThat(awaitItem()).isFalse()
                connectivity.emit(true)
                assertThat(awaitItem()).isTrue()
                connectionStates.emit(ChatConnectionState(CHAT_ID, ChatConnectionStatus.Online))
                assertThat(awaitItem()).isFalse()
                connectivity.emit(true)
                assertThat(awaitItem()).isTrue()
            }
        }

    private companion object {
        const val CHAT_ID = 123L
        const val OTHER_CHAT_ID = 456L
    }
}
