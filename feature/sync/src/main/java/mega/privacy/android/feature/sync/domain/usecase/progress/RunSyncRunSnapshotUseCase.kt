package mega.privacy.android.feature.sync.domain.usecase.progress

import kotlinx.collections.immutable.toImmutableMap
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.qualifier.SystemTime
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.repository.SyncProgressRepository
import javax.inject.Inject

/**
 * Folds every sync update into the run's progress episode and publishes each run snapshot, until
 * cancelled. The snapshot's only writer, so exactly one may run at a time. A new generation starts
 * a new episode, and an update from an older one is dropped. Each listed sync also gets its own
 * episode, so its progress does not depend on the other syncs.
 */
internal class RunSyncRunSnapshotUseCase @Inject constructor(
    private val syncProgressRepository: SyncProgressRepository,
    private val advanceSyncProgressEpisodeUseCase: AdvanceSyncProgressEpisodeUseCase,
    @SystemTime private val currentTimeProvider: () -> Long,
) {
    suspend operator fun invoke() {
        var episode = SyncProgressEpisode.Initial
        var syncEpisodes = emptyMap<Long, SyncProgressEpisode>()
        var generation = 0L
        syncProgressRepository.monitorSyncWorkStates().collect { update ->
            if (update.generation < generation) return@collect
            if (update.generation > generation) {
                episode = SyncProgressEpisode.Initial
                syncEpisodes = emptyMap()
                generation = update.generation
            }
            val (advanced, nowMillis) = advance(episode, update.syncs) ?: return@collect
            episode = advanced
            syncEpisodes = update.syncs.associate { sync ->
                sync.syncId to advanceSync(syncEpisodes[sync.syncId], sync, nowMillis)
            }
            val snapshot = SyncRunSnapshot(
                isSeeded = true,
                syncs = update.syncs.sortedBy { it.syncId },
                progress = episode.toProgress(),
                perSync = syncEpisodes.mapValues { it.value.toProgress() }.toImmutableMap(),
            )
            syncProgressRepository.publishSyncRunSnapshot(snapshot, generation)
        }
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
}
