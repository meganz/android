package mega.privacy.android.feature.sync.ui.mapper.progress

import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferListItem
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import javax.inject.Inject

/**
 * Maps the status, the blockers and the shown pending rows to the primary banner.
 */
internal class SyncProgressBannerMapper @Inject constructor() {

    /**
     * Returns the first banner that matches, checked in this order: offline; storage over quota; transfer over
     * quota, including [isRetryingTransferOverQuota]; a device condition that paused every sync; all transfers
     * paused. Returns null until the status is seeded and the engine state is known.
     */
    operator fun invoke(
        status: SyncProgressStatus,
        blockers: SyncProgressBlockers,
        engine: SyncEngineState?,
        list: SyncTransferList?,
        rowStates: Map<Int, SyncTransferRowState>,
        isRetryingTransferOverQuota: Boolean,
    ): SyncProgressBanner? {
        if (!status.isSeeded || engine == null || engine.status == SyncEngineStatus.NotSeeded) {
            return null
        }
        val pauseCause = (status.phase as? SyncProgressPhase.Paused)?.cause
        val rows = list?.items.orEmpty().filterIsInstance<SyncTransferListItem.Active>()
        // blockers.isTransferOverQuota is not set for sync-only transfers, so the rows count too: a shown row
        // counts by its status, and a retrying row outside the window counts through isRetryingTransferOverQuota.
        return when {
            blockers.isOffline -> SyncProgressBanner.Offline
            blockers.isStorageOverQuota ||
                    pauseCause == SyncPauseCause.StorageOverQuota ||
                    rows.any {
                        rowStates.getValue(it.tag).status == SyncTransferStatus.OutOfStorageSpace &&
                                !it.row.entry.isForeignOverQuota
                    } -> SyncProgressBanner.StorageOverQuota

            blockers.isTransferOverQuota ||
                    isRetryingTransferOverQuota ||
                    rows.any {
                        rowStates.getValue(it.tag).status == SyncTransferStatus.OutOfTransferQuota
                    } -> SyncProgressBanner.TransferOverQuota

            pauseCause is SyncPauseCause.Condition -> SyncProgressBanner.Paused(pauseCause.reason)
            blockers.areTransfersPaused -> SyncProgressBanner.TransfersPaused
            else -> null
        }
    }
}
