package mega.privacy.android.feature.sync.domain.usecase.progress

import kotlinx.coroutines.flow.first
import mega.privacy.android.feature.sync.domain.repository.SyncTransferStoreRepository
import javax.inject.Inject

/** Clears the completed sync transfers of one sync. */
internal class ClearSyncCompletedTransfersOfSyncUseCase @Inject constructor(
    private val syncTransferStoreRepository: SyncTransferStoreRepository,
) {

    /**
     * Clears every completed row whose `entry.syncId` is [syncId], in one `clearCompleted` call, and
     * calls nothing when there is none. Rows of other syncs and rows with no sync stay.
     */
    suspend operator fun invoke(syncId: Long) {
        val tags = syncTransferStoreRepository.monitorSyncTransferStore().first().completed
            .filter { it.entry.syncId == syncId }
            .mapTo(mutableSetOf()) { it.entry.tag }
        if (tags.isNotEmpty()) syncTransferStoreRepository.clearCompleted(tags)
    }
}
