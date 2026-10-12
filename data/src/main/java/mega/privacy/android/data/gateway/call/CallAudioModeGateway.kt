package mega.privacy.android.data.gateway.call

/**
 * Puts the platform audio into the state that a voice call needs, and restores the previous state.
 */
internal interface CallAudioModeGateway {

    /**
     * Requests audio focus for voice communication and sets the communication audio mode. Saves
     * the previous audio mode first. Does nothing if communication mode is already active.
     */
    fun enterCommunicationMode()

    /**
     * Abandons the audio focus and restores the audio mode that was active before
     * [enterCommunicationMode]. Does nothing if communication mode is not active.
     */
    fun exitCommunicationMode()
}
