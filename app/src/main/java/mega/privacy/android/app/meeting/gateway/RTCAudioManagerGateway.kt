package mega.privacy.android.app.meeting.gateway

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

    /**
     * Stops the legacy call audio and hands the call audio session and the ringback to the call
     * audio owner for the life of the process. After this call, [createOrUpdateAudioManager],
     * [removeRTCAudioManager], [stopSounds] and [updateRTCAudioMangerTypeStatus] do nothing,
     * because the call audio route has no reference count and two owners end each other's session.
     * Returns after the legacy session ended, so that the owner can start its session.
     */
    suspend fun handOverToCallAudioOwner()
}