package mega.privacy.android.data.gateway.call

/**
 * Puts the platform audio into the state that a voice call needs, and restores the previous state.
 */
internal interface CallAudioModeGateway {

    /**
     * Requests audio focus for voice communication and sets the communication audio mode. Saves
     * the previous audio mode first. Turns off the global microphone mute, because a muted
     * microphone sends no call audio. Does nothing if communication mode is already active.
     */
    fun enterCommunicationMode()

    /**
     * Abandons the audio focus and restores the audio mode that was active before
     * [enterCommunicationMode]. Turns the global microphone mute on again only if
     * [enterCommunicationMode] turned it off and it is still off. Another component that saves and
     * restores the mute in the same call therefore keeps its restored value. Does nothing if
     * communication mode is not active.
     */
    fun exitCommunicationMode()
}
