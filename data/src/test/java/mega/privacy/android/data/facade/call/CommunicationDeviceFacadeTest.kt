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
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CommunicationDeviceFacadeTest {

    private lateinit var underTest: CommunicationDeviceFacade

    private val audioManager = mock<AudioManager>()

    private val earpiece = deviceInfo(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)
    private val speaker = deviceInfo(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
    private val bluetooth = deviceInfo(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
    private val wiredHeadset = deviceInfo(AudioDeviceInfo.TYPE_WIRED_HEADSET)
    private val telephony = deviceInfo(AudioDeviceInfo.TYPE_TELEPHONY)

    @BeforeEach
    fun setUp() {
        reset(audioManager)
        underTest = CommunicationDeviceFacade(
            audioManager = audioManager,
            audioDeviceTypeMapper = AudioDeviceTypeMapper(),
        )
    }

    @Test
    fun `test that monitorAudioRoute emits the current route when collected`() = runTest {
        stubDevices(available = listOf(earpiece, speaker, telephony), current = speaker)

        underTest.monitorAudioRoute().test {
            assertThat(awaitItem()).isEqualTo(
                AudioRoute(
                    current = AudioDevice.SpeakerPhone,
                    available = setOf(AudioDevice.Earpiece, AudioDevice.SpeakerPhone),
                )
            )
        }
    }

    @Test
    fun `test that monitorAudioRoute emits none as the current device when the platform reports no device`() =
        runTest {
            stubDevices(available = listOf(earpiece, speaker), current = null)

            underTest.monitorAudioRoute().test {
                assertThat(awaitItem().current).isEqualTo(AudioDevice.None)
            }
        }

    @Test
    fun `test that monitorAudioRoute emits a new route when a device connects`() = runTest {
        stubDevices(available = listOf(earpiece, speaker), current = earpiece)

        underTest.monitorAudioRoute().test {
            awaitItem()
            stubDevices(available = listOf(earpiece, speaker, bluetooth), current = earpiece)
            captureDeviceCallback().onAudioDevicesAdded(arrayOf(bluetooth))

            assertThat(awaitItem().available).contains(AudioDevice.Bluetooth)
        }
    }

    @Test
    fun `test that monitorAudioRoute emits a new route when a device disconnects`() = runTest {
        stubDevices(available = listOf(earpiece, speaker, wiredHeadset), current = wiredHeadset)

        underTest.monitorAudioRoute().test {
            awaitItem()
            stubDevices(available = listOf(earpiece, speaker), current = earpiece)
            captureDeviceCallback().onAudioDevicesRemoved(arrayOf(wiredHeadset))

            assertThat(awaitItem()).isEqualTo(
                AudioRoute(
                    current = AudioDevice.Earpiece,
                    available = setOf(AudioDevice.Earpiece, AudioDevice.SpeakerPhone),
                )
            )
        }
    }

    @Test
    fun `test that monitorAudioRoute emits a new route when the communication device changes`() =
        runTest {
            stubDevices(available = listOf(earpiece, speaker), current = earpiece)

            underTest.monitorAudioRoute().test {
                awaitItem()
                stubDevices(available = listOf(earpiece, speaker), current = speaker)
                captureCommunicationDeviceListener().onCommunicationDeviceChanged(speaker)

                assertThat(awaitItem().current).isEqualTo(AudioDevice.SpeakerPhone)
            }
        }

    @Test
    fun `test that monitorAudioRoute does not emit the same route twice`() = runTest {
        stubDevices(available = listOf(earpiece, speaker), current = earpiece)

        underTest.monitorAudioRoute().test {
            awaitItem()
            captureDeviceCallback().onAudioDevicesAdded(arrayOf(telephony))

            expectNoEvents()
        }
    }

    @Test
    fun `test that monitorAudioRoute removes the listeners when the collection stops`() = runTest {
        stubDevices(available = listOf(earpiece, speaker), current = earpiece)

        underTest.monitorAudioRoute().test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        val deviceCallback = captureDeviceCallback()
        val communicationDeviceListener = captureCommunicationDeviceListener()
        verify(audioManager).unregisterAudioDeviceCallback(deviceCallback)
        verify(audioManager).removeOnCommunicationDeviceChangedListener(communicationDeviceListener)
    }

    @Test
    fun `test that setDevice sets the matching communication device`() {
        stubDevices(available = listOf(earpiece, speaker, bluetooth), current = earpiece)
        whenever(audioManager.setCommunicationDevice(bluetooth)).thenReturn(true)

        val actual = underTest.setDevice(AudioDevice.Bluetooth)

        assertThat(actual).isTrue()
        verify(audioManager).setCommunicationDevice(bluetooth)
    }

    @Test
    fun `test that setDevice returns false when the platform rejects the device`() {
        stubDevices(available = listOf(earpiece, speaker), current = earpiece)
        whenever(audioManager.setCommunicationDevice(speaker)).thenReturn(false)

        assertThat(underTest.setDevice(AudioDevice.SpeakerPhone)).isFalse()
    }

    @Test
    fun `test that setDevice returns false and does not route when the device is not available`() {
        stubDevices(available = listOf(earpiece, speaker), current = earpiece)

        val actual = underTest.setDevice(AudioDevice.WiredHeadset)

        assertThat(actual).isFalse()
        verify(audioManager, never()).setCommunicationDevice(any())
    }

    @Test
    fun `test that clearDevice clears the communication device`() {
        underTest.clearDevice()

        verify(audioManager).clearCommunicationDevice()
    }

    private fun stubDevices(available: List<AudioDeviceInfo>, current: AudioDeviceInfo?) {
        whenever(audioManager.availableCommunicationDevices).thenReturn(available)
        whenever(audioManager.communicationDevice).thenReturn(current)
    }

    private fun captureDeviceCallback(): AudioDeviceCallback {
        val captor = argumentCaptor<AudioDeviceCallback>()
        verify(audioManager).registerAudioDeviceCallback(captor.capture(), anyOrNull())
        return captor.lastValue
    }

    private fun captureCommunicationDeviceListener(): AudioManager.OnCommunicationDeviceChangedListener {
        val captor = argumentCaptor<AudioManager.OnCommunicationDeviceChangedListener>()
        verify(audioManager).addOnCommunicationDeviceChangedListener(any(), captor.capture())
        return captor.lastValue
    }

    private fun deviceInfo(type: Int) = mock<AudioDeviceInfo> {
        on { this.type }.thenReturn(type)
    }
}
