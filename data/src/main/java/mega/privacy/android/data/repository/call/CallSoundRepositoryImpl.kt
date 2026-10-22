package mega.privacy.android.data.repository.call

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mega.privacy.android.data.gateway.call.CallSoundPlayerGateway
import mega.privacy.android.domain.entity.call.CallCue
import mega.privacy.android.domain.entity.call.CallTone
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.CallSoundRepository
import timber.log.Timber
import javax.inject.Inject

/**
 * [CallSoundRepository] implementation that plays the sounds with [CallSoundPlayerGateway].
 *
 * The public functions only record the request. One coroutine applies the tone with the highest
 * priority, and another coroutine plays the cues, so the calls to each player run in the order of
 * the requests and never overlap.
 */
internal class CallSoundRepositoryImpl @Inject constructor(
    private val callSoundPlayerGateway: CallSoundPlayerGateway,
    @ApplicationScope applicationScope: CoroutineScope,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) : CallSoundRepository {

    private val startedTones = MutableStateFlow(emptySet<CallTone>())

    // A cue that has not started when the next cue arrives is dropped, because the next cue would
    // stop it immediately.
    private val cues = Channel<CallCue>(Channel.CONFLATED)

    init {
        applicationScope.launch(ioDispatcher) {
            startedTones.map { tones -> tones.maxOrNull() }
                .dropWhile { it == null }
                .distinctUntilChanged()
                .collect { tone -> applyTone(tone) }
        }
        applicationScope.launch(ioDispatcher) {
            for (cue in cues) playCueSound(cue)
        }
    }

    override fun playCue(cue: CallCue) {
        cues.trySend(cue)
    }

    override fun startTone(tone: CallTone) {
        startedTones.update { it + tone }
    }

    override fun stopTone(tone: CallTone) {
        startedTones.update { it - tone }
    }

    private fun applyTone(tone: CallTone?) {
        runCatching {
            if (tone == null) {
                callSoundPlayerGateway.stopTone()
            } else {
                callSoundPlayerGateway.playTone(tone)
            }
        }.onFailure { Timber.e(it, "Call tone $tone failed") }
    }

    private fun playCueSound(cue: CallCue) {
        runCatching { callSoundPlayerGateway.playCue(cue) }
            .onFailure { Timber.e(it, "Call cue $cue failed") }
    }
}
