package mega.privacy.android.domain.usecase.apiserver

import mega.privacy.android.domain.entity.apiserver.ApiServer
import mega.privacy.android.domain.repository.apiserver.ApiServerRepository
import javax.inject.Inject

/**
 * Update api server use case
 *
 * @property apiServerRepository [ApiServerRepository]
 * @property getCurrentApiServerUseCase [GetCurrentApiServerUseCase]
 */
class UpdateApiServerUseCase @Inject constructor(
    private val apiServerRepository: ApiServerRepository,
    private val getCurrentApiServerUseCase: GetCurrentApiServerUseCase,
) {

    /**
     * Invoke
     *
     * @param currentApi The current [ApiServer], or null to read the stored server.
     * @param newApi The [ApiServer] to switch to, or null when the app starts and applies the stored server.
     */
    suspend operator fun invoke(currentApi: ApiServer? = null, newApi: ApiServer? = null) {
        val storedApi = currentApi ?: getCurrentApiServerUseCase()

        if (storedApi == newApi || (newApi == null && storedApi == ApiServer.Production)) return

        // Pinning must depend only on targetApi, because newApi is null on a cold start.
        val targetApi = newApi ?: storedApi
        with(apiServerRepository) {
            setPublicKeyPinning(targetApi.supportsKeyPinning)
            changeApi(targetApi.url, !targetApi.supportsKeyPinning)
            setNewApi(targetApi)
        }
    }
}