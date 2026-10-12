package mega.privacy.android.data.mapper.call

import android.media.AudioDeviceInfo
import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.call.AudioDevice
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AudioDeviceTypeMapperTest {

    private lateinit var underTest: AudioDeviceTypeMapper

    @BeforeEach
    fun setUp() {
        underTest = AudioDeviceTypeMapper()
    }

    @ParameterizedTest(name = "type {0} -> {1}")
    @MethodSource("callDeviceTypes")
    fun `test that invoke maps a call audio device type`(type: Int, expected: AudioDevice) {
        assertThat(underTest(type)).isEqualTo(expected)
    }

    @ParameterizedTest(name = "type {0}")
    @ValueSource(
        ints = [
            AudioDeviceInfo.TYPE_UNKNOWN,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_HDMI,
            AudioDeviceInfo.TYPE_TELEPHONY,
            AudioDeviceInfo.TYPE_BUILTIN_MIC,
        ]
    )
    fun `test that invoke returns null when call audio cannot use the device type`(type: Int) {
        assertThat(underTest(type)).isNull()
    }

    private fun callDeviceTypes(): Stream<Arguments> = Stream.of(
        Arguments.of(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE, AudioDevice.Earpiece),
        Arguments.of(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDevice.SpeakerPhone),
        Arguments.of(AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDevice.WiredHeadset),
        Arguments.of(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDevice.WiredHeadset),
        Arguments.of(AudioDeviceInfo.TYPE_USB_HEADSET, AudioDevice.WiredHeadset),
        Arguments.of(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDevice.Bluetooth),
        Arguments.of(AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDevice.Bluetooth),
        Arguments.of(AudioDeviceInfo.TYPE_HEARING_AID, AudioDevice.Bluetooth),
    )
}
