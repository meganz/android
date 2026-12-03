package mega.privacy.android.data.repository.call

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.call.CallAudioDeviceGateway
import mega.privacy.android.data.gateway.call.CallAudioModeGateway
import mega.privacy.android.data.gateway.call.SystemCallAudioControl
import mega.privacy.android.data.gateway.call.SystemCallGateway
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
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import kotlin.time.Duration.Companion.seconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CallAudioRouteRepositoryImplTest {

    private lateinit var underTest: CallAudioRouteRepositoryImpl

    private val callAudioDeviceGateway = mock<CallAudioDeviceGateway>()
    private val callAudioModeGateway = mock<CallAudioModeGateway>()
    private val systemCallGateway = mock<SystemCallGateway>()
    private val systemCallAudioControl = mock<SystemCallAudioControl>()

    private lateinit var applicationScope: CoroutineScope
    private lateinit var platformRoute: MutableStateFlow<AudioRoute>
    private lateinit var systemRoute: MutableStateFlow<AudioRoute>
    private lateinit var activeSystemCallAudioControl: MutableStateFlow<SystemCallAudioControl?>

    private val phone = setOf(AudioDevice.Earpiece, AudioDevice.SpeakerPhone)
    private val noRoute = AudioRoute(current = AudioDevice.None, available = emptySet())

    @BeforeEach
    fun setUp() {
        reset(callAudioDeviceGateway, callAudioModeGateway, systemCallGateway, systemCallAudioControl)
        platformRoute = MutableStateFlow(AudioRoute(current = AudioDevice.Earpiece, available = phone))
        whenever(callAudioDeviceGateway.monitorAudioRoute()).thenReturn(platformRoute)
        whenever(callAudioDeviceGateway.setDevice(any())).thenReturn(true)
        systemRoute = MutableStateFlow(AudioRoute(current = AudioDevice.Earpiece, available = phone))
        whenever(systemCallAudioControl.monitorAudioRoute()).thenReturn(systemRoute)
        systemCallAudioControl.stub { onBlocking { setDevice(any()) }.thenReturn(true) }
        activeSystemCallAudioControl = MutableStateFlow(null)
        whenever(systemCallGateway.monitorCallAudioControl()).thenReturn(activeSystemCallAudioControl)
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        underTest = createRepository(ioDispatcher = UnconfinedTestDispatcher())
    }

    private fun createRepository(ioDispatcher: CoroutineDispatcher) = CallAudioRouteRepositoryImpl(
        callAudioDeviceGateway = callAudioDeviceGateway,
        callAudioModeGateway = callAudioModeGateway,
        systemCallGateway = systemCallGateway,
        applicationScope = applicationScope,
        ioDispatcher = ioDispatcher,
    )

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
    fun `test that endSession stops the platform monitoring`() = runTest {
        underTest.startSession(AudioDevice.Earpiece)
        assertThat(platformRoute.subscriptionCount.value).isEqualTo(1)

        underTest.endSession()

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

    @Test
    fun `test that monitorAudioRoute emits the system call route when a system call is active`() =
        runTest {
            activeSystemCallAudioControl.value = systemCallAudioControl
            val route = AudioRoute(current = AudioDevice.SpeakerPhone, available = phone)
            systemRoute.value = route

            underTest.startSession(AudioDevice.Earpiece)

            underTest.monitorAudioRoute().test {
                assertThat(awaitItem()).isEqualTo(route)
            }
            verify(callAudioDeviceGateway, never()).monitorAudioRoute()
        }

    @Test
    fun `test that startSession routes to the preferred device with the system call when a system call is active`() =
        runTest {
            activeSystemCallAudioControl.value = systemCallAudioControl

            underTest.startSession(AudioDevice.SpeakerPhone)

            verify(systemCallAudioControl).setDevice(AudioDevice.SpeakerPhone)
            verify(callAudioDeviceGateway, never()).setDevice(any())
        }

    @Test
    fun `test that select routes with the system call when a system call is active`() = runTest {
        activeSystemCallAudioControl.value = systemCallAudioControl
        underTest.startSession(AudioDevice.Earpiece)

        underTest.select(AudioDevice.SpeakerPhone)

        verify(systemCallAudioControl).setDevice(AudioDevice.SpeakerPhone)
        verify(callAudioDeviceGateway, never()).setDevice(any())
    }

    @Test
    fun `test that select keeps waiting for the preferred device when the system rejects the device`() =
        runTest {
            activeSystemCallAudioControl.value = systemCallAudioControl
            systemCallAudioControl.stub {
                onBlocking { setDevice(AudioDevice.WiredHeadset) }.thenReturn(false)
            }
            underTest.startSession(AudioDevice.Bluetooth)

            underTest.select(AudioDevice.WiredHeadset)
            systemRoute.value = AudioRoute(
                current = AudioDevice.Earpiece,
                available = phone + AudioDevice.Bluetooth,
            )

            verify(systemCallAudioControl).setDevice(AudioDevice.Bluetooth)
        }

    @Test
    fun `test that the session moves the current device to the system call when a system call starts`() =
        runTest {
            underTest.startSession(AudioDevice.SpeakerPhone)
            platformRoute.value = AudioRoute(current = AudioDevice.SpeakerPhone, available = phone)

            underTest.monitorAudioRoute().test {
                assertThat(awaitItem().current).isEqualTo(AudioDevice.SpeakerPhone)

                activeSystemCallAudioControl.value = systemCallAudioControl

                assertThat(awaitItem()).isEqualTo(systemRoute.value)
                verify(callAudioDeviceGateway).clearDevice()
                verify(systemCallAudioControl).setDevice(AudioDevice.SpeakerPhone)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that the session waits for the preferred device on the system call when a system call starts`() =
        runTest {
            underTest.startSession(AudioDevice.Bluetooth)

            activeSystemCallAudioControl.value = systemCallAudioControl
            verify(systemCallAudioControl, never()).setDevice(any())
            systemRoute.value = AudioRoute(
                current = AudioDevice.Earpiece,
                available = phone + AudioDevice.Bluetooth,
            )

            verify(systemCallAudioControl).setDevice(AudioDevice.Bluetooth)
            verify(callAudioDeviceGateway, never()).setDevice(any())
        }

    @Test
    fun `test that the session moves the current device to the audio manager when the system call ends`() =
        runTest {
            activeSystemCallAudioControl.value = systemCallAudioControl
            underTest.startSession(AudioDevice.Earpiece)
            val bluetoothRoute = AudioRoute(
                current = AudioDevice.Bluetooth,
                available = phone + AudioDevice.Bluetooth,
            )
            systemRoute.value = bluetoothRoute

            underTest.monitorAudioRoute().test {
                assertThat(awaitItem()).isEqualTo(bluetoothRoute)

                activeSystemCallAudioControl.value = null
                assertThat(awaitItem()).isEqualTo(platformRoute.value)
                verify(callAudioDeviceGateway, never()).setDevice(any())

                platformRoute.value = AudioRoute(
                    current = AudioDevice.Earpiece,
                    available = phone + AudioDevice.Bluetooth,
                )

                verify(callAudioDeviceGateway).setDevice(AudioDevice.Bluetooth)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `test that endSession does not clear the audio manager device when a system call is active`() =
        runTest {
            activeSystemCallAudioControl.value = systemCallAudioControl
            underTest.startSession(AudioDevice.Earpiece)

            underTest.endSession()

            verify(callAudioDeviceGateway, never()).clearDevice()
        }

    @Test
    fun `test that startSession does not enter communication mode when a system call is active`() =
        runTest {
            activeSystemCallAudioControl.value = systemCallAudioControl

            underTest.startSession(AudioDevice.Earpiece)

            verify(callAudioModeGateway, never()).enterCommunicationMode()
        }

    @Test
    fun `test that startSession starts with the system call when the system adds the expected call`() =
        runTest {
            underTest = createRepository(ioDispatcher = StandardTestDispatcher(testScheduler))

            val start = launch {
                underTest.startSession(AudioDevice.SpeakerPhone, isSystemCallExpected = true)
            }
            runCurrent()
            verify(callAudioModeGateway, never()).enterCommunicationMode()
            activeSystemCallAudioControl.value = systemCallAudioControl
            start.join()
            runCurrent()

            verify(callAudioModeGateway, never()).enterCommunicationMode()
            verify(systemCallAudioControl).setDevice(AudioDevice.SpeakerPhone)
            verify(callAudioDeviceGateway, never()).setDevice(any())
        }

    @Test
    fun `test that startSession starts with the audio manager when the system does not add the expected call in time`() =
        runTest {
            underTest = createRepository(ioDispatcher = StandardTestDispatcher(testScheduler))

            val start = launch {
                underTest.startSession(AudioDevice.SpeakerPhone, isSystemCallExpected = true)
            }
            advanceTimeBy(4.seconds)
            verify(callAudioModeGateway, never()).enterCommunicationMode()
            advanceTimeBy(2.seconds)
            start.join()
            runCurrent()

            verify(callAudioModeGateway).enterCommunicationMode()
            verify(callAudioDeviceGateway).setDevice(AudioDevice.SpeakerPhone)
        }

    @Test
    fun `test that endSession does not exit communication mode when the session never entered it`() =
        runTest {
            activeSystemCallAudioControl.value = systemCallAudioControl
            underTest.startSession(AudioDevice.Earpiece)

            underTest.endSession()

            verifyNoInteractions(callAudioModeGateway)
        }

    @Test
    fun `test that the session exits communication mode when a system call starts`() = runTest {
        underTest.startSession(AudioDevice.Earpiece)

        activeSystemCallAudioControl.value = systemCallAudioControl

        inOrder(callAudioModeGateway, callAudioDeviceGateway) {
            verify(callAudioModeGateway).enterCommunicationMode()
            verify(callAudioDeviceGateway).clearDevice()
            verify(callAudioModeGateway).exitCommunicationMode()
        }
    }

    @Test
    fun `test that endSession does not exit communication mode again when a system call started during the session`() =
        runTest {
            underTest.startSession(AudioDevice.Earpiece)
            activeSystemCallAudioControl.value = systemCallAudioControl

            underTest.endSession()

            verify(callAudioModeGateway, times(1)).exitCommunicationMode()
        }

    @Test
    fun `test that the session enters communication mode when the system call ends`() = runTest {
        activeSystemCallAudioControl.value = systemCallAudioControl
        underTest.startSession(AudioDevice.Earpiece)

        activeSystemCallAudioControl.value = null

        verify(callAudioModeGateway).enterCommunicationMode()
        verify(callAudioModeGateway, never()).exitCommunicationMode()
    }

    @Test
    fun `test that endSession exits communication mode when the system call ended during the session`() =
        runTest {
            activeSystemCallAudioControl.value = systemCallAudioControl
            underTest.startSession(AudioDevice.Earpiece)
            activeSystemCallAudioControl.value = null

            underTest.endSession()

            inOrder(callAudioModeGateway) {
                verify(callAudioModeGateway).enterCommunicationMode()
                verify(callAudioModeGateway).exitCommunicationMode()
            }
        }

    @Test
    fun `test that endSession stops monitoring the system call`() = runTest {
        underTest.startSession(AudioDevice.Earpiece)
        assertThat(activeSystemCallAudioControl.subscriptionCount.value).isEqualTo(1)

        underTest.endSession()

        assertThat(activeSystemCallAudioControl.subscriptionCount.value).isEqualTo(0)
        activeSystemCallAudioControl.value = systemCallAudioControl
        verifyNoInteractions(systemCallAudioControl)
    }

    @Test
    fun `test that the session moves the current device to the system call when nothing collects the route`() =
        runTest {
            underTest.startSession(AudioDevice.Earpiece)
            platformRoute.value = AudioRoute(current = AudioDevice.SpeakerPhone, available = phone)

            activeSystemCallAudioControl.value = systemCallAudioControl

            verify(systemCallAudioControl).setDevice(AudioDevice.SpeakerPhone)
        }

    @Test
    fun `test that the session moves the current device to the audio manager when nothing collects the route`() =
        runTest {
            activeSystemCallAudioControl.value = systemCallAudioControl
            underTest.startSession(AudioDevice.Earpiece)
            systemRoute.value = AudioRoute(current = AudioDevice.SpeakerPhone, available = phone)

            activeSystemCallAudioControl.value = null

            verify(callAudioDeviceGateway).setDevice(AudioDevice.SpeakerPhone)
        }

    @Test
    fun `test that the session keeps the preferred device when the platform rejects it as it becomes available`() =
        runTest {
            whenever(callAudioDeviceGateway.setDevice(AudioDevice.Bluetooth)).thenReturn(false)
            underTest.startSession(AudioDevice.Bluetooth)
            platformRoute.value = AudioRoute(
                current = AudioDevice.Earpiece,
                available = phone + AudioDevice.Bluetooth,
            )
            systemRoute.value = AudioRoute(
                current = AudioDevice.Earpiece,
                available = phone + AudioDevice.Bluetooth,
            )

            activeSystemCallAudioControl.value = systemCallAudioControl

            verify(callAudioDeviceGateway).setDevice(AudioDevice.Bluetooth)
            verify(systemCallAudioControl).setDevice(AudioDevice.Bluetooth)
        }

    @Test
    fun `test that the session routes to the preferred device again when it reconnects after a rejection`() =
        runTest {
            whenever(callAudioDeviceGateway.setDevice(AudioDevice.Bluetooth))
                .thenReturn(false, true)
            underTest.startSession(AudioDevice.Bluetooth)
            val bluetoothRoute = AudioRoute(
                current = AudioDevice.Earpiece,
                available = phone + AudioDevice.Bluetooth,
            )
            platformRoute.value = bluetoothRoute
            platformRoute.value = AudioRoute(current = AudioDevice.Earpiece, available = phone)
            platformRoute.value = bluetoothRoute

            verify(callAudioDeviceGateway, times(2)).setDevice(AudioDevice.Bluetooth)
        }

    @Test
    fun `test that the session keeps moving between backends when a move fails`() = runTest {
        whenever(callAudioDeviceGateway.clearDevice())
            .thenThrow(RuntimeException("clearDevice failed"))
            .then { }
        underTest.startSession(AudioDevice.Earpiece)

        activeSystemCallAudioControl.value = systemCallAudioControl
        activeSystemCallAudioControl.value = null
        activeSystemCallAudioControl.value = systemCallAudioControl

        verify(systemCallAudioControl).setDevice(AudioDevice.Earpiece)
    }

    @Test
    fun `test that the session stops waiting for the preferred device when routing to it fails`() =
        runTest {
            whenever(callAudioDeviceGateway.setDevice(AudioDevice.Bluetooth))
                .thenThrow(RuntimeException("setDevice failed"))
            underTest.startSession(AudioDevice.Bluetooth)
            platformRoute.value = AudioRoute(
                current = AudioDevice.Earpiece,
                available = phone + AudioDevice.Bluetooth,
            )

            activeSystemCallAudioControl.value = systemCallAudioControl

            verify(systemCallAudioControl, never()).setDevice(AudioDevice.Bluetooth)
            verify(systemCallAudioControl).setDevice(AudioDevice.Earpiece)
        }
}
