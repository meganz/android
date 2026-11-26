package mega.privacy.android.app.appstate.global.initialisation.appcreate

import kotlinx.coroutines.CancellationException
import mega.privacy.android.domain.usecase.login.CompletePendingLogoutCleanupUseCase
import mega.privacy.android.navigation.contract.initialisation.CriticalAsyncAppCreateInitialiser
import timber.log.Timber
import javax.inject.Inject

/**
 * Finishes a logout clean-up that did not finish before the process stopped.
 *
 * Critical, and last in the critical list: the clean-up uses the SDK, so it runs after the SDK
 * is set up, and it must finish before the app-start and post-login initialisers run, so that
 * the next account does not see the data of the logged out account.
 *
 * The use case is lazy so that constructing this initialiser does not construct the SDK
 * instances, which must not exist before the native library is loaded.
 *
 * A failure is logged and not thrown, because the initialiser runner catches only `Exception`
 * and an SDK error (`MegaException`) is a `Throwable`. A thrown failure would stop the process
 * on every start. The pending clean-up stays recorded, so the next start tries again.
 */
internal class PendingLogoutCleanupInitialiser @Inject constructor(
    private val completePendingLogoutCleanupUseCase: dagger.Lazy<CompletePendingLogoutCleanupUseCase>,
) : CriticalAsyncAppCreateInitialiser {
    override val name = "PendingLogoutCleanupInitialiser"

    override suspend operator fun invoke() {
        try {
            completePendingLogoutCleanupUseCase.get()()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Timber.e(e, "Failed to complete the pending logout clean-up")
        }
    }
}
