package mega.privacy.android.data.repository.call

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.call.CellularCallStateGateway
import mega.privacy.android.data.gateway.call.SystemCallControl
import mega.privacy.android.data.gateway.call.SystemCallGateway
import mega.privacy.android.data.gateway.call.SystemCallListener
import mega.privacy.android.data.mapper.call.SystemCallDisconnectCauseMapper
import mega.privacy.android.domain.entity.call.SystemCallAction
import mega.privacy.android.domain.entity.call.SystemCallDirection
import mega.privacy.android.domain.entity.call.SystemCallDisconnectReason
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SystemCallRepositoryImplTest {

    private lateinit var underTest: SystemCallRepositoryImpl

    private lateinit var applicationScope: CoroutineScope
    private lateinit var systemCallGateway: SystemCallGateway
    private lateinit var cellularCallStateGateway: CellularCallStateGateway
    private lateinit var systemCallDisconnectCauseMapper: SystemCallDisconnectCauseMapper
    private lateinit var control: SystemCallControl

    private var listener: SystemCallListener? = null
    private var isAddCallCancelled = false

    private val chatId = 123L

    @BeforeEach
    fun setUp() {
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        systemCallGateway = mock { on { isSupported() } doReturn true }
        systemCallDisconnectCauseMapper = mock()
        control = mock {
            onBlocking { answer(any()) } doReturn true
            onBlocking { setActive() } doReturn true
            onBlocking { setInactive() } doReturn true
            onBlocking { disconnect(any()) } doReturn true
        }
        listener = null
        isAddCallCancelled = false
        stubAddCall()
        cellularCallStateGateway = mock()
        underTest = SystemCallRepositoryImpl(
            systemCallGateway = systemCallGateway,
            cellularCallStateGateway = cellularCallStateGateway,
            systemCallDisconnectCauseMapper = systemCallDisconnectCauseMapper,
            applicationScope = applicationScope,
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
    }

    @Test
    fun `test that isSupported returns the value of the gateway`() {
        whenever(systemCallGateway.isSupported()).thenReturn(false)

        assertThat(underTest.isSupported()).isFalse()
    }

    @Test
    fun `test that isRegistered returns true while the call is registered`() = runTest {
        underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = false)

        assertThat(underTest.isRegistered(chatId)).isTrue()
        assertThat(underTest.isRegistered(chatId + 1)).isFalse()
    }

    @Test
    fun `test that isRegistered returns false after the call is disconnected`() = runTest {
        underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = false)
        underTest.disconnect(chatId, SystemCallDisconnectReason.Local)

        assertThat(underTest.isRegistered(chatId)).isFalse()
    }

    @Test
    fun `test that isRegistered returns false when the system call integration is not supported`() =
        runTest {
            whenever(systemCallGateway.isSupported()).thenReturn(false)

            underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = false)

            assertThat(underTest.isRegistered(chatId)).isFalse()
        }

    @Test
    fun `test that monitorIsCellularCallInProgress emits the states of the gateway`() = runTest {
        whenever(cellularCallStateGateway.monitorIsCellularCallInProgress())
            .thenReturn(flowOf(false, true))

        underTest.monitorIsCellularCallInProgress().test {
            assertThat(awaitItem()).isFalse()
            assertThat(awaitItem()).isTrue()
            awaitComplete()
        }
    }

    @Test
    fun `test that register does not add the call when the system call integration is not supported`() =
        runTest {
            whenever(systemCallGateway.isSupported()).thenReturn(false)

            underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)

            verify(systemCallGateway, never()).addCall(any(), any(), any(), any())
        }

    @Test
    fun `test that register adds an incoming call`() = runTest {
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)

        verify(systemCallGateway).addCall(
            isIncoming = eq(true),
            isVideo = eq(false),
            listener = any(),
            onAdded = any(),
        )
    }

    @Test
    fun `test that register adds an outgoing video call`() = runTest {
        underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = true)

        verify(systemCallGateway).addCall(
            isIncoming = eq(false),
            isVideo = eq(true),
            listener = any(),
            onAdded = any(),
        )
    }

    @Test
    fun `test that register does nothing when the call is already registered`() = runTest {
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)
        underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = true)

        verify(systemCallGateway, times(1)).addCall(any(), any(), any(), any())
    }

    @Test
    fun `test that register adds a call for each chat`() = runTest {
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)
        underTest.register(chatId + 1, SystemCallDirection.Incoming, isVideo = false)

        verify(systemCallGateway, times(2)).addCall(any(), any(), any(), any())
    }

    @Test
    fun `test that register adds the call again when adding the call failed`() = runTest {
        wheneverBlocking { systemCallGateway.addCall(any(), any(), any(), any()) }
            .doThrow(IllegalStateException("addCall failed"))

        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)

        verify(systemCallGateway, times(2)).addCall(any(), any(), any(), any())
    }

    @Test
    fun `test that the call functions do nothing when adding the call failed`() = runTest {
        wheneverBlocking { systemCallGateway.addCall(any(), any(), any(), any()) }
            .doThrow(IllegalStateException("addCall failed"))
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)

        underTest.answer(chatId, isVideo = false)
        underTest.setActive(chatId)
        underTest.disconnect(chatId, SystemCallDisconnectReason.Local)

        verifyNoInteractions(control)
    }

    @Test
    fun `test that the call functions do nothing when the call is not registered`() = runTest {
        underTest.answer(chatId, isVideo = false)
        underTest.setActive(chatId)
        underTest.setInactive(chatId)
        underTest.disconnect(chatId, SystemCallDisconnectReason.Local)

        verifyNoInteractions(control)
    }

    @Test
    fun `test that answer answers the incoming call with the call type`() = runTest {
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)

        underTest.answer(chatId, isVideo = true)

        verify(control).answer(true)
    }

    @Test
    fun `test that answer does nothing when the system answered the call`() = runTest {
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)
        listener?.onAnswer(isVideo = false)

        underTest.answer(chatId, isVideo = false)

        verify(control, never()).answer(any())
    }

    @Test
    fun `test that answer answers the call only once`() = runTest {
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)

        underTest.answer(chatId, isVideo = false)
        underTest.answer(chatId, isVideo = false)

        verify(control, times(1)).answer(any())
    }

    @Test
    fun `test that answer does nothing for an outgoing call`() = runTest {
        underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = false)

        underTest.answer(chatId, isVideo = false)

        verify(control, never()).answer(any())
    }

    @Test
    fun `test that setActive sets the outgoing call as active`() = runTest {
        underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = false)

        underTest.setActive(chatId)

        verify(control).setActive()
    }

    @Test
    fun `test that setActive does nothing when the call is already active`() = runTest {
        underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = false)

        underTest.setActive(chatId)
        underTest.setActive(chatId)

        verify(control, times(1)).setActive()
    }

    @Test
    fun `test that setActive does nothing after answer`() = runTest {
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)
        underTest.answer(chatId, isVideo = false)

        underTest.setActive(chatId)

        verify(control, never()).setActive()
    }

    @Test
    fun `test that setActive does nothing when the system answered the call`() = runTest {
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)
        listener?.onAnswer(isVideo = false)

        underTest.setActive(chatId)

        verify(control, never()).setActive()
    }

    @Test
    fun `test that setActive tries again when the system did not accept the change`() = runTest {
        wheneverBlocking { control.setActive() }.doReturn(false)
        underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = false)

        underTest.setActive(chatId)
        underTest.setActive(chatId)

        verify(control, times(2)).setActive()
    }

    @Test
    fun `test that setActive sets the call as active when the system put the call on hold`() =
        runTest {
            underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = false)
            underTest.setActive(chatId)
            listener?.onSetInactive()

            underTest.setActive(chatId)

            verify(control, times(2)).setActive()
        }

    @Test
    fun `test that setInactive puts the active call on hold`() = runTest {
        underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = false)
        underTest.setActive(chatId)

        underTest.setInactive(chatId)

        verify(control).setInactive()
    }

    @Test
    fun `test that setInactive does nothing when the call is not active`() = runTest {
        underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = false)

        underTest.setInactive(chatId)

        verify(control, never()).setInactive()
    }

    @Test
    fun `test that disconnect disconnects the call with the mapped cause and ends the call`() =
        runTest {
            whenever(systemCallDisconnectCauseMapper(SystemCallDisconnectReason.Missed))
                .thenReturn(5)
            underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)

            underTest.disconnect(chatId, SystemCallDisconnectReason.Missed)

            verify(control).disconnect(5)
            assertThat(isAddCallCancelled).isTrue()
        }

    @Test
    fun `test that disconnect removes the registration`() = runTest {
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)
        underTest.disconnect(chatId, SystemCallDisconnectReason.Local)

        underTest.answer(chatId, isVideo = false)
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)

        verify(control, never()).answer(any())
        verify(systemCallGateway, times(2)).addCall(any(), any(), any(), any())
    }

    @Test
    fun `test that disconnect does nothing when the system disconnected the call`() = runTest {
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)
        listener?.onDisconnect()

        underTest.disconnect(chatId, SystemCallDisconnectReason.Rejected)

        verify(control, never()).disconnect(any())
    }

    @Test
    fun `test that monitorActions emits Answer when the system answers the call`() = runTest {
        underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)

        underTest.monitorActions().test {
            listener?.onAnswer(isVideo = true)

            assertThat(awaitItem()).isEqualTo(SystemCallAction.Answer(chatId, isVideo = true))
        }
    }

    @Test
    fun `test that monitorActions does not emit Answer when the call is already answered`() =
        runTest {
            underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)
            underTest.answer(chatId, isVideo = false)

            underTest.monitorActions().test {
                listener?.onAnswer(isVideo = false)

                expectNoEvents()
            }
        }

    @Test
    fun `test that monitorActions emits the requests of the system`() = runTest {
        underTest.register(chatId, SystemCallDirection.Outgoing, isVideo = false)

        underTest.monitorActions().test {
            listener?.onSetInactive()
            listener?.onSetActive()
            listener?.onMuteChanged(isMuted = true)
            listener?.onDisconnect()

            assertThat(awaitItem()).isEqualTo(SystemCallAction.SetInactive(chatId))
            assertThat(awaitItem()).isEqualTo(SystemCallAction.SetActive(chatId))
            assertThat(awaitItem()).isEqualTo(SystemCallAction.Mute(chatId, isMuted = true))
            assertThat(awaitItem()).isEqualTo(SystemCallAction.Disconnect(chatId))
        }
    }

    @Test
    fun `test that monitorActions emits nothing when adding the call failed`() = runTest {
        wheneverBlocking { systemCallGateway.addCall(any(), any(), any(), any()) }
            .doThrow(IllegalStateException("addCall failed"))

        underTest.monitorActions().test {
            underTest.register(chatId, SystemCallDirection.Incoming, isVideo = false)

            expectNoEvents()
        }
    }

    private fun stubAddCall() {
        wheneverBlocking { systemCallGateway.addCall(any(), any(), any(), any()) }
            .doSuspendableAnswer { invocation ->
                listener = invocation.getArgument(2)
                invocation.getArgument<(SystemCallControl) -> Unit>(3).invoke(control)
                try {
                    awaitCancellation()
                } finally {
                    isAddCallCancelled = true
                }
            }
    }
}
