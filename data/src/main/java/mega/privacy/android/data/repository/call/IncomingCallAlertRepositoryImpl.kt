package mega.privacy.android.data.repository.call

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.data.gateway.call.IncomingCallAlertModeGateway
import mega.privacy.android.data.gateway.call.IncomingCallRingtoneGateway
import mega.privacy.android.data.gateway.call.IncomingCallSilenceTriggerGateway
import mega.privacy.android.data.gateway.call.IncomingCallVibrationGateway
import mega.privacy.android.domain.entity.call.CallTone
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.CallSoundRepository
import mega.privacy.android.domain.repository.IncomingCallAlertRepository
import timber.log.Timber
import javax.inject.Inject

/**
 * [IncomingCallAlertRepository] implementation that plays the ringtone and vibrates. While the
 * device is in a call, it plays the [CallTone.CallWaiting] tone with [CallSoundRepository] instead.
 *
 * The public functions only change [alertState]. One coroutine applies each new alerting chat to
 * the platform, so the platform calls run in the order of the requests and never overlap. When the
 * alerting chat changes, the coroutine cancels the work for the previous chat and stops its
 * ringtone, call-waiting tone and vibration before it applies the new chat.
 */
internal class IncomingCallAlertRepositoryImpl @Inject constructor(
    private val incomingCallAlertModeGateway: IncomingCallAlertModeGateway,
    private val incomingCallRingtoneGateway: IncomingCallRingtoneGateway,
    private val incomingCallVibrationGateway: IncomingCallVibrationGateway,
    private val incomingCallSilenceTriggerGateway: IncomingCallSilenceTriggerGateway,
    private val callSoundRepository: CallSoundRepository,
    @ApplicationScope applicationScope: CoroutineScope,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) : IncomingCallAlertRepository {

    private val alertState = MutableStateFlow(AlertState())

    init {
        applicationScope.launch(ioDispatcher) {
            alertState.map { it.alertingChatId }
                .distinctUntilChanged()
                .collectLatest { chatId -> chatId?.let { alert(it) } }
        }
    }

    override fun startAlert(chatId: Long) {
        alertState.update { state ->
            if (chatId == state.alertingChatId || chatId in state.silencedChatIds) {
                state
            } else {
                state.copy(alertingChatId = chatId)
            }
        }
    }

    override fun silenceAlert() {
        alertState.update { state ->
            state.alertingChatId?.let { state.quiet(it) } ?: state
        }
    }

    override fun ignoreAlert(chatId: Long) {
        alertState.update { state -> state.quiet(chatId) }
    }

    override fun stopAlert(chatId: Long) {
        alertState.update { state ->
            AlertState(
                alertingChatId = state.alertingChatId.takeUnless { it == chatId },
                silencedChatIds = state.silencedChatIds - chatId,
            )
        }
    }

    private suspend fun alert(chatId: Long) {
        try {
            val mode = incomingCallAlertModeGateway.getAlertMode()
            if (mode.isSilent) return
            if (mode.playRingtone) {
                incomingCallRingtoneGateway.play(requestAudioFocus = mode.requestAudioFocus)
            }
            if (mode.playCallWaitingTone) callSoundRepository.startTone(CallTone.CallWaiting)
            coroutineScope {
                if (mode.vibrate) {
                    incomingCallVibrationGateway.vibrate()
                    launch { restartVibrationAfterInterruptions() }
                }
                incomingCallSilenceTriggerGateway.monitorSilenceTriggers().first()
                coroutineContext.cancelChildren()
            }
            alertState.update { state ->
                if (state.alertingChatId == chatId) state.quiet(chatId) else state
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Timber.e(e, "Incoming call alert failed")
        } finally {
            incomingCallRingtoneGateway.stop()
            callSoundRepository.stopTone(CallTone.CallWaiting)
            incomingCallVibrationGateway.cancel()
        }
    }

    /**
     * Restarts the vibration each time the platform interrupts it. A failure stops only the
     * restarts, so that the ringtone continues.
     */
    private suspend fun restartVibrationAfterInterruptions() {
        try {
            incomingCallVibrationGateway.monitorInterruptions()
                .collect { incomingCallVibrationGateway.vibrate() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Timber.e(e, "Restarting the incoming call vibration failed")
        }
    }

    /**
     * @property alertingChatId The chat whose alert plays, or null when no alert plays.
     * @property silencedChatIds The chats that were silenced or ignored. They stay quiet until
     * [stopAlert] is called for them, because a repeat notification for the same call must not
     * ring again.
     */
    private data class AlertState(
        val alertingChatId: Long? = null,
        val silencedChatIds: Set<Long> = emptySet(),
    ) {
        fun quiet(chatId: Long) = AlertState(
            alertingChatId = alertingChatId.takeUnless { it == chatId },
            silencedChatIds = silencedChatIds + chatId,
        )
    }
}
