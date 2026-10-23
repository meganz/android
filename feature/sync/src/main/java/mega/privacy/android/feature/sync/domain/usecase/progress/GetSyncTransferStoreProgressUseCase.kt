package mega.privacy.android.feature.sync.domain.usecase.progress

import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import javax.inject.Inject

/**
 * Returns, for each sync, what the transfer store holds for it: the transfers it finished in this
 * store generation and the active rows it tracks for it. Rows without a sync and transfers parked
 * in overflow are not counted, so the rows are a lower bound of the pending files.
 */
internal class GetSyncTransferStoreProgressUseCase @Inject constructor() {

    operator fun invoke(state: SyncTransferStoreState): Map<Long, SyncTransferStoreProgress> {
        val pendingRows = HashMap<Long, Int>()
        for (row in state.active.values) {
            val syncId = row.entry.syncId ?: continue
            pendingRows[syncId] = (pendingRows[syncId] ?: 0) + 1
        }
        return (pendingRows.keys + state.completions.keys).associateWith { syncId ->
            SyncTransferStoreProgress(
                completions = state.completions[syncId] ?: 0L,
                pendingRows = pendingRows[syncId] ?: 0,
            )
        }
    }
}
