package mega.privacy.android.app.meeting.gateway

import mega.privacy.android.app.interfaces.OnProximitySensorListener
import mega.privacy.android.app.main.megachat.AppRTCAudioManager

/**
 * Rtc audio manager gateway
 */
interface RTCAudioManagerGateway {
    /**
     * Silences the ringtone and vibration of the incoming call, but keeps the call ringing.
     */
    fun silenceIncomingCallAlert()

    /**
     * Audio manager
     */
    val audioManager: AppRTCAudioManager?

    /**
     * Create or update audio manager
     *
     * @param isSpeakerOn
     * @param type
     */
    fun createOrUpdateAudioManager(isSpeakerOn: Boolean, type: Int)

    /**
     * Stops the ringtone and vibration of the incoming call in [chatId]. Does nothing when another
     * chat is alerting.
     *
     * @param chatId The chat whose call stopped ringing.
     */
    fun stopIncomingCallAlert(chatId: Long)

    /**
     * Remove the ongoing call AppRTCAudioManager.
     */
    fun removeRTCAudioManager()

    /**
     * Activate the proximity sensor.
     */
    fun startProximitySensor(listener: OnProximitySensorListener)

    /**
     * Deactivates the proximity sensor
     */
    fun unregisterProximitySensor()

    /**
     * Stops the outgoing call sound. The incoming call alert is stopped with
     * [stopIncomingCallAlert].
     */
    fun stopSounds()

    /**
     * Method for updating the call status of the Audio Manger.
     *
     * @param callStatus Call status.
     */
    fun updateRTCAudioMangerTypeStatus(callStatus: Int)
}