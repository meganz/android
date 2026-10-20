package mega.privacy.android.feature.sync.domain.entity.progress

/**
 * The episode status every sync progress surface shares.
 *
 * @property isSeeded False until the sync list has been read; check it before [phase]
 * @property phase The current phase
 * @property progress The current run's progress
 */
internal data class SyncProgressStatus(
    val isSeeded: Boolean,
    val phase: SyncProgressPhase,
    val progress: SyncEpisodeProgress,
) {
    /**
     * Files still to do: the interrupted items while paused, else the remaining items. It is 0 in the
     * Transferring phase when every file has finished but the stats still report pending files.
     */
    val filesLeft: Int
        get() = if (phase is SyncProgressPhase.Paused) {
            progress.interruptedItems
        } else {
            progress.remainingItems
        }
}
