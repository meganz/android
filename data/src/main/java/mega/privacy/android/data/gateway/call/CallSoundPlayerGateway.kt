package mega.privacy.android.data.gateway.call

import mega.privacy.android.domain.entity.call.CallCue
import mega.privacy.android.domain.entity.call.CallTone

/**
 * Plays the sound files of the call progress tones and the in-call cues.
 *
 * Tones and cues use different players, so a cue does not stop a tone.
 */
internal interface CallSoundPlayerGateway {

    /**
     * Plays [tone] in a loop until [stopTone] is called. Stops the tone that plays first.
     *
     * @param tone The tone to play.
     */
    fun playTone(tone: CallTone)

    /**
     * Stops the tone that plays. Does nothing if no tone plays.
     */
    fun stopTone()

    /**
     * Plays [cue] one time. Stops the cue that plays first.
     *
     * @param cue The cue to play.
     */
    fun playCue(cue: CallCue)
}
