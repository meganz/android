package mega.privacy.android.data.facade.call

import androidx.core.telecom.CallControlResult
import androidx.core.telecom.CallControlScope
import androidx.core.telecom.CallEndpointCompat
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.mapper.call.CallEndpointTypeMapper
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CoreTelecomCallAudioControlTest {

    private lateinit var underTest: CoreTelecomCallAudioControl

    private val scope = mock<CallControlScope>()

    private lateinit var currentEndpoint: Channel<CallEndpointCompat>
    private lateinit var availableEndpoints: Channel<List<CallEndpointCompat>>

    private val earpiece = endpoint(CallEndpointCompat.TYPE_EARPIECE)
    private val speaker = endpoint(CallEndpointCompat.TYPE_SPEAKER)
    private val firstBluetooth = endpoint(CallEndpointCompat.TYPE_BLUETOOTH)
    private val secondBluetooth = endpoint(CallEndpointCompat.TYPE_BLUETOOTH)
    private val streaming = endpoint(CallEndpointCompat.TYPE_STREAMING)

    @BeforeEach
    fun setUp() {
        reset(scope)
        currentEndpoint = Channel(Channel.UNLIMITED)
        availableEndpoints = Channel(Channel.UNLIMITED)
        whenever(scope.currentCallEndpoint).thenReturn(currentEndpoint.receiveAsFlow())
        whenever(scope.availableEndpoints).thenReturn(availableEndpoints.receiveAsFlow())
        scope.stub {
            onBlocking { requestEndpointChange(any()) } doReturn CallControlResult.Success()
        }
        underTest = CoreTelecomCallAudioControl(scope, CallEndpointTypeMapper())
    }

    @Test
    fun `test that monitorAudioRoute emits nothing when the system has not reported the endpoints`() =
        runTest {
            startMonitoring()
            currentEndpoint.send(earpiece)

            underTest.monitorAudioRoute().test {
                expectNoEvents()
            }
        }

    @Test
    fun `test that monitorAudioRoute maps the endpoints to the audio route`() = runTest {
        startMonitoring()
        currentEndpoint.send(firstBluetooth)
        availableEndpoints.send(listOf(earpiece, speaker, firstBluetooth, streaming))

        underTest.monitorAudioRoute().test {
            assertThat(awaitItem()).isEqualTo(
                AudioRoute(
                    current = AudioDevice.Bluetooth,
                    available = setOf(
                        AudioDevice.Earpiece,
                        AudioDevice.SpeakerPhone,
                        AudioDevice.Bluetooth,
                    ),
                )
            )
        }
    }

    @Test
    fun `test that monitorAudioRoute emits no current device when the current endpoint has no audio device`() =
        runTest {
            startMonitoring()
            currentEndpoint.send(streaming)
            availableEndpoints.send(listOf(earpiece, streaming))

            underTest.monitorAudioRoute().test {
                assertThat(awaitItem().current).isEqualTo(AudioDevice.None)
            }
        }

    @Test
    fun `test that monitorAudioRoute emits the new route when the endpoints change`() = runTest {
        startMonitoring()
        currentEndpoint.send(earpiece)
        availableEndpoints.send(listOf(earpiece, speaker))

        underTest.monitorAudioRoute().test {
            awaitItem()
            currentEndpoint.send(speaker)

            assertThat(awaitItem().current).isEqualTo(AudioDevice.SpeakerPhone)
        }
    }

    @Test
    fun `test that setDevice requests the endpoint of the device`() = runTest {
        startMonitoring()
        currentEndpoint.send(earpiece)
        availableEndpoints.send(listOf(earpiece, speaker))

        assertThat(underTest.setDevice(AudioDevice.SpeakerPhone)).isTrue()
        verify(scope).requestEndpointChange(speaker)
    }

    @Test
    fun `test that setDevice returns false when the device is not available`() = runTest {
        startMonitoring()
        currentEndpoint.send(earpiece)
        availableEndpoints.send(listOf(earpiece, speaker))

        assertThat(underTest.setDevice(AudioDevice.WiredHeadset)).isFalse()
        verify(scope, never()).requestEndpointChange(any())
    }

    @Test
    fun `test that setDevice returns false when the system rejects the request`() = runTest {
        scope.stub {
            onBlocking { requestEndpointChange(any()) } doReturn CallControlResult.Error(1)
        }
        startMonitoring()
        currentEndpoint.send(earpiece)
        availableEndpoints.send(listOf(earpiece, speaker))

        assertThat(underTest.setDevice(AudioDevice.SpeakerPhone)).isFalse()
    }

    @Test
    fun `test that setDevice keeps the current endpoint when it has the type of the device`() =
        runTest {
            startMonitoring()
            currentEndpoint.send(secondBluetooth)
            availableEndpoints.send(listOf(earpiece, firstBluetooth, secondBluetooth))

            assertThat(underTest.setDevice(AudioDevice.Bluetooth)).isTrue()
            verify(scope, never()).requestEndpointChange(any())
        }

    @Test
    fun `test that setDevice returns false when the system has not reported the endpoints`() =
        runTest {
            assertThat(underTest.setDevice(AudioDevice.SpeakerPhone)).isFalse()
            verify(scope, never()).requestEndpointChange(any())
        }

    private fun TestScope.startMonitoring() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            underTest.monitorEndpoints()
        }
    }

    private fun endpoint(type: Int) = mock<CallEndpointCompat> {
        on { this.type } doReturn type
    }
}
