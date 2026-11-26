package mega.privacy.android.domain.usecase.sync

/**
 * Stops a sync of this device. The local and the remote folders are not changed.
 */
interface StopSyncUseCase {

    /**
     * @param syncId The id of the sync.
     */
    suspend operator fun invoke(syncId: Long)
}
