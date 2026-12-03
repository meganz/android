package mega.privacy.android.app.meeting

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.CallAudioScenario
import mega.privacy.android.domain.usecase.call.GetDefaultCallAudioDeviceUseCase
import mega.privacy.android.domain.usecase.call.RouteCallAudioUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CallAudioRoutingControllerTest {

    private lateinit var underTest: CallAudioRoutingController

    private val routeCallAudioUseCase = mock<RouteCallAudioUseCase>()
    private val getDefaultCallAudioDeviceUseCase = mock<GetDefaultCallAudioDeviceUseCase>()

    private lateinit var applicationScope: CoroutineScope
    private var activeSessions = 0
    private var maxActiveSessions = 0

    @BeforeEach
    fun setUp() {
        reset(
            routeCallAudioUseCase,
            getDefaultCallAudioDeviceUseCase,
        )
        activeSessions = 0
        maxActiveSessions = 0
        whenever(getDefaultCallAudioDeviceUseCase(CallAudioScenario.VideoCall))
            .thenReturn(AudioDevice.SpeakerPhone)
        whenever(getDefaultCallAudioDeviceUseCase(CallAudioScenario.AudioCall))
            .thenReturn(AudioDevice.Earpiece)
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        underTest = CallAudioRoutingController(
            applicationScope = applicationScope,
            routeCallAudioUseCase = routeCallAudioUseCase,
            getDefaultCallAudioDeviceUseCase = getDefaultCallAudioDeviceUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
    }

    @Test
    fun `test that start routes call audio with the default device of the scenario`() = runTest {
        stubRoutingUntilCancelled()

        underTest.start(CallAudioScenario.AudioCall)

        verify(routeCallAudioUseCase).invoke(AudioDevice.Earpiece)
        assertThat(activeSessions).isEqualTo(1)
    }

    @Test
    fun `test that stop cancels the routing`() = runTest {
        stubRoutingUntilCancelled()
        underTest.start(CallAudioScenario.VideoCall)

        underTest.stop()

        assertThat(activeSessions).isEqualTo(0)
    }

    @Test
    fun `test that stopAndJoin returns after the routing ended`() = runTest {
        stubRoutingUntilCancelled()
        underTest.start(CallAudioScenario.VideoCall)

        underTest.stopAndJoin()

        assertThat(activeSessions).isEqualTo(0)
    }

    @Test
    fun `test that stopAndJoin does nothing when no routing is active`() = runTest {
        underTest.stopAndJoin()

        assertThat(activeSessions).isEqualTo(0)
    }

    @Test
    fun `test that start ends the previous routing before the new routing starts`() = runTest {
        stubRoutingUntilCancelled()
        underTest.start(CallAudioScenario.VideoCall)

        underTest.start(CallAudioScenario.AudioCall)

        verify(routeCallAudioUseCase).invoke(AudioDevice.SpeakerPhone)
        verify(routeCallAudioUseCase).invoke(AudioDevice.Earpiece)
        assertThat(activeSessions).isEqualTo(1)
        assertThat(maxActiveSessions).isEqualTo(1)
    }

    @Test
    fun `test that start does not crash when the routing fails`() = runTest {
        whenever(routeCallAudioUseCase(any(), any())).thenThrow(IllegalStateException())

        underTest.start(CallAudioScenario.VideoCall)

        verify(routeCallAudioUseCase).invoke(AudioDevice.SpeakerPhone)
    }

    private suspend fun stubRoutingUntilCancelled() {
        whenever(routeCallAudioUseCase(any(), any())).doSuspendableAnswer {
            activeSessions++
            maxActiveSessions = maxOf(maxActiveSessions, activeSessions)
            try {
                awaitCancellation()
            } finally {
                activeSessions--
            }
        }
    }
}
