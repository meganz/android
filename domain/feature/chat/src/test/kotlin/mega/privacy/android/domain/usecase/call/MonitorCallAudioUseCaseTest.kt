package mega.privacy.android.domain.usecase.call

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import mega.privacy.android.domain.entity.call.CallAudioSession
import mega.privacy.android.domain.entity.call.CallAudioState
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorCallAudioUseCaseTest {
    private lateinit var underTest: MonitorCallAudioUseCase
    private lateinit var states: MutableSharedFlow<CallAudioState>
    private lateinit var route: MutableStateFlow<AudioRoute>
    private lateinit var sessionEvents: MutableList<String>

    private val monitorCallAudioStateUseCase = mock<MonitorCallAudioStateUseCase>()
    private val routeCallAudioUseCase = mock<RouteCallAudioUseCase>()
    private val monitorCallAudioRouteUseCase = mock<MonitorCallAudioRouteUseCase>()
    private val selectCallAudioDeviceUseCase = mock<SelectCallAudioDeviceUseCase>()
    private val startCallRingbackUseCase = mock<StartCallRingbackUseCase>()
    private val stopCallRingbackUseCase = mock<StopCallRingbackUseCase>()
    private val stopIncomingCallAlertUseCase = mock<StopIncomingCallAlertUseCase>()
    private val isSystemCallIntegrationEnabledUseCase = mock<IsSystemCallIntegrationEnabledUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorCallAudioUseCase(
            monitorCallAudioStateUseCase = monitorCallAudioStateUseCase,
            routeCallAudioUseCase = routeCallAudioUseCase,
            monitorCallAudioRouteUseCase = monitorCallAudioRouteUseCase,
            selectCallAudioDeviceUseCase = selectCallAudioDeviceUseCase,
            startCallRingbackUseCase = startCallRingbackUseCase,
            stopCallRingbackUseCase = stopCallRingbackUseCase,
            stopIncomingCallAlertUseCase = stopIncomingCallAlertUseCase,
            isSystemCallIntegrationEnabledUseCase = isSystemCallIntegrationEnabledUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            monitorCallAudioStateUseCase,
            routeCallAudioUseCase,
            monitorCallAudioRouteUseCase,
            selectCallAudioDeviceUseCase,
            startCallRingbackUseCase,
            stopCallRingbackUseCase,
            stopIncomingCallAlertUseCase,
            isSystemCallIntegrationEnabledUseCase,
        )
        states = MutableSharedFlow()
        route = MutableStateFlow(AudioRoute(AudioDevice.None, emptySet()))
        sessionEvents = mutableListOf()
        whenever(monitorCallAudioStateUseCase()).thenReturn(states)
        whenever(monitorCallAudioRouteUseCase()).thenReturn(route)
        isSystemCallIntegrationEnabledUseCase.stub { onBlocking { invoke() }.thenReturn(false) }
        routeCallAudioUseCase.stub {
            onBlocking { invoke(any(), any()) } doSuspendableAnswer {
                sessionEvents += "start ${it.arguments[0]}"
                try {
                    awaitCancellation()
                } finally {
                    sessionEvents += "end"
                }
            }
        }
    }

    @Test
    fun `test that invoke starts no session when the state has no session`() = runOwnerTest {
        states.emit(idleState)

        assertThat(sessionEvents).isEmpty()
    }

    @Test
    fun `test that invoke routes the call audio on the default device when a session is needed`() =
        runOwnerTest {
            states.emit(sessionState(AudioDevice.Earpiece))

            assertThat(sessionEvents).containsExactly("start ${AudioDevice.Earpiece}")
        }

    @Test
    fun `test that invoke expects a system call when a call starts the session and the integration is enabled`() =
        runOwnerTest {
            whenever(isSystemCallIntegrationEnabledUseCase()).thenReturn(true)

            states.emit(sessionState(AudioDevice.Earpiece))

            verify(routeCallAudioUseCase).invoke(AudioDevice.Earpiece, true)
        }

    @Test
    fun `test that invoke does not expect a system call when the integration is disabled`() =
        runOwnerTest {
            whenever(isSystemCallIntegrationEnabledUseCase()).thenReturn(false)

            states.emit(sessionState(AudioDevice.Earpiece))

            verify(routeCallAudioUseCase).invoke(AudioDevice.Earpiece, false)
        }

    @Test
    fun `test that invoke does not expect a system call when the meeting onboarding starts the session`() =
        runOwnerTest {
            whenever(isSystemCallIntegrationEnabledUseCase()).thenReturn(true)

            states.emit(sessionState(AudioDevice.SpeakerPhone, isStartedByCall = false))

            verify(routeCallAudioUseCase).invoke(AudioDevice.SpeakerPhone, false)
        }

    @Test
    fun `test that invoke ends the session when the state has no session`() = runOwnerTest {
        states.emit(sessionState(AudioDevice.Earpiece))
        states.emit(idleState)

        assertThat(sessionEvents)
            .containsExactly("start ${AudioDevice.Earpiece}", "end").inOrder()
    }

    @Test
    fun `test that invoke ends the previous session before it starts a new session`() =
        runOwnerTest {
            states.emit(sessionState(AudioDevice.Earpiece))
            states.emit(idleState)
            states.emit(sessionState(AudioDevice.SpeakerPhone))

            assertThat(sessionEvents).containsExactly(
                "start ${AudioDevice.Earpiece}",
                "end",
                "start ${AudioDevice.SpeakerPhone}",
            ).inOrder()
        }

    @Test
    fun `test that invoke keeps the session when the state changes during the session`() =
        runOwnerTest {
            states.emit(sessionState(AudioDevice.Earpiece))
            states.emit(sessionState(AudioDevice.Earpiece).copy(ringingChatIds = setOf(CHAT_ID)))

            assertThat(sessionEvents).containsExactly("start ${AudioDevice.Earpiece}")
        }

    @Test
    fun `test that invoke ends the session when the collection is cancelled`() = runTest {
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { underTest() }
        states.emit(sessionState(AudioDevice.Earpiece))

        job.cancelAndJoin()

        assertThat(sessionEvents)
            .containsExactly("start ${AudioDevice.Earpiece}", "end").inOrder()
    }

    @Test
    fun `test that invoke selects the evaluated default when the call audio plays on the previous default`() =
        runOwnerTest {
            route.value = AudioRoute(AudioDevice.Earpiece, builtInDevices)
            states.emit(sessionState(AudioDevice.Earpiece))

            states.emit(sessionState(AudioDevice.SpeakerPhone, isDefaultReevaluated = true))

            verify(selectCallAudioDeviceUseCase).invoke(AudioDevice.SpeakerPhone)
            assertThat(sessionEvents).containsExactly("start ${AudioDevice.Earpiece}")
        }

    @Test
    fun `test that invoke keeps the device when the user selected another device before the default is evaluated`() =
        runOwnerTest {
            route.value = AudioRoute(AudioDevice.SpeakerPhone, builtInDevices)
            states.emit(sessionState(AudioDevice.Earpiece))

            states.emit(sessionState(AudioDevice.SpeakerPhone, isDefaultReevaluated = true))

            verify(selectCallAudioDeviceUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke keeps the headset when the default is evaluated`() = runOwnerTest {
        route.value = AudioRoute(
            AudioDevice.WiredHeadset,
            setOf(AudioDevice.WiredHeadset, AudioDevice.SpeakerPhone),
        )
        states.emit(sessionState(AudioDevice.Earpiece))

        states.emit(sessionState(AudioDevice.SpeakerPhone, isDefaultReevaluated = true))

        verify(selectCallAudioDeviceUseCase, never()).invoke(any())
    }

    @Test
    fun `test that invoke does not select a device when the evaluated default does not change`() =
        runOwnerTest {
            route.value = AudioRoute(AudioDevice.Earpiece, builtInDevices)
            states.emit(sessionState(AudioDevice.Earpiece))

            states.emit(sessionState(AudioDevice.Earpiece, isDefaultReevaluated = true))

            verify(selectCallAudioDeviceUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke starts the ringback when the ringback is needed`() = runOwnerTest {
        states.emit(idleState.copy(isRingbackNeeded = true))

        verify(startCallRingbackUseCase).invoke()
        verify(stopCallRingbackUseCase, never()).invoke()
    }

    @Test
    fun `test that invoke starts the ringback once when the ringback stays needed`() =
        runOwnerTest {
            states.emit(sessionState(AudioDevice.Earpiece).copy(isRingbackNeeded = true))
            states.emit(
                sessionState(AudioDevice.Earpiece).copy(
                    isRingbackNeeded = true,
                    ringingChatIds = setOf(CHAT_ID),
                )
            )

            verify(startCallRingbackUseCase, times(1)).invoke()
        }

    @Test
    fun `test that invoke stops the ringback when the ringback is no longer needed`() =
        runOwnerTest {
            states.emit(idleState.copy(isRingbackNeeded = true))
            states.emit(idleState)

            verify(stopCallRingbackUseCase).invoke()
        }

    @Test
    fun `test that invoke does not stop the ringback when it was never started`() = runOwnerTest {
        states.emit(idleState)
        states.emit(sessionState(AudioDevice.Earpiece))

        verify(stopCallRingbackUseCase, never()).invoke()
    }

    @Test
    fun `test that invoke stops the ringback when the collection is cancelled`() = runTest {
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { underTest() }
        states.emit(idleState.copy(isRingbackNeeded = true))

        job.cancelAndJoin()

        verify(stopCallRingbackUseCase).invoke()
    }

    @Test
    fun `test that invoke stops the incoming call alert when a chat stops ringing`() =
        runOwnerTest {
            states.emit(idleState.copy(ringingChatIds = setOf(CHAT_ID, OTHER_CHAT_ID)))
            states.emit(idleState.copy(ringingChatIds = setOf(OTHER_CHAT_ID)))

            verify(stopIncomingCallAlertUseCase).invoke(CHAT_ID)
            verify(stopIncomingCallAlertUseCase, never()).invoke(OTHER_CHAT_ID)
        }

    @Test
    fun `test that invoke does not stop the incoming call alert when a chat starts ringing`() =
        runOwnerTest {
            states.emit(idleState)
            states.emit(idleState.copy(ringingChatIds = setOf(CHAT_ID)))

            verify(stopIncomingCallAlertUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke applies the next state when the ringback fails to start`() =
        runOwnerTest {
            whenever(startCallRingbackUseCase()).thenThrow(RuntimeException("ringback failed"))
            states.emit(idleState.copy(isRingbackNeeded = true))

            states.emit(sessionState(AudioDevice.Earpiece).copy(isRingbackNeeded = true))

            assertThat(sessionEvents).containsExactly("start ${AudioDevice.Earpiece}")
        }

    private fun runOwnerTest(block: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { underTest() }
        block()
    }

    private fun sessionState(
        defaultDevice: AudioDevice,
        isDefaultReevaluated: Boolean = false,
        isStartedByCall: Boolean = true,
    ) = idleState.copy(
        session = CallAudioSession(
            defaultDevice = defaultDevice,
            isDefaultReevaluated = isDefaultReevaluated,
            isStartedByCall = isStartedByCall,
        )
    )

    companion object {
        private const val CHAT_ID = 1L
        private const val OTHER_CHAT_ID = 2L
        private val idleState = CallAudioState(
            session = null,
            isRingbackNeeded = false,
            ringingChatIds = emptySet(),
        )
        private val builtInDevices = setOf(AudioDevice.Earpiece, AudioDevice.SpeakerPhone)
    }
}
