package mega.privacy.android.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import mega.privacy.android.domain.entity.ConnectivityState

/**
 * Network repository
 *
 */
interface NetworkRepository {
    /**
     * Get current connectivity state
     *
     * @return the current connectivity state
     */
    suspend fun getCurrentConnectivityState(): ConnectivityState

    /**
     * Monitor connectivity changes
     *
     * @return a flow that emits a value anytime the connectivity state changes
     */
    fun monitorConnectivityChanges(): Flow<ConnectivityState>


    /**
     * Check whether device is connected to internet or not from cache
     *
     * @return [Boolean]
     */
    fun isConnectedToInternet(): Boolean

    /**
     * Is Metered Connection
     *
     * @return [Boolean]
     */
    suspend fun isMeteredConnection(): Boolean?

    /**
     * Is Currently on WIFI
     *
     * @return [Boolean]
     */
    suspend fun isOnWifi(): Boolean

    /**
     * Monitor chat signal presence, monitor if any signal is available
     */
    fun monitorChatSignalPresence(): Flow<Unit>

    /**
     * Broadcast chat signal presence if network signal is available
     */
    suspend fun broadcastChatSignalPresence()


    /**
     * Broadcast SSL verification failed
     */
    suspend fun broadcastSslVerificationFailed()

    /**
     * Monitor whether a secure connection to the API is unavailable.
     *
     * The value is true after an SSL verification failure. It is false again after the SDK
     * receives a verified response from the server, or after logout.
     *
     * @return a hot state flow of the current value
     */
    fun monitorSecureConnectionUnavailable(): StateFlow<Boolean>
}
