package mega.privacy.android.app.meeting

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import mega.privacy.android.domain.entity.call.CallAudioScenario
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.call.GetDefaultCallAudioDeviceUseCase
import mega.privacy.android.domain.usecase.call.RouteCallAudioUseCase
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
) {

    private var routingJob: Job? = null

    /**
     * Starts routing call audio with the default device of [scenario]. If routing is active, it
     * stops first, so that the end of the previous session cannot end the new one.
     */
    @Synchronized
    fun start(scenario: CallAudioScenario) {
        val previousJob = routingJob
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
    }

    /**
     * Stops routing call audio like [stop], and returns after the session ended, so that another
     * owner of the call audio can start a session that this end cannot end.
     */
    suspend fun stopAndJoin() {
        val job = synchronized(this) { routingJob.also { routingJob = null } }
        job?.cancelAndJoin()
    }
}
