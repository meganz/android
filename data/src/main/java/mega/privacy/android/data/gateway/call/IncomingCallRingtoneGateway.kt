package mega.privacy.android.data.gateway.call

/**
 * Plays the ringtone of the device for an incoming call.
 */
internal interface IncomingCallRingtoneGateway {

    /**
     * Plays the default ringtone in a loop until [stop] is called. Stops the previous ringtone
     * first. Does nothing if the device has no ringtone.
     *
     * @param requestAudioFocus True to take the transient audio focus while the ringtone plays.
     */
    fun play(requestAudioFocus: Boolean)

    /**
     * Stops the ringtone and abandons the audio focus that [play] took. Does nothing if the
     * ringtone is not playing.
     */
    fun stop()
}
