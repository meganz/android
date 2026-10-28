package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioDevice.Bluetooth
import mega.privacy.android.domain.entity.call.AudioDevice.Earpiece
import mega.privacy.android.domain.entity.call.AudioDevice.None
import mega.privacy.android.domain.entity.call.AudioDevice.SpeakerPhone
import mega.privacy.android.domain.entity.call.AudioRoute
import mega.privacy.android.domain.entity.chat.ProximitySensorState
import mega.privacy.android.domain.entity.chat.ProximitySensorState.Far
import mega.privacy.android.domain.entity.chat.ProximitySensorState.Near
import mega.privacy.android.domain.usecase.proximity.MonitorProximityUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RouteCallAudioByProximityUseCaseTest {

    private lateinit var underTest: RouteCallAudioByProximityUseCase

    private val monitorProximityUseCase = mock<MonitorProximityUseCase>()
    private val monitorCallAudioRouteUseCase = mock<MonitorCallAudioRouteUseCase>()
    private val selectCallAudioDeviceUseCase = mock<SelectCallAudioDeviceUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = RouteCallAudioByProximityUseCase(
            monitorProximityUseCase = monitorProximityUseCase,
            monitorCallAudioRouteUseCase = monitorCallAudioRouteUseCase,
            selectCallAudioDeviceUseCase = selectCallAudioDeviceUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorProximityUseCase, monitorCallAudioRouteUseCase, selectCallAudioDeviceUseCase)
    }

    @Test
    fun `test that invoke selects the earpiece near the ear and the speaker away from it`() =
        runTest {
            stubProximity(Near, Far)
            stubCurrentDevices(SpeakerPhone, Earpiece)

            underTest()

            inOrder(selectCallAudioDeviceUseCase) {
                verify(selectCallAudioDeviceUseCase).invoke(Earpiece)
                verify(selectCallAudioDeviceUseCase).invoke(SpeakerPhone)
            }
        }

    @ParameterizedTest(name = "when the call audio plays on {0}")
    @EnumSource(value = AudioDevice::class, names = ["SpeakerPhone"], mode = EnumSource.Mode.EXCLUDE)
    fun `test that invoke does not select a device when the call audio is not on the speaker`(
        current: AudioDevice,
    ) = runTest {
        stubProximity(Near, Far)
        stubCurrentDevices(current, current)

        underTest()

        verify(selectCallAudioDeviceUseCase, never()).invoke(any())
    }

    @Test
    fun `test that invoke does not restore the speaker when the device changed near the ear`() =
        runTest {
            stubProximity(Near, Far)
            stubCurrentDevices(SpeakerPhone, Bluetooth)

            underTest()

            verify(selectCallAudioDeviceUseCase).invoke(Earpiece)
            verify(selectCallAudioDeviceUseCase, never()).invoke(SpeakerPhone)
        }

    @Test
    fun `test that invoke does not select the speaker when the phone was not near the ear`() =
        runTest {
            stubProximity(Far)
            stubCurrentDevices(Earpiece)

            underTest()

            verify(selectCallAudioDeviceUseCase, never()).invoke(any())
        }

    @Test
    fun `test that invoke restores the speaker only once when the phone moves away twice`() =
        runTest {
            stubProximity(Near, Far, Far)
            stubCurrentDevices(SpeakerPhone, Earpiece, Earpiece)

            underTest()

            verify(selectCallAudioDeviceUseCase).invoke(SpeakerPhone)
        }

    @Test
    fun `test that invoke does not select a device when no session is active`() = runTest {
        stubProximity(Near, Far)
        stubCurrentDevices(None, None)

        underTest()

        verify(selectCallAudioDeviceUseCase, never()).invoke(any())
    }

    private fun stubProximity(vararg states: ProximitySensorState) {
        whenever(monitorProximityUseCase()).thenReturn(flowOf(*states))
    }

    private fun stubCurrentDevices(first: AudioDevice, vararg next: AudioDevice) {
        whenever(monitorCallAudioRouteUseCase()).thenReturn(
            flowOf(route(first)),
            *next.map { flowOf(route(it)) }.toTypedArray(),
        )
    }

    private fun route(current: AudioDevice) = AudioRoute(
        current = current,
        available = if (current == None) emptySet() else setOf(current, SpeakerPhone, Earpiece),
    )
}
