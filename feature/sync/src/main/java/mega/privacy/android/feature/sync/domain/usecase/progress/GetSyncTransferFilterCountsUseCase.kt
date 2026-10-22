package mega.privacy.android.feature.sync.domain.usecase.progress

import kotlinx.collections.immutable.toImmutableMap
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilterCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import javax.inject.Inject

/**
 * Returns the desktop tab counters of the sync transfer store, with the search matches per
 * direction when [SyncTransferFilter.Search] is shown. With a sync id every counter is recomputed
 * from that sync's tracked rows instead.
 */
internal class GetSyncTransferFilterCountsUseCase @Inject constructor(
    private val isSyncTransferSearchMatchUseCase: IsSyncTransferSearchMatchUseCase,
) {

    operator fun invoke(
        state: SyncTransferStoreState,
        filter: SyncTransferFilter,
        syncId: Long? = null,
    ): SyncTransferFilterCounts {
        if (syncId != null) return narrowedCounts(state, filter, syncId)
        val searchMatches = searchMatches(
            state.active.values.asSequence().map { it.entry } +
                state.completed.asSequence().map { it.entry },
            filter,
        )
        val counts = state.counts
        return SyncTransferFilterCounts(
            pending = counts.pendingSyncTransfers,
            pendingUploads = counts.lifetimeUploads.pending,
            pendingDownloads = counts.lifetimeDownloads.pending,
            completed = counts.completedTransfers,
            byMediaType = counts.byMediaType,
            searchUploads = searchMatches[SyncTransferDirection.Upload] ?: 0,
            searchDownloads = searchMatches[SyncTransferDirection.Download] ?: 0,
        )
    }

    // The store's counters span every sync, so one sync's counters come from its rows alone.
    private fun narrowedCounts(
        state: SyncTransferStoreState,
        filter: SyncTransferFilter,
        syncId: Long,
    ): SyncTransferFilterCounts {
        val active = state.active.values.filter { it.entry.syncId == syncId }
        val completed = state.completed.filter { it.entry.syncId == syncId }
        val searchMatches = searchMatches(
            active.asSequence().map { it.entry } + completed.asSequence().map { it.entry },
            filter,
        )
        return SyncTransferFilterCounts(
            pending = active.size,
            pendingUploads = active.count { it.entry.direction == SyncTransferDirection.Upload },
            pendingDownloads = active.count { it.entry.direction == SyncTransferDirection.Download },
            completed = completed.size,
            byMediaType = (active.map { it.mediaType } + completed.map { it.mediaType })
                .groupingBy { it }
                .eachCount()
                .toImmutableMap(),
            searchUploads = searchMatches[SyncTransferDirection.Upload] ?: 0,
            searchDownloads = searchMatches[SyncTransferDirection.Download] ?: 0,
        )
    }

    private fun searchMatches(
        entries: Sequence<SyncTransferEntry>,
        filter: SyncTransferFilter,
    ): Map<SyncTransferDirection, Int> = if (filter is SyncTransferFilter.Search) {
        entries
            .filter { isSyncTransferSearchMatchUseCase(it, filter, anyDirection = true) }
            .groupingBy { it.direction }
            .eachCount()
    } else {
        emptyMap()
    }
}
