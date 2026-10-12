package mega.privacy.android.data.repository.call

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.call.CallAudioDeviceGateway
import mega.privacy.android.data.gateway.call.CallAudioModeGateway
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.AudioRoute
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CallAudioRouteRepositoryImplTest {

    private lateinit var underTest: CallAudioRouteRepositoryImpl

    private val callAudioDeviceGateway = mock<CallAudioDeviceGateway>()
    private val callAudioModeGateway = mock<CallAudioModeGateway>()

    private lateinit var applicationScope: CoroutineScope
    private lateinit var platformRoute: MutableStateFlow<AudioRoute>

    private val phone = setOf(AudioDevice.Earpiece, AudioDevice.SpeakerPhone)
    private val noRoute = AudioRoute(current = AudioDevice.None, available = emptySet())

    @BeforeEach
    fun setUp() {
        reset(callAudioDeviceGateway, callAudioModeGateway)
        platformRoute = MutableStateFlow(AudioRoute(current = AudioDevice.Earpiece, available = phone))
        whenever(callAudioDeviceGateway.monitorAudioRoute()).thenReturn(platformRoute)
        whenever(callAudioDeviceGateway.setDevice(any())).thenReturn(true)
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        underTest = CallAudioRouteRepositoryImpl(
            callAudioDeviceGateway = callAudioDeviceGateway,
            callAudioModeGateway = callAudioModeGateway,
            applicationScope = applicationScope,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
    }

    @Test
    fun `test that monitorAudioRoute emits no route when no session is active`() = runTest {
        underTest.monitorAudioRoute().test {
            assertThat(awaitItem()).isEqualTo(noRoute)
        }
        verify(callAudioDeviceGateway, never()).monitorAudioRoute()
    }

    @Test
    fun `test that startSession enters communication mode and monitorAudioRoute emits the platform route`() =
        runTest {
            underTest.startSession(AudioDevice.Earpiece)

            verify(callAudioModeGateway).enterCommunicationMode()
            underTest.monitorAudioRoute().test {
                assertThat(awaitItem()).isEqualTo(platformRoute.value)
            }
        }

    @Test
    fun `test that monitorAudioRoute emits the new route when the platform route changes`() =
        runTest {
            underTest.startSession(AudioDevice.Earpiece)

            underTest.monitorAudioRoute().test {
                awaitItem()
                val newRoute = AudioRoute(
                    current = AudioDevice.Bluetooth,
                    available = phone + AudioDevice.Bluetooth,
                )
                platformRoute.value = newRoute

                assertThat(awaitItem()).isEqualTo(newRoute)
            }
        }

    @Test
    fun `test that monitorAudioRoute stops the platform monitoring when the collection stops`() =
        runTest {
            underTest.startSession(AudioDevice.Earpiece)

            underTest.monitorAudioRoute().test {
                awaitItem()
                assertThat(platformRoute.subscriptionCount.value).isEqualTo(1)
                cancelAndIgnoreRemainingEvents()
            }

            assertThat(platformRoute.subscriptionCount.value).isEqualTo(0)
        }

    @Test
    fun `test that startSession routes to the preferred device when it is available`() = runTest {
        underTest.startSession(AudioDevice.SpeakerPhone)

        verify(callAudioDeviceGateway).setDevice(AudioDevice.SpeakerPhone)
    }

    @Test
    fun `test that startSession routes to the preferred device when it becomes available`() =
        runTest {
            underTest.startSession(AudioDevice.Bluetooth)
            verify(callAudioDeviceGateway, never()).setDevice(any())

            platformRoute.value = AudioRoute(
                current = AudioDevice.Earpiece,
                available = phone + AudioDevice.Bluetooth,
            )

            verify(callAudioDeviceGateway).setDevice(AudioDevice.Bluetooth)
        }

    @Test
    fun `test that startSession only replaces the preferred device when a session is active`() =
        runTest {
            underTest.startSession(AudioDevice.Bluetooth)

            underTest.startSession(AudioDevice.SpeakerPhone)
            platformRoute.value = AudioRoute(
                current = AudioDevice.Earpiece,
                available = phone + AudioDevice.Bluetooth,
            )

            verify(callAudioModeGateway, times(1)).enterCommunicationMode()
            verify(callAudioDeviceGateway).setDevice(AudioDevice.SpeakerPhone)
            verify(callAudioDeviceGateway, never()).setDevice(AudioDevice.Bluetooth)
        }

    @Test
    fun `test that select routes to the device when a session is active`() = runTest {
        underTest.startSession(AudioDevice.Earpiece)

        underTest.select(AudioDevice.SpeakerPhone)

        verify(callAudioDeviceGateway).setDevice(AudioDevice.SpeakerPhone)
    }

    @Test
    fun `test that select does nothing when no session is active`() = runTest {
        underTest.select(AudioDevice.SpeakerPhone)

        verify(callAudioDeviceGateway, never()).setDevice(any())
    }

    @Test
    fun `test that select stops waiting for the preferred device`() = runTest {
        underTest.startSession(AudioDevice.Bluetooth)

        underTest.select(AudioDevice.SpeakerPhone)
        platformRoute.value = AudioRoute(
            current = AudioDevice.SpeakerPhone,
            available = phone + AudioDevice.Bluetooth,
        )

        verify(callAudioDeviceGateway, never()).setDevice(AudioDevice.Bluetooth)
    }

    @Test
    fun `test that select keeps waiting for the preferred device when the platform rejects the device`() =
        runTest {
            whenever(callAudioDeviceGateway.setDevice(AudioDevice.WiredHeadset)).thenReturn(false)
            underTest.startSession(AudioDevice.Bluetooth)

            underTest.select(AudioDevice.WiredHeadset)
            platformRoute.value = AudioRoute(
                current = AudioDevice.Earpiece,
                available = phone + AudioDevice.Bluetooth,
            )

            verify(callAudioDeviceGateway).setDevice(AudioDevice.Bluetooth)
        }

    @Test
    fun `test that endSession clears the device and exits communication mode`() = runTest {
        underTest.startSession(AudioDevice.Earpiece)

        underTest.endSession()

        inOrder(callAudioDeviceGateway, callAudioModeGateway) {
            verify(callAudioDeviceGateway).clearDevice()
            verify(callAudioModeGateway).exitCommunicationMode()
        }
    }

    @Test
    fun `test that monitorAudioRoute emits no route when the session ends`() = runTest {
        underTest.startSession(AudioDevice.Earpiece)

        underTest.monitorAudioRoute().test {
            assertThat(awaitItem()).isEqualTo(platformRoute.value)
            underTest.endSession()

            assertThat(awaitItem()).isEqualTo(noRoute)
        }
    }

    @Test
    fun `test that endSession stops waiting for the preferred device`() = runTest {
        underTest.startSession(AudioDevice.Bluetooth)

        underTest.endSession()
        platformRoute.value = AudioRoute(
            current = AudioDevice.Earpiece,
            available = phone + AudioDevice.Bluetooth,
        )

        verify(callAudioDeviceGateway, never()).setDevice(any())
    }

    @Test
    fun `test that endSession does nothing when no session is active`() = runTest {
        underTest.endSession()

        verifyNoInteractions(callAudioModeGateway)
        verify(callAudioDeviceGateway, never()).clearDevice()
    }

    @Test
    fun `test that a new session starts after the previous session ends`() = runTest {
        underTest.startSession(AudioDevice.Earpiece)
        underTest.endSession()

        underTest.startSession(AudioDevice.SpeakerPhone)

        verify(callAudioModeGateway, times(2)).enterCommunicationMode()
        verify(callAudioDeviceGateway).setDevice(AudioDevice.SpeakerPhone)
    }
}
