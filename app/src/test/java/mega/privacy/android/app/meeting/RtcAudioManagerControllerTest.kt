package mega.privacy.android.app.meeting

import android.os.Build
import android.os.Looper
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.meeting.gateway.RTCAudioManagerGateway
import mega.privacy.android.domain.entity.chat.ProximitySensorState
import mega.privacy.android.domain.usecase.call.RouteCallAudioByProximityUseCase
import mega.privacy.android.domain.usecase.proximity.KeepScreenOffWhileNearUseCase
import mega.privacy.android.domain.usecase.proximity.MonitorProximityUseCase
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Robolectric tests for [RtcAudioManagerController].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.P], manifest = Config.NONE)
class RtcAudioManagerControllerTest {

    private val rtcAudioManagerGateway = mock<RTCAudioManagerGateway>()
    private val callLocalVideoController = mock<CallLocalVideoController>()
    private val monitorProximityUseCase = mock<MonitorProximityUseCase>()
    private val keepScreenOffWhileNearUseCase = mock<KeepScreenOffWhileNearUseCase>()
    private val routeCallAudioByProximityUseCase = mock<RouteCallAudioByProximityUseCase>()

    private val underTest = RtcAudioManagerController(
        rtcAudioManagerGateway = rtcAudioManagerGateway,
        callLocalVideoController = callLocalVideoController,
        monitorProximityUseCase = monitorProximityUseCase,
        keepScreenOffWhileNearUseCase = keepScreenOffWhileNearUseCase,
        routeCallAudioByProximityUseCase = routeCallAudioByProximityUseCase,
    )

    @Test
    fun `test that createOrUpdateAudioManager starts monitoring and updates the gateway on the main thread`() {
        val isSpeakerOn = true
        val type = 42

        underTest.createOrUpdateAudioManager(isSpeakerOn, type)
        shadowOf(Looper.getMainLooper()).idle()

        verify(callLocalVideoController).startMonitoring()
        verify(rtcAudioManagerGateway).createOrUpdateAudioManager(isSpeakerOn, type)
    }

    @Test
    fun `test that stopIncomingCallAlert delegates the chat to the gateway`() {
        val chatId = 123L

        underTest.stopIncomingCallAlert(chatId)

        verify(rtcAudioManagerGateway).stopIncomingCallAlert(chatId)
    }

    @Test
    fun `test that monitorProximity routes proximity changes to the local video controller`() =
        runTest {
            val proximity = MutableSharedFlow<ProximitySensorState>()
            whenever(monitorProximityUseCase()).thenReturn(proximity)
            val job = launch(UnconfinedTestDispatcher(testScheduler)) {
                underTest.monitorProximity()
            }

            proximity.emit(ProximitySensorState.Near)
            proximity.emit(ProximitySensorState.Far)
            job.cancel()

            inOrder(callLocalVideoController) {
                verify(callLocalVideoController).onProximityChanged(true)
                verify(callLocalVideoController).onProximityChanged(false)
            }
        }

    @Test
    fun `test that monitorProximity keeps the screen off near the ear and routes the call audio`() =
        runTest {
            whenever(monitorProximityUseCase()).thenReturn(MutableSharedFlow())
            val job = launch(UnconfinedTestDispatcher(testScheduler)) {
                underTest.monitorProximity()
            }
            job.cancel()

            verify(keepScreenOffWhileNearUseCase).invoke()
            verify(routeCallAudioByProximityUseCase).invoke()
        }
}
