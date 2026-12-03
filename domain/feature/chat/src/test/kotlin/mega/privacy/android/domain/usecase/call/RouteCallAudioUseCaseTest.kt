package mega.privacy.android.domain.usecase.call

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioDevice.Bluetooth
import mega.privacy.android.domain.entity.call.AudioDevice.Earpiece
import mega.privacy.android.domain.entity.call.AudioDevice.None
import mega.privacy.android.domain.entity.call.AudioDevice.SpeakerPhone
import mega.privacy.android.domain.entity.call.AudioDevice.WiredHeadset
import mega.privacy.android.domain.entity.call.AudioRoute
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RouteCallAudioUseCaseTest {

    private lateinit var underTest: RouteCallAudioUseCase

    private val startCallAudioSessionUseCase = mock<StartCallAudioSessionUseCase>()
    private val endCallAudioSessionUseCase = mock<EndCallAudioSessionUseCase>()
    private val monitorCallAudioRouteUseCase = mock<MonitorCallAudioRouteUseCase>()
    private val selectCallAudioDeviceUseCase = mock<SelectCallAudioDeviceUseCase>()

    private val phone = setOf(SpeakerPhone, Earpiece)

    @BeforeAll
    fun setUp() {
        underTest = RouteCallAudioUseCase(
            startCallAudioSessionUseCase = startCallAudioSessionUseCase,
            endCallAudioSessionUseCase = endCallAudioSessionUseCase,
            monitorCallAudioRouteUseCase = monitorCallAudioRouteUseCase,
            selectCallAudioDeviceUseCase = selectCallAudioDeviceUseCase,
            resolveCallAudioDeviceUseCase = ResolveCallAudioDeviceUseCase(),
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            startCallAudioSessionUseCase,
            endCallAudioSessionUseCase,
            monitorCallAudioRouteUseCase,
            selectCallAudioDeviceUseCase,
        )
    }

    @Test
    fun `test that invoke starts the session with the default device and ends it when the route completes`() =
        runTest {
            stubRoutes()

            underTest(SpeakerPhone)

            inOrder(startCallAudioSessionUseCase, endCallAudioSessionUseCase) {
                verify(startCallAudioSessionUseCase).invoke(SpeakerPhone)
                verify(endCallAudioSessionUseCase).invoke()
            }
        }

    @ParameterizedTest(name = "isSystemCallExpected {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke passes isSystemCallExpected to the session start`(
        isSystemCallExpected: Boolean,
    ) = runTest {
        stubRoutes()

        underTest(SpeakerPhone, isSystemCallExpected)

        verify(startCallAudioSessionUseCase).invoke(SpeakerPhone, isSystemCallExpected)
    }

    @Test
    fun `test that invoke ends the session when the coroutine is cancelled`() = runTest {
        whenever(monitorCallAudioRouteUseCase()).thenReturn(MutableSharedFlow())

        val job = launch(UnconfinedTestDispatcher(testScheduler)) { underTest(Earpiece) }
        verify(endCallAudioSessionUseCase, never()).invoke()
        job.cancel()

        verify(endCallAudioSessionUseCase).invoke()
    }

    @Test
    fun `test that invoke ends the session when the start fails`() = runTest {
        whenever(startCallAudioSessionUseCase(None)).thenThrow(IllegalArgumentException())

        assertThrows<IllegalArgumentException> { underTest(None) }

        verify(endCallAudioSessionUseCase).invoke()
    }

    @ParameterizedTest(name = "default {0}, available {1} -> {2}")
    @MethodSource("headsetsAtStart")
    fun `test that invoke selects a headset that is connected when the session starts`(
        defaultDevice: AudioDevice,
        available: Set<AudioDevice>,
        expected: AudioDevice,
    ) = runTest {
        stubRoutes(AudioRoute(current = defaultDevice, available = available))

        underTest(defaultDevice)

        verify(selectCallAudioDeviceUseCase).invoke(expected)
    }

    @Test
    fun `test that invoke does not select a device when no headset is connected at the start`() =
        runTest {
            stubRoutes(AudioRoute(current = SpeakerPhone, available = phone))

            underTest(SpeakerPhone)

            verify(selectCallAudioDeviceUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke ignores a route without available devices`() = runTest {
        stubRoutes(AudioRoute(current = None, available = emptySet()))

        underTest(SpeakerPhone)

        verify(selectCallAudioDeviceUseCase, never()).invoke(any())
    }

    @ParameterizedTest(name = "{0} connects")
    @MethodSource("headsets")
    fun `test that invoke selects a headset that connects while the user selected the speaker`(
        headset: AudioDevice,
    ) = runTest {
        stubRoutes(
            AudioRoute(current = SpeakerPhone, available = phone),
            AudioRoute(current = SpeakerPhone, available = phone + headset),
        )

        underTest(Earpiece)

        verify(selectCallAudioDeviceUseCase).invoke(headset)
    }

    @Test
    fun `test that invoke keeps the wired headset when a bluetooth device connects`() = runTest {
        stubRoutes(
            AudioRoute(current = WiredHeadset, available = phone + WiredHeadset),
            AudioRoute(current = WiredHeadset, available = phone + WiredHeadset + Bluetooth),
        )

        underTest(SpeakerPhone)

        verify(selectCallAudioDeviceUseCase, never()).invoke(any())
    }

    @Test
    fun `test that invoke keeps the speaker that the user selected while a headset stays connected`() =
        runTest {
            stubRoutes(
                AudioRoute(current = WiredHeadset, available = phone + WiredHeadset),
                AudioRoute(current = SpeakerPhone, available = phone + WiredHeadset),
            )

            underTest(Earpiece)

            verify(selectCallAudioDeviceUseCase, never()).invoke(any())
        }

    @ParameterizedTest(name = "lost {0}, remaining {1}, default {2} -> {3}")
    @MethodSource("lostDevices")
    fun `test that invoke selects the fallback device when the routed device disconnects`(
        lostDevice: AudioDevice,
        remaining: Set<AudioDevice>,
        defaultDevice: AudioDevice,
        expected: AudioDevice,
    ) = runTest {
        stubRoutes(
            AudioRoute(current = lostDevice, available = remaining + lostDevice),
            AudioRoute(current = Earpiece, available = remaining),
        )

        underTest(defaultDevice)

        val selected = argumentCaptor<AudioDevice>()
        verify(selectCallAudioDeviceUseCase, atLeastOnce()).invoke(selected.capture())
        assertThat(selected.lastValue).isEqualTo(expected)
    }

    @Test
    fun `test that invoke does not select a device when the routed device disconnects and the platform already uses the fallback`() =
        runTest {
            stubRoutes(
                AudioRoute(current = Bluetooth, available = phone + Bluetooth),
                AudioRoute(current = Earpiece, available = phone),
            )

            underTest(Earpiece)

            verify(selectCallAudioDeviceUseCase, never()).invoke(any())
        }

    private fun stubRoutes(vararg routes: AudioRoute) {
        whenever(monitorCallAudioRouteUseCase()).thenReturn(flowOf(*routes))
    }

    private fun headsets(): Stream<Arguments> = Stream.of(
        Arguments.of(WiredHeadset),
        Arguments.of(Bluetooth),
    )

    private fun headsetsAtStart(): Stream<Arguments> = Stream.of(
        Arguments.of(SpeakerPhone, phone + WiredHeadset, WiredHeadset),
        Arguments.of(SpeakerPhone, phone + Bluetooth, Bluetooth),
        Arguments.of(SpeakerPhone, phone + WiredHeadset + Bluetooth, WiredHeadset),
        Arguments.of(Earpiece, phone + Bluetooth, Bluetooth),
    )

    private fun lostDevices(): Stream<Arguments> = Stream.of(
        Arguments.of(Bluetooth, phone, SpeakerPhone, SpeakerPhone),
        Arguments.of(WiredHeadset, phone, SpeakerPhone, SpeakerPhone),
        Arguments.of(Bluetooth, phone + WiredHeadset, Earpiece, WiredHeadset),
        Arguments.of(WiredHeadset, phone + Bluetooth, SpeakerPhone, Bluetooth),
    )
}
