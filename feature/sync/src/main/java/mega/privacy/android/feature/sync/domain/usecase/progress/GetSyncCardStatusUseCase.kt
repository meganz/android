package mega.privacy.android.feature.sync.domain.usecase.progress

import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCardStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEpisodeProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunSnapshot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import javax.inject.Inject

/**
 * Returns the status of one sync card and when to ask again. Scanning and Updating come from
 * [GetSyncProgressPhaseUseCase] for the one sync, so the card agrees with the status line.
 */
internal class GetSyncCardStatusUseCase @Inject constructor(
    private val getSyncProgressPhaseUseCase: GetSyncProgressPhaseUseCase,
) {

    /**
     * Returns the card status of [sync] and when a Scanning status must be asked again.
     * [progress] is the sync's own episode progress, [issueCount] counts the stalled issues of
     * this sync, [isUserPaused] is true for a sync in the user-paused ids, and [pauseReason] is
     * the device condition blocking the syncs, if any.
     */
    operator fun invoke(
        sync: SyncWorkState,
        progress: SyncEpisodeProgress,
        issueCount: Int,
        isUserPaused: Boolean,
        pauseReason: SyncPauseReason?,
        nowMillis: Long,
    ): Result {
        val isSuspended = sync.runState == SyncRunState.Suspended
        val phase = getSyncProgressPhaseUseCase(
            SyncRunSnapshot(isSeeded = true, syncs = listOf(sync), progress = progress),
            pauseReason,
            nowMillis,
        )
        val status = when {
            issueCount > 0 -> SyncCardStatus.CantSync(issueCount)
            // The SDK also sets hasError for the storage quota error, so it must come before Error.
            isSuspended && sync.isStorageOverQuota ->
                SyncCardStatus.Paused(SyncPauseCause.StorageOverQuota)

            sync.hasError -> SyncCardStatus.Error
            isSuspended -> SyncCardStatus.Paused(pauseCause(isUserPaused, pauseReason))
            sync.runState == SyncRunState.Disabled -> SyncCardStatus.Disabled
            phase.phase == SyncProgressPhase.Checking -> SyncCardStatus.Scanning
            phase.phase == SyncProgressPhase.Transferring -> SyncCardStatus.Updating
            else -> SyncCardStatus.UpToDate
        }
        return Result(
            status = status,
            reevaluateAtMillis = phase.reevaluateAtMillis
                .takeIf { status == SyncCardStatus.Scanning },
        )
    }

    // The pause reason describes the current conditions, not why the sync stopped, so a pause
    // with no condition is the user's. A user mark outranks a condition.
    private fun pauseCause(isUserPaused: Boolean, reason: SyncPauseReason?): SyncPauseCause =
        when {
            isUserPaused -> SyncPauseCause.User
            reason != null -> SyncPauseCause.Condition(reason)
            else -> SyncPauseCause.User
        }

    /**
     * @property status The status of the card
     * @property reevaluateAtMillis When the Scanning status of a sync without stats ends, or null
     */
    data class Result(val status: SyncCardStatus, val reevaluateAtMillis: Long?)
}
