package mega.privacy.android.data.repository.apiserver

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.preferences.ApiServerPreference
import mega.privacy.android.domain.entity.apiserver.ApiServer
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.apiserver.ApiServerRepository
import timber.log.Timber
import javax.inject.Inject

internal class ApiServerRepositoryImpl @Inject constructor(
    private val megaApiGateway: MegaApiGateway,
    private val megaApiFolderGateway: MegaApiFolderGateway,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val apiServerPreference: ApiServerPreference,
) : ApiServerRepository {

    override suspend fun setPublicKeyPinning(enable: Boolean) = withContext(ioDispatcher) {
        megaApiGateway.setPublicKeyPinning(enable)
        megaApiFolderGateway.setPublicKeyPinning(enable)
    }

    override suspend fun changeApi(apiURL: String, disablePkp: Boolean) =
        withContext(ioDispatcher) {
            megaApiGateway.changeApiUrl(apiURL, disablePkp)
            megaApiFolderGateway.changeApiUrl(apiURL, disablePkp)
        }

    override suspend fun getCurrentApi() = withContext(ioDispatcher) { apiServerPreference.get() }

    override suspend fun setNewApi(apiServer: ApiServer) = withContext(ioDispatcher) {
        apiServerPreference.set(apiServer)
    }

    override suspend fun reconnect() = withContext(ioDispatcher) {
        Timber.d("Reconnect api...")
        megaApiGateway.reconnect()
    }

    override suspend fun reconnectFolderApi() = withContext(ioDispatcher) {
        Timber.d("Reconnect folder api...")
        megaApiFolderGateway.reconnect()
    }
}
