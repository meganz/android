package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.repository.IncomingCallAlertRepository
import javax.inject.Inject

/**
 * Silences the ringtone and vibration of an incoming call, but keeps the call ringing.
 */
class SilenceIncomingCallAlertUseCase @Inject constructor(
    private val incomingCallAlertRepository: IncomingCallAlertRepository,
) {

    /**
     * Silences the active alert. The alert stays silent for the same chat until it is stopped.
     * Does nothing when no alert is active.
     */
    operator fun invoke() = incomingCallAlertRepository.silenceAlert()
}
