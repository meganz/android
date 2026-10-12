package mega.privacy.android.data.facade.call

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.mapper.call.AudioDeviceTypeMapper
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@Suppress("DEPRECATION")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LegacyCallAudioDeviceFacadeTest {

    private lateinit var underTest: LegacyCallAudioDeviceFacade

    private val audioManager = mock<AudioManager>()

    private val earpiece = deviceInfo(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)
    private val speaker = deviceInfo(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
    private val bluetooth = deviceInfo(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
    private val bluetoothA2dp = deviceInfo(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
    private val wiredHeadset = deviceInfo(AudioDeviceInfo.TYPE_WIRED_HEADSET)

    @BeforeEach
    fun setUp() {
        reset(audioManager)
        underTest = LegacyCallAudioDeviceFacade(
            audioManager = audioManager,
            audioDeviceTypeMapper = AudioDeviceTypeMapper(),
        )
    }

    @Test
    fun `test that monitorAudioRoute emits the earpiece when the speakerphone and bluetooth are off`() =
        runTest {
            stubOutputs(earpiece, speaker, bluetoothA2dp)

            underTest.monitorAudioRoute().test {
                assertThat(awaitItem()).isEqualTo(
                    AudioRoute(
                        current = AudioDevice.Earpiece,
                        available = setOf(AudioDevice.Earpiece, AudioDevice.SpeakerPhone),
                    )
                )
            }
        }

    @Test
    fun `test that monitorAudioRoute emits the speaker when the speakerphone is on`() = runTest {
        stubOutputs(earpiece, speaker, wiredHeadset)
        whenever(audioManager.isSpeakerphoneOn).thenReturn(true)

        underTest.monitorAudioRoute().test {
            assertThat(awaitItem().current).isEqualTo(AudioDevice.SpeakerPhone)
        }
    }

    @Test
    fun `test that monitorAudioRoute emits bluetooth when bluetooth sco is on`() = runTest {
        stubOutputs(earpiece, speaker, bluetooth)
        whenever(audioManager.isBluetoothScoOn).thenReturn(true)

        underTest.monitorAudioRoute().test {
            assertThat(awaitItem().current).isEqualTo(AudioDevice.Bluetooth)
        }
    }

    @Test
    fun `test that monitorAudioRoute replaces the earpiece with a connected wired headset`() =
        runTest {
            stubOutputs(earpiece, speaker, wiredHeadset)

            underTest.monitorAudioRoute().test {
                assertThat(awaitItem()).isEqualTo(
                    AudioRoute(
                        current = AudioDevice.WiredHeadset,
                        available = setOf(AudioDevice.WiredHeadset, AudioDevice.SpeakerPhone),
                    )
                )
            }
        }

    @Test
    fun `test that monitorAudioRoute emits a new route when a device connects`() = runTest {
        stubOutputs(earpiece, speaker)

        underTest.monitorAudioRoute().test {
            awaitItem()
            stubOutputs(earpiece, speaker, bluetooth)
            captureDeviceCallback().onAudioDevicesAdded(arrayOf(bluetooth))

            assertThat(awaitItem().available).contains(AudioDevice.Bluetooth)
        }
    }

    @Test
    fun `test that monitorAudioRoute emits a new route when setDevice changes the route`() =
        runTest {
            stubOutputs(earpiece, speaker)

            underTest.monitorAudioRoute().test {
                awaitItem()
                whenever(audioManager.isSpeakerphoneOn).thenReturn(true)
                underTest.setDevice(AudioDevice.SpeakerPhone)

                assertThat(awaitItem().current).isEqualTo(AudioDevice.SpeakerPhone)
            }
        }

    @Test
    fun `test that monitorAudioRoute unregisters the device callback when the collection stops`() =
        runTest {
            stubOutputs(earpiece, speaker)

            underTest.monitorAudioRoute().test {
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }

            val deviceCallback = captureDeviceCallback()
            verify(audioManager).unregisterAudioDeviceCallback(deviceCallback)
        }

    @Test
    fun `test that setDevice turns the speakerphone on and stops bluetooth sco for the speaker`() {
        stubOutputs(earpiece, speaker, bluetooth)
        whenever(audioManager.isBluetoothScoOn).thenReturn(true)

        val actual = underTest.setDevice(AudioDevice.SpeakerPhone)

        assertThat(actual).isTrue()
        inOrder(audioManager) {
            verify(audioManager).isBluetoothScoOn = false
            verify(audioManager).stopBluetoothSco()
            verify(audioManager).isSpeakerphoneOn = true
        }
    }

    @Test
    fun `test that setDevice starts bluetooth sco for bluetooth`() {
        stubOutputs(earpiece, speaker, bluetooth)

        val actual = underTest.setDevice(AudioDevice.Bluetooth)

        assertThat(actual).isTrue()
        inOrder(audioManager) {
            verify(audioManager).isSpeakerphoneOn = false
            verify(audioManager).startBluetoothSco()
            verify(audioManager).isBluetoothScoOn = true
        }
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(AudioDevice::class, names = ["Earpiece", "WiredHeadset"])
    fun `test that setDevice turns the speakerphone off for a private device`(device: AudioDevice) {
        stubOutputs(earpiece, speaker)
        if (device == AudioDevice.WiredHeadset) stubOutputs(speaker, wiredHeadset)

        val actual = underTest.setDevice(device)

        assertThat(actual).isTrue()
        verify(audioManager).isSpeakerphoneOn = false
        verify(audioManager, never()).startBluetoothSco()
    }

    @Test
    fun `test that setDevice returns false when the device is not available`() {
        stubOutputs(earpiece, speaker)

        val actual = underTest.setDevice(AudioDevice.Bluetooth)

        assertThat(actual).isFalse()
        verify(audioManager, never()).startBluetoothSco()
        verify(audioManager, never()).isSpeakerphoneOn = false
    }

    @Test
    fun `test that setDevice returns false for none`() {
        stubOutputs(earpiece, speaker)

        assertThat(underTest.setDevice(AudioDevice.None)).isFalse()
    }

    @Test
    fun `test that clearDevice stops bluetooth sco and turns the speakerphone off`() {
        whenever(audioManager.isBluetoothScoOn).thenReturn(true)

        underTest.clearDevice()

        verify(audioManager).stopBluetoothSco()
        verify(audioManager).isSpeakerphoneOn = false
    }

    private fun stubOutputs(vararg devices: AudioDeviceInfo) {
        whenever(audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)).thenReturn(devices)
    }

    private fun captureDeviceCallback(): AudioDeviceCallback {
        val captor = argumentCaptor<AudioDeviceCallback>()
        verify(audioManager).registerAudioDeviceCallback(captor.capture(), anyOrNull())
        return captor.lastValue
    }

    private fun deviceInfo(type: Int) = mock<AudioDeviceInfo> {
        on { this.type }.thenReturn(type)
    }
}
