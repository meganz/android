package mega.privacy.android.app.meeting

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import mega.privacy.android.domain.entity.call.CallAudioScenario
import mega.privacy.android.domain.usecase.call.GetDefaultCallAudioDeviceUseCase
import mega.privacy.android.domain.usecase.call.MonitorCallAudioRouteUseCase
import mega.privacy.android.domain.usecase.call.RouteCallAudioUseCase
import mega.privacy.android.domain.usecase.call.SelectCallAudioDeviceUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CallAudioRoutingControllerTest {

    private lateinit var underTest: CallAudioRoutingController

    private val routeCallAudioUseCase = mock<RouteCallAudioUseCase>()
    private val getDefaultCallAudioDeviceUseCase = mock<GetDefaultCallAudioDeviceUseCase>()
    private val monitorCallAudioRouteUseCase = mock<MonitorCallAudioRouteUseCase>()
    private val selectCallAudioDeviceUseCase = mock<SelectCallAudioDeviceUseCase>()

    private lateinit var applicationScope: CoroutineScope
    private lateinit var route: MutableStateFlow<AudioRoute>
    private var activeSessions = 0
    private var maxActiveSessions = 0

    private val phone = setOf(AudioDevice.SpeakerPhone, AudioDevice.Earpiece)

    @BeforeEach
    fun setUp() {
        reset(
            routeCallAudioUseCase,
            getDefaultCallAudioDeviceUseCase,
            monitorCallAudioRouteUseCase,
            selectCallAudioDeviceUseCase,
        )
        activeSessions = 0
        maxActiveSessions = 0
        route = MutableStateFlow(AudioRoute(current = AudioDevice.SpeakerPhone, available = phone))
        whenever(monitorCallAudioRouteUseCase()).thenReturn(route)
        whenever(getDefaultCallAudioDeviceUseCase(CallAudioScenario.VideoCall))
            .thenReturn(AudioDevice.SpeakerPhone)
        whenever(getDefaultCallAudioDeviceUseCase(CallAudioScenario.AudioCall))
            .thenReturn(AudioDevice.Earpiece)
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        underTest = CallAudioRoutingController(
            applicationScope = applicationScope,
            routeCallAudioUseCase = routeCallAudioUseCase,
            getDefaultCallAudioDeviceUseCase = getDefaultCallAudioDeviceUseCase,
            monitorCallAudioRouteUseCase = monitorCallAudioRouteUseCase,
            selectCallAudioDeviceUseCase = selectCallAudioDeviceUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
    }

    @Test
    fun `test that start routes call audio with the default device of the scenario`() = runTest {
        stubRoutingUntilCancelled()

        underTest.start(CallAudioScenario.AudioCall)

        verify(routeCallAudioUseCase).invoke(AudioDevice.Earpiece)
        assertThat(activeSessions).isEqualTo(1)
    }

    @Test
    fun `test that stop cancels the routing`() = runTest {
        stubRoutingUntilCancelled()
        underTest.start(CallAudioScenario.VideoCall)

        underTest.stop()

        assertThat(activeSessions).isEqualTo(0)
    }

    @Test
    fun `test that start ends the previous routing before the new routing starts`() = runTest {
        stubRoutingUntilCancelled()
        underTest.start(CallAudioScenario.VideoCall)

        underTest.start(CallAudioScenario.AudioCall)

        verify(routeCallAudioUseCase).invoke(AudioDevice.SpeakerPhone)
        verify(routeCallAudioUseCase).invoke(AudioDevice.Earpiece)
        assertThat(activeSessions).isEqualTo(1)
        assertThat(maxActiveSessions).isEqualTo(1)
    }

    @Test
    fun `test that start does not crash when the routing fails`() = runTest {
        whenever(routeCallAudioUseCase(any())).thenThrow(IllegalStateException())

        underTest.start(CallAudioScenario.VideoCall)

        verify(routeCallAudioUseCase).invoke(AudioDevice.SpeakerPhone)
    }

    @Test
    fun `test that onProximityChanged selects the earpiece near the ear and the speaker away from it`() =
        runTest {
            underTest.onProximityChanged(isNear = true, restoreSpeakerWhenFar = true)
            verify(selectCallAudioDeviceUseCase).invoke(AudioDevice.Earpiece)
            route.value = AudioRoute(current = AudioDevice.Earpiece, available = phone)

            underTest.onProximityChanged(isNear = false, restoreSpeakerWhenFar = true)

            verify(selectCallAudioDeviceUseCase).invoke(AudioDevice.SpeakerPhone)
        }

    @Test
    fun `test that onProximityChanged keeps the earpiece away from the ear when restoreSpeakerWhenFar is false`() =
        runTest {
            underTest.onProximityChanged(isNear = true, restoreSpeakerWhenFar = false)
            route.value = AudioRoute(current = AudioDevice.Earpiece, available = phone)

            underTest.onProximityChanged(isNear = false, restoreSpeakerWhenFar = false)

            verify(selectCallAudioDeviceUseCase).invoke(AudioDevice.Earpiece)
            verify(selectCallAudioDeviceUseCase, never()).invoke(AudioDevice.SpeakerPhone)
        }

    @Test
    fun `test that onProximityChanged does nothing when the call audio is not on the speaker`() =
        runTest {
            route.value = AudioRoute(
                current = AudioDevice.WiredHeadset,
                available = phone + AudioDevice.WiredHeadset,
            )

            underTest.onProximityChanged(isNear = true, restoreSpeakerWhenFar = true)
            underTest.onProximityChanged(isNear = false, restoreSpeakerWhenFar = true)

            verify(selectCallAudioDeviceUseCase, never()).invoke(any())
        }

    @Test
    fun `test that onProximityChanged does not restore the speaker when the user changed the device`() =
        runTest {
            underTest.onProximityChanged(isNear = true, restoreSpeakerWhenFar = true)
            route.value = AudioRoute(
                current = AudioDevice.Bluetooth,
                available = phone + AudioDevice.Bluetooth,
            )

            underTest.onProximityChanged(isNear = false, restoreSpeakerWhenFar = true)

            verify(selectCallAudioDeviceUseCase, times(1)).invoke(any())
        }

    private suspend fun stubRoutingUntilCancelled() {
        whenever(routeCallAudioUseCase(any())).doSuspendableAnswer {
            activeSessions++
            maxActiveSessions = maxOf(maxActiveSessions, activeSessions)
            try {
                awaitCancellation()
            } finally {
                activeSessions--
            }
        }
    }
}
