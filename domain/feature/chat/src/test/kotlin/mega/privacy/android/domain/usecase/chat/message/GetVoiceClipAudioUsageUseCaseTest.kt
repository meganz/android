package mega.privacy.android.domain.usecase.chat.message

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import mega.privacy.android.domain.entity.chat.VoiceClipAudioUsage
import mega.privacy.android.domain.usecase.call.MonitorCallAudioRouteUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetVoiceClipAudioUsageUseCaseTest {

    private lateinit var underTest: GetVoiceClipAudioUsageUseCase

    private val monitorCallAudioRouteUseCase = mock<MonitorCallAudioRouteUseCase>()

    @BeforeAll
    fun setUp() {
        underTest = GetVoiceClipAudioUsageUseCase(
            monitorCallAudioRouteUseCase = monitorCallAudioRouteUseCase,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(monitorCallAudioRouteUseCase)
    }

    @ParameterizedTest(name = "isNearEar {0}, call audio on {1} returns {2}")
    @MethodSource("provideUsages")
    fun `test that invoke returns the usage for the proximity and the call audio route`(
        isNearEar: Boolean,
        callAudioDevice: AudioDevice,
        expected: VoiceClipAudioUsage,
    ) = runTest {
        whenever(monitorCallAudioRouteUseCase()).thenReturn(
            flowOf(AudioRoute(current = callAudioDevice, available = emptySet()))
        )

        assertThat(underTest(isNearEar = isNearEar)).isEqualTo(expected)
    }

    private fun provideUsages() = Stream.of(
        Arguments.of(false, AudioDevice.None, VoiceClipAudioUsage.Media),
        Arguments.of(true, AudioDevice.None, VoiceClipAudioUsage.VoiceCommunication),
        Arguments.of(false, AudioDevice.SpeakerPhone, VoiceClipAudioUsage.VoiceCommunication),
        Arguments.of(true, AudioDevice.Earpiece, VoiceClipAudioUsage.VoiceCommunication),
        Arguments.of(false, AudioDevice.Bluetooth, VoiceClipAudioUsage.VoiceCommunication),
    )
}
