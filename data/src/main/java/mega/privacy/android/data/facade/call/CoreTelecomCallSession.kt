package mega.privacy.android.data.facade.call

import androidx.core.telecom.CallControlScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import mega.privacy.android.data.gateway.call.SystemCallListener
import mega.privacy.android.data.mapper.call.CallEndpointTypeMapper

/**
 * The collectors and the [CoreTelecomCallAudioControl] of one core-telecom call.
 *
 * `CallsManager.addCall` does not return until all the coroutines in its [CallControlScope] are
 * complete. The collectors never complete on their own, because their flows are channels that
 * close only when the setup of the call fails. So [end] must cancel them when the call ends,
 * otherwise `addCall` does not return.
 *
 * @param addAudioControl Publishes the audio control of the call.
 * @param removeAudioControl Removes the audio control of the call when the call ends.
 */
internal class CoreTelecomCallSession(
    private val listener: SystemCallListener,
    private val callEndpointTypeMapper: CallEndpointTypeMapper,
    private val addAudioControl: (CoreTelecomCallAudioControl) -> Unit,
    private val removeAudioControl: (CoreTelecomCallAudioControl) -> Unit,
) {

    private var audioControl: CoreTelecomCallAudioControl? = null
    private var jobs: List<Job> = emptyList()
    private var isEnded = false

    /**
     * Starts the collectors in [scope] and publishes the audio control of the call. It does
     * nothing when the call already ended, because the system can disconnect the call before
     * core-telecom runs the block of `addCall`.
     */
    fun start(scope: CallControlScope): Unit = synchronized(this) {
        if (isEnded) return
        val control = CoreTelecomCallAudioControl(scope, callEndpointTypeMapper)
        audioControl = control
        jobs = listOf(
            scope.launch { control.monitorEndpoints() },
            scope.launch {
                // The first value is the mute state of the device when the call starts. It is not
                // a request of the user, so only the changes after it are sent.
                scope.isMuted.distinctUntilChanged().drop(1).collect { listener.onMuteChanged(it) }
            },
        )
        addAudioControl(control)
    }

    /**
     * Cancels the collectors and removes the audio control. Only the first call has an effect.
     */
    fun end(): Unit = synchronized(this) {
        if (isEnded) return
        isEnded = true
        jobs.forEach { it.cancel() }
        audioControl?.let(removeAudioControl)
    }
}
