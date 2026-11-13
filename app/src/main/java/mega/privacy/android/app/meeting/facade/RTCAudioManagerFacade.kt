package mega.privacy.android.app.meeting.facade

import android.app.Application
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.app.main.megachat.AppRTCAudioManager
import mega.privacy.android.app.meeting.CallAudioRoutingController
import mega.privacy.android.app.meeting.gateway.RTCAudioManagerGateway
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.domain.entity.call.CallAudioScenario
import mega.privacy.android.domain.qualifier.MainDispatcher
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
    private val callAudioRoutingController: CallAudioRoutingController,
    private val silenceIncomingCallAlertUseCase: SilenceIncomingCallAlertUseCase,
    private val stopIncomingCallAlertUseCase: StopIncomingCallAlertUseCase,
    private val startCallRingbackUseCase: StartCallRingbackUseCase,
    private val stopCallRingbackUseCase: StopCallRingbackUseCase,
    @MainDispatcher private val mainDispatcher: CoroutineDispatcher,
) : RTCAudioManagerGateway {
    private var rtcAudioManager: AppRTCAudioManager? = null

    @Volatile
    private var isHandedOver = false

    /**
     * Create or update audio manager
     *
     * @param isSpeakerOn
     * @param type
     */
    override fun createOrUpdateAudioManager(isSpeakerOn: Boolean, type: Int) {
        Timber.d("Create or update audio manager, type is %s", type)
        if (isHandedOver) return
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
        rtcAudioManager = AppRTCAudioManager.create(application, type)
        if (type == Constants.AUDIO_MANAGER_CALL_OUTGOING) {
            startCallRingbackUseCase()
        }
    }

    override fun stopIncomingCallAlert(chatId: Long) {
        stopIncomingCallAlertUseCase(chatId)
    }

    /**
     * Remove the ongoing call AppRTCAudioManager.
     */
    override fun removeRTCAudioManager() {
        if (isHandedOver) return
        stopAudioManagerAndRingback()
        callAudioRoutingController.stop()
    }

    private fun stopAudioManagerAndRingback() {
        try {
            Timber.d("Removing RTC Audio Manager")
            rtcAudioManager?.stop()
            rtcAudioManager = null
        } catch (e: java.lang.Exception) {
            Timber.e(e, "Exception stopping speaker audio manager")
        }
        stopCallRingbackUseCase()
    }

    override fun silenceIncomingCallAlert() {
        silenceIncomingCallAlertUseCase()
    }

    override fun stopSounds() {
        if (isHandedOver) return
        stopCallRingbackUseCase()
    }

    override fun updateRTCAudioMangerTypeStatus(callStatus: Int) {
        if (isHandedOver) return
        stopSounds()
        rtcAudioManager?.typeAudioManager = callStatus
    }

    override suspend fun handOverToCallAudioOwner() {
        // The legacy manager is created and stopped on the main thread. The hand-over runs there
        // too, so that no creation can run between the check of isHandedOver and the stop.
        withContext(mainDispatcher) {
            if (isHandedOver) return@withContext
            isHandedOver = true
            stopAudioManagerAndRingback()
        }
        callAudioRoutingController.stopAndJoin()
    }

    override val audioManager: AppRTCAudioManager?
        get() = rtcAudioManager
}
