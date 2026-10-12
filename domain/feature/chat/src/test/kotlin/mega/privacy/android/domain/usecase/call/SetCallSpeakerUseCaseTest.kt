package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.flow.flowOf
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
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SetCallSpeakerUseCaseTest {

    private lateinit var underTest: SetCallSpeakerUseCase

    private val monitorCallAudioRouteUseCase = mock<MonitorCallAudioRouteUseCase>()
    private val selectCallAudioDeviceUseCase = mock<SelectCallAudioDeviceUseCase>()

    private val phone = setOf(SpeakerPhone, Earpiece)

    @BeforeAll
    fun setUp() {
        underTest = SetCallSpeakerUseCase(
            monitorCallAudioRouteUseCase = monitorCallAudioRouteUseCase,
            selectCallAudioDeviceUseCase = selectCallAudioDeviceUseCase,
            resolveCallAudioDeviceUseCase = ResolveCallAudioDeviceUseCase(),
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorCallAudioRouteUseCase, selectCallAudioDeviceUseCase)
    }

    @Test
    fun `test that invoke selects the speaker when enabled is true`() = runTest {
        stubAvailable(phone + WiredHeadset)

        underTest(enabled = true)

        verify(selectCallAudioDeviceUseCase).invoke(SpeakerPhone)
    }

    @ParameterizedTest(name = "available {0} -> {1}")
    @MethodSource("privateDevices")
    fun `test that invoke selects a private device when enabled is false`(
        available: Set<AudioDevice>,
        expected: AudioDevice,
    ) = runTest {
        stubAvailable(available)

        underTest(enabled = false)

        verify(selectCallAudioDeviceUseCase).invoke(expected)
    }

    @Test
    fun `test that invoke does not select a device when enabled is false and no session is active`() =
        runTest {
            stubAvailable(emptySet())

            underTest(enabled = false)

            verify(selectCallAudioDeviceUseCase, never()).invoke(any())
        }

    private fun stubAvailable(available: Set<AudioDevice>) {
        val current = if (available.isEmpty()) None else SpeakerPhone
        whenever(monitorCallAudioRouteUseCase())
            .thenReturn(flowOf(AudioRoute(current = current, available = available)))
    }

    private fun privateDevices(): Stream<Arguments> = Stream.of(
        Arguments.of(phone, Earpiece),
        Arguments.of(phone + WiredHeadset, WiredHeadset),
        Arguments.of(phone + Bluetooth, Bluetooth),
        Arguments.of(phone + WiredHeadset + Bluetooth, WiredHeadset),
        Arguments.of(setOf(SpeakerPhone), SpeakerPhone),
    )
}
