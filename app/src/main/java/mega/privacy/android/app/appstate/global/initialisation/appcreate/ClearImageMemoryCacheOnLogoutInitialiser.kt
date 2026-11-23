package mega.privacy.android.app.appstate.global.initialisation.appcreate

import android.content.Context
import coil3.SingletonImageLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.retry
import mega.privacy.android.domain.usecase.login.MonitorLogoutUseCase
import mega.privacy.android.navigation.contract.initialisation.AsyncAppCreateInitialiser
import timber.log.Timber
import javax.inject.Inject

/**
 * Clears the Coil memory cache on every logout.
 *
 * The memory cache keys of thumbnails and previews contain only the node id. If a decoded image of
 * the previous account stays in memory, the next account gets that image when it requests the same
 * key.
 */
internal class ClearImageMemoryCacheOnLogoutInitialiser @Inject constructor(
    @ApplicationContext private val context: Context,
    private val monitorLogoutUseCase: MonitorLogoutUseCase,
) : AsyncAppCreateInitialiser {
    override val name = "ClearImageMemoryCacheOnLogoutInitialiser"

    override suspend operator fun invoke() {
        monitorLogoutUseCase()
            .retry {
                Timber.e(it, "$name: Error monitoring logout")
                true
            }
            .collect {
                SingletonImageLoader.get(context).memoryCache?.clear()
            }
    }
}
