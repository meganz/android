package mega.privacy.android.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import mega.privacy.android.domain.entity.ConnectivityState
import mega.privacy.android.domain.entity.SecureConnectionState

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
     * Monitor the state of the secure connection to the API.
     *
     * An SSL verification failure changes [SecureConnectionState.Verified] to
     * [SecureConnectionState.FailedUnacknowledged]. A failure while the state is already failed
     * does not change the state. [acknowledgeSecureConnectionFailure] changes
     * [SecureConnectionState.FailedUnacknowledged] to [SecureConnectionState.FailedAcknowledged].
     * A verified response from the server, or logout, changes any state to
     * [SecureConnectionState.Verified].
     *
     * @return a hot state flow of the current state
     */
    fun monitorSecureConnectionState(): StateFlow<SecureConnectionState>

    /**
     * Acknowledge the current secure connection failure.
     *
     * This has no effect when the state is not [SecureConnectionState.FailedUnacknowledged].
     */
    suspend fun acknowledgeSecureConnectionFailure()
}
