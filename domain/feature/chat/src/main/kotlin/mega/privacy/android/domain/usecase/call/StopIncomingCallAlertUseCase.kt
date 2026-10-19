package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.repository.IncomingCallAlertRepository
import javax.inject.Inject

/**
 * Stops the ringtone and vibration of an incoming call because the call stopped ringing.
 */
class StopIncomingCallAlertUseCase @Inject constructor(
    private val incomingCallAlertRepository: IncomingCallAlertRepository,
) {

    /**
     * Stops the alert for [chatId] and forgets the chat, so a silenced or ignored [chatId] can alert
     * again. Does nothing when [chatId] is not the chat that is alerting, silenced or ignored.
     *
     * @param chatId The chat whose call stopped ringing.
     */
    operator fun invoke(chatId: Long) = incomingCallAlertRepository.stopAlert(chatId)
}
