package mega.privacy.android.data.gateway.preferences

/**
 * Device-level record of a logout clean-up that did not finish.
 */
interface LogoutCleanupPreferencesGateway {

    /**
     * Records whether the local data of a logged out account must still be cleared. The value
     * is written to disk before this function returns.
     *
     * @param pending True when the clean-up must still run.
     */
    suspend fun setLogoutCleanupPending(pending: Boolean)

    /**
     * Checks whether the local data of a logged out account must still be cleared.
     *
     * @return True when a logout clean-up did not finish.
     */
    suspend fun isLogoutCleanupPending(): Boolean
}
