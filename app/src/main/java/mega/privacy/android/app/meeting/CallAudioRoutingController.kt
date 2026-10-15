package mega.privacy.android.app.meeting

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.CallAudioScenario
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.call.GetDefaultCallAudioDeviceUseCase
import mega.privacy.android.domain.usecase.call.MonitorCallAudioRouteUseCase
import mega.privacy.android.domain.usecase.call.RouteCallAudioUseCase
import mega.privacy.android.domain.usecase.call.SelectCallAudioDeviceUseCase
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Connects the legacy call audio manager lifecycle to the call audio routing use cases.
 */
@Singleton
class CallAudioRoutingController @Inject constructor(
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val routeCallAudioUseCase: RouteCallAudioUseCase,
    private val getDefaultCallAudioDeviceUseCase: GetDefaultCallAudioDeviceUseCase,
    private val monitorCallAudioRouteUseCase: MonitorCallAudioRouteUseCase,
    private val selectCallAudioDeviceUseCase: SelectCallAudioDeviceUseCase,
) {

    private var routingJob: Job? = null
    private var isEarpieceForProximity = false

    /**
     * Starts routing call audio with the default device of [scenario]. If routing is active, it
     * stops first, so that the end of the previous session cannot end the new one.
     */
    @Synchronized
    fun start(scenario: CallAudioScenario) {
        val previousJob = routingJob
        isEarpieceForProximity = false
        routingJob = applicationScope.launch {
            previousJob?.cancelAndJoin()
            try {
                routeCallAudioUseCase(getDefaultCallAudioDeviceUseCase(scenario))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Call audio routing failed")
            }
        }
    }

    /**
     * Stops routing call audio and restores the audio state from before [start].
     */
    @Synchronized
    fun stop() {
        routingJob?.cancel()
        routingJob = null
        isEarpieceForProximity = false
    }

    /**
     * Moves call audio from the speaker to the earpiece while the phone is near the ear.
     *
     * @param isNear True if the proximity sensor reports that an object is near.
     * @param restoreSpeakerWhenFar True to move call audio back to the speaker when the phone
     * moves away from the ear. Otherwise, the call audio stays on the earpiece.
     */
    fun onProximityChanged(isNear: Boolean, restoreSpeakerWhenFar: Boolean) {
        applicationScope.launch {
            runCatching {
                val current = monitorCallAudioRouteUseCase().first().current
                when {
                    isNear && current == AudioDevice.SpeakerPhone -> {
                        isEarpieceForProximity = restoreSpeakerWhenFar
                        selectCallAudioDeviceUseCase(AudioDevice.Earpiece)
                    }

                    !isNear && isEarpieceForProximity -> {
                        isEarpieceForProximity = false
                        if (current == AudioDevice.Earpiece) {
                            selectCallAudioDeviceUseCase(AudioDevice.SpeakerPhone)
                        }
                    }
                }
            }.onFailure { Timber.e(it, "Proximity routing failed") }
        }
    }
}
