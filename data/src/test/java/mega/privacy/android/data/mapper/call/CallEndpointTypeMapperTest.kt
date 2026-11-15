package mega.privacy.android.data.mapper.call

import androidx.core.telecom.CallEndpointCompat
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.call.AudioDevice
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CallEndpointTypeMapperTest {

    private lateinit var underTest: CallEndpointTypeMapper

    @BeforeEach
    fun setUp() {
        underTest = CallEndpointTypeMapper()
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("types")
    fun `test that invoke maps the endpoint type to the audio device`(
        type: Int,
        expected: AudioDevice?,
    ) {
        assertThat(underTest(type)).isEqualTo(expected)
    }

    private fun types(): Stream<Arguments> = Stream.of(
        Arguments.of(CallEndpointCompat.TYPE_EARPIECE, AudioDevice.Earpiece),
        Arguments.of(CallEndpointCompat.TYPE_SPEAKER, AudioDevice.SpeakerPhone),
        Arguments.of(CallEndpointCompat.TYPE_WIRED_HEADSET, AudioDevice.WiredHeadset),
        Arguments.of(CallEndpointCompat.TYPE_BLUETOOTH, AudioDevice.Bluetooth),
        Arguments.of(CallEndpointCompat.TYPE_STREAMING, null),
        Arguments.of(CallEndpointCompat.TYPE_UNKNOWN, null),
    )
}
