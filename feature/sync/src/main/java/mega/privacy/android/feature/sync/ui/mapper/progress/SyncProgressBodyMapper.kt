package mega.privacy.android.feature.sync.ui.mapper.progress

import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferListItem
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import javax.inject.Inject

/**
 * Maps the status and a pending projection to the body of a pending tab.
 */
internal class SyncProgressBodyMapper @Inject constructor(
    private val activeMapper: SyncActiveTransferUiModelMapper,
) {

    /**
     * Returns the first body that matches: Loading until the status, the store and the root node are known;
     * NoSyncs; rows with the footer. Without rows: Paused or Busy from the engine state, then Preparing while
     * files remain, Completed or Up to date from the status phase. [rowStates] and [bands] are keyed by tag
     * and hold one entry for every active item of [list]. The direction tabs pass false for
     * [showMoreWaiting], because the episode count covers both directions.
     */
    operator fun invoke(
        status: SyncProgressStatus,
        list: SyncTransferList?,
        blockers: SyncProgressBlockers,
        isRootNodeReady: Boolean,
        rowStates: Map<Int, SyncTransferRowState>,
        bands: Map<Int, Int>,
        isRetryingTransferOverQuota: Boolean,
        engine: SyncEngineState? = null,
        showMoreWaiting: Boolean = true,
    ): SyncProgressBody {
        if (!status.isSeeded || list == null || !list.isSeeded || !isRootNodeReady) {
            return SyncProgressBody.Loading
        }
        if (status.phase == SyncProgressPhase.NoSyncs) return SyncProgressBody.NoSyncs
        val rows = list.items.filterIsInstance<SyncTransferListItem.Active>()
        if (rows.isNotEmpty()) {
            return transfersBody(status, rows, blockers, rowStates, bands, isRetryingTransferOverQuota, showMoreWaiting)
        }
        val engineState = engine ?: return SyncProgressBody.Loading
        val pauseCause = when (val engineStatus = engineState.status) {
            SyncEngineStatus.NotSeeded -> return SyncProgressBody.Loading
            is SyncEngineStatus.Paused -> engineStatus.cause
            // Offline and IssuesFound rank above the pause in desktop's status order, so they carry no pause
            // cause; the cause is read from status.phase.
            SyncEngineStatus.Offline, is SyncEngineStatus.IssuesFound ->
                (status.phase as? SyncProgressPhase.Paused)?.let { SyncEnginePauseCause.Syncs(it.cause) }

            SyncEngineStatus.NoSyncs, is SyncEngineStatus.Busy, is SyncEngineStatus.UpToDate -> null
        }
        val work = engineState.busyWork
        return when {
            pauseCause != null -> SyncProgressBody.Paused(cause = pauseCause, filesLeft = status.filesLeft)
            work != null -> SyncProgressBody.Busy(work)
            // The fold can finish every file while the stats still report pending files, and Preparing
            // would then show 0 files.
            status.phase == SyncProgressPhase.Transferring && status.filesLeft > 0 ->
                SyncProgressBody.Preparing(filesLeft = status.filesLeft)

            status.phase == SyncProgressPhase.Completed -> SyncProgressBody.Completed
            else -> SyncProgressBody.UpToDate(isAccountFull = blockers.isStorageOverQuota)
        }
    }

    private fun transfersBody(
        status: SyncProgressStatus,
        rows: List<SyncTransferListItem.Active>,
        blockers: SyncProgressBlockers,
        rowStates: Map<Int, SyncTransferRowState>,
        bands: Map<Int, Int>,
        isRetryingTransferOverQuota: Boolean,
        showMoreWaiting: Boolean,
    ): SyncProgressBody.Transfers {
        val items = rows.map {
            SyncActiveListItem.Row(
                activeMapper(
                    it,
                    rowStates.getValue(it.tag),
                    blockers,
                    bands.getValue(it.tag),
                    isRetryingTransferOverQuota,
                )
            )
        }
        // The episode count also covers the rows beyond the window and the work that has no
        // row. The stats still count a file whose transfer has finished until its commit, and
        // that file has no row, so the finishing files are not waiting.
        val moreWaiting = if (showMoreWaiting) {
            (status.progress.remainingItems - status.progress.finishingItems - rows.size).coerceAtLeast(0)
        } else {
            0
        }
        val withFooter = if (moreWaiting > 0) items + SyncActiveListItem.MoreWaiting(moreWaiting) else items
        return SyncProgressBody.Transfers(items = withFooter.toImmutableList())
    }
}
