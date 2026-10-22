package mega.privacy.android.feature.sync.domain.entity.progress

import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf

/**
 * App-wide snapshot of every sync's run, shared by every surface so they agree on one run.
 *
 * @property isSeeded False until the first successful read of the sync list
 * @property syncs Every known sync, sorted by syncId
 * @property progress The current run's progress
 * @property perSync Each listed sync's own run progress by syncId, independent of [progress]
 */
internal data class SyncRunSnapshot(
    val isSeeded: Boolean,
    val syncs: List<SyncWorkState>,
    val progress: SyncEpisodeProgress,
    val perSync: ImmutableMap<Long, SyncEpisodeProgress> = persistentMapOf(),
) {
    /**
     * True while not seeded, or while any sync has work, except a running sync that has an error,
     * because the SDK skips such a sync, so its stats are not transfer work.
     */
    val hasTransferWork: Boolean
        get() = !isSeeded || syncs.any { sync ->
            sync.hasWork && !(sync.runState == SyncRunState.Running && sync.hasError)
        }

    /**
     * Returns this snapshot as one sync sees it: that sync only, its own progress from [perSync],
     * none when it has no entry, and the same [isSeeded]. A sync that is not listed leaves no syncs,
     * so a seeded snapshot then reads as NoSyncs.
     */
    fun narrowedTo(syncId: Long): SyncRunSnapshot {
        val own = perSync[syncId]
        return copy(
            syncs = syncs.filter { it.syncId == syncId },
            progress = own ?: SyncEpisodeProgress.None,
            perSync = if (own == null) persistentMapOf() else persistentMapOf(syncId to own),
        )
    }

    companion object {
        val NotSeeded = SyncRunSnapshot(
            isSeeded = false,
            syncs = emptyList(),
            progress = SyncEpisodeProgress.None,
        )
    }
}
