package mega.privacy.android.domain.usecase.call

import kotlinx.coroutines.CancellationException
import mega.privacy.android.domain.entity.call.SystemCallRegistrationChange
import mega.privacy.android.domain.logging.Log
import mega.privacy.android.domain.repository.SystemCallRepository
import javax.inject.Inject

/**
 * Applies the changes of [MonitorSystemCallRegistrationUseCase] to the system call integration.
 */
class SyncSystemCallRegistrationUseCase @Inject constructor(
    private val monitorSystemCallRegistrationUseCase: MonitorSystemCallRegistrationUseCase,
    private val systemCallRepository: SystemCallRepository,
) {

    /**
     * Collects the changes until the caller cancels the coroutine. A failed change is logged and
     * does not stop the collection, because the next change must still be applied.
     */
    suspend operator fun invoke() {
        monitorSystemCallRegistrationUseCase().collect { change ->
            try {
                apply(change)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Failed to apply the system call registration change $change", e)
            }
        }
    }

    private suspend fun apply(change: SystemCallRegistrationChange) {
        val chatId = change.chatId
        when (change) {
            is SystemCallRegistrationChange.Register ->
                systemCallRepository.register(chatId, change.direction, change.isVideo)

            is SystemCallRegistrationChange.Answer ->
                systemCallRepository.answer(chatId, change.isVideo)

            is SystemCallRegistrationChange.SetActive -> systemCallRepository.setActive(chatId)
            is SystemCallRegistrationChange.SetInactive -> systemCallRepository.setInactive(chatId)
            is SystemCallRegistrationChange.Disconnect ->
                systemCallRepository.disconnect(chatId, change.reason)
        }
    }
}
