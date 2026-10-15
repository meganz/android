package mega.privacy.android.domain.usecase.login

import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * Clears the restore credential and deletes the restore material, so that a later device restore
 * cannot sign the user back in.
 *
 * Both steps are always attempted, because the credential and the material are kept in different
 * platform stores. If one step fails and stops the other, the data that remains can still restore
 * the session on a new device.
 *
 * @throws CancellationException immediately, without the second step, if the coroutine is cancelled.
 * @throws Exception the first failure after both steps are attempted. A failure of the second step
 * is added to it as a suppressed exception.
 */
class ClearRestoreDataUseCase @Inject constructor(
    private val clearRestoreCredentialUseCase: ClearRestoreCredentialUseCase,
    private val deleteRestoreMaterialUseCase: DeleteRestoreMaterialUseCase,
) {

    /**
     * Invoke.
     */
    suspend operator fun invoke() {
        val credentialFailure = attempt { clearRestoreCredentialUseCase() }
        val materialFailure = attempt { deleteRestoreMaterialUseCase() }

        val failure = credentialFailure ?: materialFailure ?: return
        if (credentialFailure != null && materialFailure != null) {
            credentialFailure.addSuppressed(materialFailure)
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
