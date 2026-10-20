package mega.privacy.android.feature.sync.domain.usecase.progress

import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressEpisode
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreProgress
import javax.inject.Inject

/**
 * Returns the episode with the completions the transfer store reported for its sync since
 * [previousCompletions], so that files finishing while the stats are frozen still move it.
 * The caller keeps the baseline; null means the first reading, which counts nothing.
 */
internal class ApplySyncTransferCompletionsUseCase @Inject constructor() {

    operator fun invoke(
        episode: SyncProgressEpisode,
        reading: SyncTransferStoreProgress,
        previousCompletions: Long?,
    ): SyncProgressEpisode {
        val current = episode.completions
        val counted = current.counted + newCompletions(reading.completions, previousCompletions)
        val anchored = if (current.hasReading) {
            current
        } else {
            current.copy(
                processedAtSample = episode.statsProcessedItems,
                remainingAtSample = episode.pendingItems,
            )
        }
        return episode.copy(
            completions = anchored.copy(
                counted = counted,
                processed = maxOf(anchored.processed, episode.statsProcessedItems, counted),
                pendingRows = reading.pendingRows,
                hasReading = true,
            ),
        ).withFraction()
    }

    // A backward counter means the store was reset, so the new count starts from zero.
    private fun newCompletions(reading: Long, previous: Long?): Int = when {
        previous == null -> 0
        reading >= previous -> (reading - previous).toInt()
        else -> reading.toInt()
    }
}
