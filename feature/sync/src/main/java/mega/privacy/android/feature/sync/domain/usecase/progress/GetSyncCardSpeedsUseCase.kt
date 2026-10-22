package mega.privacy.android.feature.sync.domain.usecase.progress

import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import javax.inject.Inject

/** Returns the upload and download speed of every sync that has an active row. */
internal class GetSyncCardSpeedsUseCase @Inject constructor() {

    /**
     * Returns the speeds by sync id. Only ACTIVE rows with a sync id count. A sync without an
     * active row has no entry, and a direction without one is null. A row sum is capped at the
     * app-wide [appSpeeds], which also counts the other syncs, unless that speed is not known.
     */
    operator fun invoke(
        state: SyncTransferStoreState,
        appSpeeds: SyncTransferSpeeds,
    ): Map<Long, SyncTransferSpeeds> {
        val uploads = mutableMapOf<Long, Long>()
        val downloads = mutableMapOf<Long, Long>()
        state.active.values.forEach { row ->
            val syncId = row.entry.syncId ?: return@forEach
            if (row.entry.state != TransferState.STATE_ACTIVE) return@forEach
            val sums = when (row.entry.direction) {
                SyncTransferDirection.Upload -> uploads
                SyncTransferDirection.Download -> downloads
            }
            sums[syncId] = (sums[syncId] ?: 0L) + row.entry.speed
        }
        return (uploads.keys + downloads.keys).associateWith { syncId ->
            SyncTransferSpeeds(
                uploadSpeed = uploads[syncId]?.let { minOf(it, appSpeeds.uploadSpeed ?: it) },
                downloadSpeed = downloads[syncId]?.let { minOf(it, appSpeeds.downloadSpeed ?: it) },
            )
        }
    }
}
