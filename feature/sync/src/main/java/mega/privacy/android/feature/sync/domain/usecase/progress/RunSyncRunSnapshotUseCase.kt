package mega.privacy.android.feature.sync.domain.usecase.progress

import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.qualifier.SystemTime
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkStatesUpdate
import mega.privacy.android.feature.sync.domain.repository.SyncProgressRepository
import javax.inject.Inject

/**
 * Folds every sync update into the run's progress episode and publishes each run snapshot, until
 * cancelled. The snapshot's only writer, so exactly one may run at a time. A new generation starts
 * a new episode, and an update from an older one is dropped. Each listed sync also gets its own
 * episode, so its progress does not depend on the other syncs. That episode also takes the sync's
 * completions from the transfer store.
 */
internal class RunSyncRunSnapshotUseCase @Inject constructor(
    private val syncProgressRepository: SyncProgressRepository,
    private val advanceSyncProgressEpisodeUseCase: AdvanceSyncProgressEpisodeUseCase,
    private val monitorSyncTransferStoreUseCase: MonitorSyncTransferStoreUseCase,
    private val getSyncTransferStoreProgressUseCase: GetSyncTransferStoreProgressUseCase,
    private val applySyncTransferCompletionsUseCase: ApplySyncTransferCompletionsUseCase,
    @SystemTime private val currentTimeProvider: () -> Long,
) {
    suspend operator fun invoke() {
        val fold = Fold()
        // The store and the work states are two flows, so one lock keeps every fold step and its
        // publish in order.
        val lock = Mutex()
        coroutineScope {
            val storeCollection = launch {
                runCatching {
                    monitorSyncTransferStoreUseCase().collect { store ->
                        runCatching { lock.withLock { fold.onStore(store)?.let { publish(it) } } }
                            .logAndSwallowExceptions()
                    }
                }.logAndSwallowExceptions()
            }
            syncProgressRepository.monitorSyncWorkStates().collect { update ->
                lock.withLock { fold.onWorkStates(update)?.let { publish(it) } }
            }
            storeCollection.cancel()
        }
    }

    private suspend fun publish(published: Published) =
        syncProgressRepository.publishSyncRunSnapshot(published.snapshot, published.generation)

    private class Published(val snapshot: SyncRunSnapshot, val generation: Long)

    private inner class Fold {
        private var episode = SyncProgressEpisode.Initial
        private var syncEpisodes = emptyMap<Long, SyncProgressEpisode>()
        private var readings: Map<Long, SyncTransferStoreProgress>? = null
        private var baselines = emptyMap<Long, SyncTransferStoreProgress>()
        private var snapshot: SyncRunSnapshot? = null
        private var generation = 0L

        fun onWorkStates(update: SyncWorkStatesUpdate): Published? {
            if (update.generation < generation) return null
            if (update.generation > generation) {
                episode = SyncProgressEpisode.Initial
                syncEpisodes = emptyMap()
                baselines = emptyMap()
                snapshot = null
                generation = update.generation
            }
            val (advanced, nowMillis) = advance(episode, update.syncs) ?: return null
            episode = advanced
            val nextBaselines = baselines.toMutableMap()
            syncEpisodes = update.syncs.associate { sync ->
                val stepped = advanceSync(syncEpisodes[sync.syncId], sync, nowMillis)
                val counted = if (stepped.completions.hasReading) {
                    stepped
                } else {
                    nextBaselines.remove(sync.syncId)
                    startCount(sync.syncId, stepped, nextBaselines)
                }
                sync.syncId to counted
            }
            baselines = nextBaselines.filterKeys { it in syncEpisodes }
            val next = SyncRunSnapshot(
                isSeeded = true,
                syncs = update.syncs.sortedBy { it.syncId },
                progress = episode.toProgress(),
                perSync = perSync(syncEpisodes),
            )
            snapshot = next
            return Published(next, generation)
        }

        fun onStore(store: SyncTransferStoreState): Published? {
            if (!store.isSeeded) {
                readings = null
                baselines = emptyMap()
                return null
            }
            val current = readingsOf(store) ?: return null
            readings = current
            val last = snapshot ?: return null
            val nextEpisodes = syncEpisodes.toMutableMap()
            val nextBaselines = baselines.toMutableMap()
            for ((syncId, syncEpisode) in syncEpisodes) {
                val reading = current[syncId] ?: NoReading
                val baseline = baselines[syncId]
                if (reading == baseline) continue
                val counted = applyReading(syncEpisode, reading, baseline?.completions) ?: continue
                nextEpisodes[syncId] = counted
                nextBaselines[syncId] = reading
            }
            syncEpisodes = nextEpisodes
            baselines = nextBaselines
            val updated = perSync(nextEpisodes)
            if (updated == last.perSync) return null
            val next = last.copy(perSync = updated)
            snapshot = next
            return Published(next, generation)
        }

        // A new episode counts from the reading it first sees, so completions from before it
        // began count nothing.
        private fun startCount(
            syncId: Long,
            stepped: SyncProgressEpisode,
            nextBaselines: MutableMap<Long, SyncTransferStoreProgress>,
        ): SyncProgressEpisode {
            val reading = readings?.let { it[syncId] ?: NoReading } ?: return stepped
            val counted =
                applyReading(stepped, reading, previousCompletions = null) ?: return stepped
            nextBaselines[syncId] = reading
            return counted
        }

        private fun readingsOf(
            store: SyncTransferStoreState,
        ): Map<Long, SyncTransferStoreProgress>? =
            runCatching { getSyncTransferStoreProgressUseCase(store) }
                .logAndSwallowExceptions()
                .getOrNull()

        // One failing sync must not stop the fold of the other syncs, so it keeps its episode and
        // its baseline, and the next input retries it.
        private fun applyReading(
            episode: SyncProgressEpisode,
            reading: SyncTransferStoreProgress,
            previousCompletions: Long?,
        ): SyncProgressEpisode? =
            runCatching {
                applySyncTransferCompletionsUseCase(episode, reading, previousCompletions)
            }.logAndSwallowExceptions()
                .getOrNull()

        private fun perSync(
            episodes: Map<Long, SyncProgressEpisode>,
        ): ImmutableMap<Long, SyncEpisodeProgress> =
            episodes.mapValues { it.value.toProgress() }.toImmutableMap()
    }

    // One failing update must not stop the run snapshot for the rest of the session, so a failure
    // of the clock or of the run's own episode skips the update. The clock is read once so that the
    // run and every sync use the same time.
    private fun advance(
        episode: SyncProgressEpisode,
        syncs: List<SyncWorkState>,
    ): Pair<SyncProgressEpisode, Long>? =
        runCatching {
            val nowMillis = currentTimeProvider()
            advanceSyncProgressEpisodeUseCase(episode, syncs, nowMillis) to nowMillis
        }.logAndSwallowExceptions().getOrNull()

    // One failing sync must not stop the fold of the other syncs, so it keeps its previous episode.
    private fun advanceSync(
        previous: SyncProgressEpisode?,
        sync: SyncWorkState,
        nowMillis: Long,
    ): SyncProgressEpisode {
        val before = previous ?: SyncProgressEpisode.Initial
        return runCatching { advanceSyncProgressEpisodeUseCase(before, listOf(sync), nowMillis) }
            .logAndSwallowExceptions()
            .getOrDefault(before)
    }

    private companion object {
        // A seeded store that holds nothing for a sync still counts from that point, so its first
        // completion is not lost.
        val NoReading = SyncTransferStoreProgress(completions = 0L, pendingRows = 0)
    }
}
