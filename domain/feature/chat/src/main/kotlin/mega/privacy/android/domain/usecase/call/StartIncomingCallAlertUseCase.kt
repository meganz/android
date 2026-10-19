package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.repository.IncomingCallAlertRepository
import javax.inject.Inject

/**
 * Starts the ringtone and vibration for an incoming call.
 */
class StartIncomingCallAlertUseCase @Inject constructor(
    private val incomingCallAlertRepository: IncomingCallAlertRepository,
) {

    /**
     * Starts the alert for the incoming call in [chatId]. Does nothing if the alert for [chatId] is
     * active, was silenced or was ignored.
     *
     * @param chatId The chat that has the incoming call.
     */
    operator fun invoke(chatId: Long) = incomingCallAlertRepository.startAlert(chatId)
}
