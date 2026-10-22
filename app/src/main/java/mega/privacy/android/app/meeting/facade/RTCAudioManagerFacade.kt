package mega.privacy.android.app.meeting.facade

import android.app.Application
import dagger.Lazy
import mega.privacy.android.app.interfaces.OnProximitySensorListener
import mega.privacy.android.app.main.megachat.AppRTCAudioManager
import mega.privacy.android.app.meeting.CallAudioRoutingController
import mega.privacy.android.app.meeting.RtcAudioManagerController
import mega.privacy.android.app.meeting.gateway.RTCAudioManagerGateway
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.entity.call.CallAudioScenario
import mega.privacy.android.domain.usecase.call.SilenceIncomingCallAlertUseCase
import mega.privacy.android.domain.usecase.call.StartCallRingbackUseCase
import mega.privacy.android.domain.usecase.call.StopCallRingbackUseCase
import mega.privacy.android.domain.usecase.call.StopIncomingCallAlertUseCase
import timber.log.Timber
import javax.inject.Inject

/**
 * Rtc audio manager facade
 * implementation of [RTCAudioManagerGateway]
 *
 * @property application
 */
class RTCAudioManagerFacade @Inject constructor(
    private val application: Application,
    private val rtcAudioManagerController: Lazy<RtcAudioManagerController>,
    private val callAudioRoutingController: CallAudioRoutingController,
    private val silenceIncomingCallAlertUseCase: SilenceIncomingCallAlertUseCase,
    private val stopIncomingCallAlertUseCase: StopIncomingCallAlertUseCase,
    private val startCallRingbackUseCase: StartCallRingbackUseCase,
    private val stopCallRingbackUseCase: StopCallRingbackUseCase,
) : RTCAudioManagerGateway {
    private var rtcAudioManager: AppRTCAudioManager? = null

    /**
     * Create or update audio manager
     *
     * @param isSpeakerOn
     * @param type
     */
    override fun createOrUpdateAudioManager(isSpeakerOn: Boolean, type: Int) {
        Timber.d("Create or update audio manager, type is %s", type)
        rtcAudioManager?.apply {
            typeAudioManager = type
            return
        }
        Timber.d("Creating RTC Audio Manager (%d mode)", type)
        callAudioRoutingController.start(
            when {
                type == Constants.AUDIO_MANAGER_CREATING_JOINING_MEETING -> CallAudioScenario.MeetingOnboarding
                isSpeakerOn -> CallAudioScenario.VideoCall
                else -> CallAudioScenario.AudioCall
            }
        )
        rtcAudioManager = AppRTCAudioManager.create(
            application,
            type,
            ::onProximityChanged,
        )
        if (type == Constants.AUDIO_MANAGER_CALL_OUTGOING) {
            startCallRingbackUseCase()
        }
        if (type != Constants.AUDIO_MANAGER_CREATING_JOINING_MEETING && type != Constants.AUDIO_MANAGER_PLAY_VOICE_CLIP) {
            rtcAudioManagerController.get().startProximitySensor()
        }
    }

    override fun stopIncomingCallAlert(chatId: Long) {
        stopIncomingCallAlertUseCase(chatId)
    }

    /**
     * Remove the ongoing call AppRTCAudioManager.
     */
    override fun removeRTCAudioManager() {
        try {
            Timber.d("Removing RTC Audio Manager")
            rtcAudioManager?.stop()
            rtcAudioManager = null
        } catch (e: java.lang.Exception) {
            Timber.e(e, "Exception stopping speaker audio manager")
        }
        stopCallRingbackUseCase()
        callAudioRoutingController.stop()
    }

    private fun onProximityChanged(isNear: Boolean) {
        val type = rtcAudioManager?.typeAudioManager ?: return
        callAudioRoutingController.onProximityChanged(
            isNear = isNear,
            restoreSpeakerWhenFar = type != Constants.AUDIO_MANAGER_PLAY_VOICE_CLIP,
        )
    }

    /**
     * Activate the proximity sensor.
     */
    override fun startProximitySensor(listener: OnProximitySensorListener) {
        rtcAudioManager?.apply {
            if (startProximitySensor()) {
                proximitySensorListener = listener
            }
        }
    }

    override fun unregisterProximitySensor() {
        rtcAudioManager?.unregisterProximitySensor()
    }

    override fun silenceIncomingCallAlert() {
        silenceIncomingCallAlertUseCase()
    }

    override fun stopSounds() {
        stopCallRingbackUseCase()
    }

    override fun updateRTCAudioMangerTypeStatus(callStatus: Int) {
        stopSounds()
        rtcAudioManager?.typeAudioManager = callStatus
    }

    override val audioManager: AppRTCAudioManager?
        get() = rtcAudioManager
}