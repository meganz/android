package mega.privacy.android.domain.repository

import mega.privacy.android.domain.entity.call.CallCue
import mega.privacy.android.domain.entity.call.CallTone

/**
 * Plays the call progress tones and the in-call cues.
 *
 * The sounds play as call signalling, so they follow the call audio route while a call audio
 * session is active. The repository does not change the call audio route, the audio mode or the
 * audio focus.
 *
 * The functions only record the request and return immediately, so callers can call them from any
 * thread, including the main thread. The implementation applies the requests in the order of the
 * calls.
 *
 * Tones and cues are independent: a cue does not stop a tone, and a tone does not stop a cue.
 */
interface CallSoundRepository {

    /**
     * Plays [cue] one time. A cue that is still playing stops, so that cues never overlap.
     *
     * @param cue The cue to play.
     */
    fun playCue(cue: CallCue)

    /**
     * Starts [tone]. The tone plays in a loop until [stopTone] is called for it. Does nothing if
     * [tone] is already started.
     *
     * If more than one tone is started, only the tone with the highest priority in [CallTone]
     * plays. A tone with a lower priority plays again when the tones with a higher priority stop.
     *
     * @param tone The tone to start.
     */
    fun startTone(tone: CallTone)

    /**
     * Stops [tone]. Does nothing if [tone] is not started, so that the owner of one tone cannot
     * stop another tone.
     *
     * @param tone The tone to stop.
     */
    fun stopTone(tone: CallTone)
}
