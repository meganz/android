package mega.privacy.android.domain.repository.security

import kotlinx.coroutines.flow.Flow

/**
 * Repository for the user's choice to allow sign-in restore on a new device.
 *
 * The choice is kept on this device only. It is false until the user opts in, because the
 * restore credential and the restore material let a new device sign in to the account without
 * the password.
 */
interface RestoreOptInRepository {

    /**
     * Monitors whether the user allows sign-in restore on a new device.
     *
     * @return the current value and later changes. The value is false if the user never opted in.
     */
    fun monitorRestoreOptIn(): Flow<Boolean>

    /**
     * Sets whether the user allows sign-in restore on a new device.
     *
     * @param enabled true if the user opts in
     */
    suspend fun setRestoreOptIn(enabled: Boolean)
}
