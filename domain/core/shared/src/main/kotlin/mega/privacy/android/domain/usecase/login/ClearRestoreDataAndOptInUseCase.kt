package mega.privacy.android.domain.usecase.login

import kotlinx.coroutines.CancellationException
import mega.privacy.android.domain.repository.security.RestoreOptInRepository
import javax.inject.Inject

/**
 * Clears the restore data and sets the restore opt-in to false, so that the next account that
 * signs in on this device must opt in again.
 *
 * Both steps are always attempted, because a failure to clear the restore data must not keep the
 * opt-in of the previous account.
 *
 * @throws CancellationException immediately, without the second step, if the coroutine is cancelled.
 * @throws Exception the first failure after both steps are attempted. A failure of the second step
 * is added to it as a suppressed exception.
 */
class ClearRestoreDataAndOptInUseCase @Inject constructor(
    private val clearRestoreDataUseCase: ClearRestoreDataUseCase,
    private val restoreOptInRepository: RestoreOptInRepository,
) {

    /**
     * Invoke.
     */
    suspend operator fun invoke() {
        val dataFailure = attempt { clearRestoreDataUseCase() }
        val optInFailure = attempt { restoreOptInRepository.setRestoreOptIn(false) }

        val failure = dataFailure ?: optInFailure ?: return
        if (dataFailure != null && optInFailure != null) {
            dataFailure.addSuppressed(optInFailure)
        }
        throw failure
    }

    private suspend fun attempt(step: suspend () -> Unit): Exception? =
        try {
            step()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e
        }
}
