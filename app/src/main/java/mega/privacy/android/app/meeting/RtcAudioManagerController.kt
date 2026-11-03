package mega.privacy.android.app.meeting

import android.os.Handler
import android.os.Looper
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import mega.privacy.android.app.meeting.gateway.RTCAudioManagerGateway
import mega.privacy.android.domain.entity.chat.ProximitySensorState
import mega.privacy.android.domain.usecase.call.RouteCallAudioByProximityUseCase
import mega.privacy.android.domain.usecase.proximity.KeepScreenOffWhileNearUseCase
import mega.privacy.android.domain.usecase.proximity.MonitorProximityUseCase
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates the call audio-manager lifecycle: starts the local-video screen-lock monitoring,
 * creates or updates the RTC audio manager on the main thread, and applies the proximity of the
 * phone to the call while the in-call screen is resumed.
 */
@Singleton
class RtcAudioManagerController @Inject constructor(
    private val rtcAudioManagerGateway: RTCAudioManagerGateway,
    private val callLocalVideoController: CallLocalVideoController,
    private val monitorProximityUseCase: MonitorProximityUseCase,
    private val keepScreenOffWhileNearUseCase: KeepScreenOffWhileNearUseCase,
    private val routeCallAudioByProximityUseCase: RouteCallAudioByProximityUseCase,
) {

    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * Start the local-video screen-lock monitoring and, on the main thread, create or update the
     * audio manager.
     *
     * @param isSpeakerOn Whether the speaker should be on.
     * @param type The audio manager type.
     */
    fun createOrUpdateAudioManager(isSpeakerOn: Boolean, type: Int) {
        Timber.d("Create or update audio manager, type is %s", type)
        callLocalVideoController.startMonitoring()
        mainHandler.post {
            rtcAudioManagerGateway.createOrUpdateAudioManager(isSpeakerOn, type)
        }
    }

    /**
     * Stops the incoming call alert for [chatId].
     *
     * @param chatId The chat whose call stopped ringing.
     */
    fun stopIncomingCallAlert(chatId: Long) = rtcAudioManagerGateway.stopIncomingCallAlert(chatId)

    /**
     * Applies the proximity of the phone to the call until the calling coroutine is cancelled: the
     * screen turns off near the ear, the call audio moves from the speaker to the earpiece, and
     * [CallLocalVideoController] receives each proximity change. The proximity sensor runs only
     * while this function runs, so the caller must call it only while the in-call screen is
     * resumed.
     */
    suspend fun monitorProximity() = coroutineScope {
        launch { runLogged("Proximity screen off failed") { keepScreenOffWhileNearUseCase() } }
        launch { runLogged("Proximity routing failed") { routeCallAudioByProximityUseCase() } }
        monitorProximityUseCase()
            .catch { Timber.e(it, "Proximity monitoring failed") }
            .collect { callLocalVideoController.onProximityChanged(it == ProximitySensorState.Near) }
    }

    private suspend fun runLogged(message: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, message)
        }
    }
}

/**
 * Entry point to resolve [RtcAudioManagerController] in classes that cannot use constructor or
 * field injection (hand-instantiated legacy objects and static utils).
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface RtcAudioManagerControllerEntryPoint {

    /**
     * The [RtcAudioManagerController] instance.
     */
    fun rtcAudioManagerController(): RtcAudioManagerController
}
