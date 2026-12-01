package mega.privacy.android.data.preferences

import kotlinx.coroutines.flow.first
import mega.privacy.android.data.gateway.preferences.AppPreferencesGateway
import mega.privacy.android.data.mapper.apiserver.ApiServerMapper
import mega.privacy.android.domain.entity.apiserver.ApiServer
import javax.inject.Inject

/**
 * The API server that the user selected. The default is [ApiServer.Production].
 */
internal class ApiServerPreference @Inject constructor(
    private val appPreferencesGateway: AppPreferencesGateway,
    private val apiServerMapper: ApiServerMapper,
) {

    /**
     * Get the selected API server.
     */
    suspend fun get(): ApiServer = apiServerMapper(
        appPreferencesGateway.monitorInt(API_SERVER, ApiServer.Production.value).first()
    )

    /**
     * Store [apiServer] as the selected API server.
     */
    suspend fun set(apiServer: ApiServer) {
        appPreferencesGateway.putInt(API_SERVER, apiServer.value)
    }
}
