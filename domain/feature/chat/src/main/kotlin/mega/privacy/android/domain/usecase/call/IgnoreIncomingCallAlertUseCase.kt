package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.repository.IncomingCallAlertRepository
import javax.inject.Inject

/**
 * Keeps an incoming call quiet until it ends, because the user ignored it.
 */
class IgnoreIncomingCallAlertUseCase @Inject constructor(
    private val incomingCallAlertRepository: IncomingCallAlertRepository,
) {

    /**
     * Stops the alert for [chatId] if it is active, and prevents a new alert for [chatId] until the
     * alert is stopped with [StopIncomingCallAlertUseCase].
     *
     * @param chatId The chat whose incoming call the user ignored.
     */
    operator fun invoke(chatId: Long) = incomingCallAlertRepository.ignoreAlert(chatId)
}
