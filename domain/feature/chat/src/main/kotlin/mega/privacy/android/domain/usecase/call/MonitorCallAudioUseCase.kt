package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.entity.call.AudioDevice
import mega.privacy.android.domain.entity.call.CallAudioSession
import mega.privacy.android.domain.entity.call.CallAudioState
import mega.privacy.android.domain.logging.Log
import javax.inject.Inject

/**
 * Applies the call audio that [MonitorCallAudioStateUseCase] derives from the call state.
 *
 * - While the state has a session, [RouteCallAudioUseCase] routes the call audio on the default
 *   device of the session. When the state has no session, the routing is cancelled, and that ends
 *   the session. A change of the default device does not start a new session.
 * - When the default device is evaluated again, the call audio moves to the new default only if
 *   the call audio still plays on the previous default. Another device means that the user
 *   selected a device or that a headset is connected, and both win over the default.
 * - The ringback starts and stops when [CallAudioState.isRingbackNeeded] changes.
 * - The incoming call alert of a chat stops when the chat leaves
 *   [CallAudioState.ringingChatIds].
 *
 * This use case must be the only caller of [RouteCallAudioUseCase], because the end of one session
 * ends every other session.
 */
class MonitorCallAudioUseCase @Inject constructor(
    private val monitorCallAudioStateUseCase: MonitorCallAudioStateUseCase,
    private val routeCallAudioUseCase: RouteCallAudioUseCase,
    private val monitorCallAudioRouteUseCase: MonitorCallAudioRouteUseCase,
    private val selectCallAudioDeviceUseCase: SelectCallAudioDeviceUseCase,
    private val startCallRingbackUseCase: StartCallRingbackUseCase,
    private val stopCallRingbackUseCase: StopCallRingbackUseCase,
    private val stopIncomingCallAlertUseCase: StopIncomingCallAlertUseCase,
    private val isSystemCallIntegrationEnabledUseCase: IsSystemCallIntegrationEnabledUseCase,
) {

    /**
     * Applies the call audio state until the calling coroutine is cancelled. Then ends the session
     * and stops the ringback that this function started.
     *
     * The function does not return normally.
     */
    suspend operator fun invoke() {
        var isRingbackStarted = false
        try {
            coroutineScope {
                var sessionJob: Job? = null
                var previous = CallAudioState(
                    session = null,
                    isRingbackNeeded = false,
                    ringingChatIds = emptySet(),
                )
                monitorCallAudioStateUseCase().collect { state ->
                    val session = state.session
                    val previousSession = previous.session
                    when {
                        session != null && sessionJob == null ->
                            sessionJob = launch { route(session) }

                        session == null && sessionJob != null -> {
                            // The previous session must end before a new session starts,
                            // because its end ends the new session too.
                            sessionJob?.cancelAndJoin()
                            sessionJob = null
                        }

                        session != null && previousSession != null &&
                                session.isDefaultChanged(previousSession) ->
                            applyDefault(previousSession.defaultDevice, session.defaultDevice)
                    }
                    if (state.isRingbackNeeded != isRingbackStarted) {
                        runLogged("Failed to start or stop the ringback") {
                            if (state.isRingbackNeeded) {
                                startCallRingbackUseCase()
                            } else {
                                stopCallRingbackUseCase()
                            }
                        }
                        isRingbackStarted = state.isRingbackNeeded
                    }
                    (previous.ringingChatIds - state.ringingChatIds).forEach { chatId ->
                        runLogged("Failed to stop the incoming call alert") {
                            stopIncomingCallAlertUseCase(chatId)
                        }
                    }
                    previous = state
                }
            }
        } finally {
            if (isRingbackStarted) {
                withContext(NonCancellable) {
                    runLogged("Failed to stop the ringback") { stopCallRingbackUseCase() }
                }
            }
        }
    }

    private suspend fun route(session: CallAudioSession) =
        runLogged("Call audio routing failed") {
            // The system call integration adds each call that the user joins, but the meeting
            // onboarding screen has no call.
            val isSystemCallExpected =
                session.isStartedByCall && isSystemCallIntegrationEnabledUseCase()
            routeCallAudioUseCase(session.defaultDevice, isSystemCallExpected)
        }

    private fun CallAudioSession.isDefaultChanged(previous: CallAudioSession) =
        isDefaultReevaluated && !previous.isDefaultReevaluated &&
                defaultDevice != previous.defaultDevice

    private suspend fun applyDefault(previousDefault: AudioDevice, newDefault: AudioDevice) =
        runLogged("Failed to apply the evaluated default call audio device") {
            val route = monitorCallAudioRouteUseCase().first()
            if (route.current == previousDefault && newDefault in route.available) {
                selectCallAudioDeviceUseCase(newDefault)
            }
        }

    private suspend fun runLogged(message: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(message, e)
        }
    }
}
