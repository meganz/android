package mega.privacy.android.data.gateway.call

/**
 * Reads the platform state that decides how an incoming call alerts the user.
 */
internal interface IncomingCallAlertModeGateway {

    /**
     * Gets the [IncomingCallAlertMode] for the current ringer mode and audio mode of the device.
     */
    fun getAlertMode(): IncomingCallAlertMode
}

/**
 * How an incoming call alerts the user.
 *
 * @property playRingtone True if the ringtone must play.
 * @property playCallWaitingTone True if the call-waiting tone must play instead of the ringtone,
 * because the device is in a call and the ringtone would interrupt the conversation.
 * @property vibrate True if the device must vibrate.
 * @property requestAudioFocus True if the ringtone must take the audio focus, so that other apps
 * pause their playback. It is false while the device is in a call, because the call has the focus.
 */
internal data class IncomingCallAlertMode(
    val playRingtone: Boolean,
    val playCallWaitingTone: Boolean,
    val vibrate: Boolean,
    val requestAudioFocus: Boolean,
) {

    /**
     * True if the alert does nothing.
     */
    val isSilent: Boolean
        get() = !playRingtone && !playCallWaitingTone && !vibrate
}
