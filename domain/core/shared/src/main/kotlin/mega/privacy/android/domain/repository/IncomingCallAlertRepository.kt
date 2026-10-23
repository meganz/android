package mega.privacy.android.domain.repository

/**
 * Alerts the user to an incoming call with the ringtone and vibration.
 *
 * Only one chat can alert at a time. The alert follows the ringer mode of the device. While the
 * device is already in a call, the alert plays the call-waiting tone instead of the ringtone and
 * does not vibrate, so that it does not interrupt the conversation. The alert silences itself when
 * the user changes the ring volume or disconnects a wired headset. A screen timeout does not
 * silence the alert, because the call must keep ringing when the screen turns off.
 *
 * The functions only record the request and return immediately, so callers can call them from any
 * thread, including the main thread. The implementation applies the requests in the order of the
 * calls, so a [stopAlert] that follows a [startAlert] for the same chat always ends the alert.
 *
 * The alert does not change the call audio route, the audio mode or the microphone.
 */
interface IncomingCallAlertRepository {

    /**
     * Starts the alert for the incoming call in [chatId].
     *
     * Does nothing if the alert for [chatId] is active, was silenced or was ignored, so that a
     * second notification for the same call cannot start the ringtone again. If another chat is
     * alerting, the alert for [chatId] replaces it.
     *
     * @param chatId The chat that has the incoming call.
     */
    fun startAlert(chatId: Long)

    /**
     * Stops the sound and the vibration of the active alert. The chat stays silenced, so a later
     * [startAlert] for the same chat does nothing until [stopAlert] is called for it. Does nothing
     * when no alert is active.
     *
     * This function does not take a chat, because a volume key silences the ringing call without
     * regard to the screen that is open, the same as the system dialler.
     */
    fun silenceAlert()

    /**
     * Ignores the incoming call in [chatId]. Stops the alert if [chatId] is alerting, and a later
     * [startAlert] for [chatId] does nothing until [stopAlert] is called for it.
     *
     * Unlike [silenceAlert], this function applies also when [chatId] is not alerting, because the
     * user can ignore a call whose alert has not started or was replaced by another chat. An
     * ignored chat does not prevent the alert of another chat.
     *
     * @param chatId The chat whose incoming call the user ignored.
     */
    fun ignoreAlert(chatId: Long)

    /**
     * Stops the alert for [chatId] and forgets the chat, for example when the call is answered,
     * rejected, missed, answered on another device or ended. A silenced or ignored [chatId] can
     * alert again after this call.
     *
     * Does nothing when [chatId] is not the chat that is alerting, silenced or ignored, so that the
     * end of one call cannot stop the alert of another call.
     *
     * @param chatId The chat whose call stopped ringing.
     */
    fun stopAlert(chatId: Long)
}
