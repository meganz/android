package mega.privacy.android.feature.sync.ui.mapper.progress

import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBlockReason
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressIndicator
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressToolbarActionUiState
import javax.inject.Inject
import kotlin.math.floor

internal class SyncProgressToolbarActionUiStateMapper @Inject constructor() {

    /**
     * Maps the episode status, the blockers, the engine state and `isRetryingTransferOverQuota` to
     * the top-bar action. The first matching rule wins, in the order of the desktop tray.
     */
    operator fun invoke(
        status: SyncProgressStatus,
        blockers: SyncProgressBlockers,
        engine: SyncEngineState,
        isRetryingTransferOverQuota: Boolean,
    ): SyncProgressToolbarActionUiState {
        if (
            !status.isSeeded ||
            engine.status == SyncEngineStatus.NotSeeded ||
            status.phase == SyncProgressPhase.NoSyncs
        ) {
            return SyncProgressToolbarActionUiState.Hidden
        }
        val percent = status.progress.fraction?.toDisplayPercent()
        val hasWork = engine.busyWork != null ||
                status.phase.isTransferring() ||
                status.progress.interruptedItems > 0
        val indicator = when {
            status.phase == SyncProgressPhase.Completed -> SyncProgressIndicator.Completed
            hasWork && blockers.isOffline -> SyncProgressIndicator.Blocked(SyncProgressBlockReason.Offline, percent)
            hasWork && (blockers.isStorageOverQuota || blockers.isTransferOverQuota || isRetryingTransferOverQuota) ->
                SyncProgressIndicator.Blocked(SyncProgressBlockReason.OverQuota, percent)

            engine.disabledSyncCount > 0 || engine.issueCount > 0 ->
                SyncProgressIndicator.Blocked(SyncProgressBlockReason.Issues, percent)

            else -> when (val engineStatus = engine.status) {
                is SyncEngineStatus.Paused -> if (hasWork) engineStatus.cause.toIndicator(percent) else null
                SyncEngineStatus.NotSeeded, SyncEngineStatus.NoSyncs -> null
                SyncEngineStatus.Offline, is SyncEngineStatus.IssuesFound,
                is SyncEngineStatus.Busy, is SyncEngineStatus.UpToDate ->
                    // Checking keeps the ring because the engine status is UpToDate while the episode
                    // waits for its idle debounce to end. Without this, the ring would disappear and
                    // then come back before Completed.
                    if (
                        engine.busyWork != null ||
                        status.phase.isTransferring() ||
                        status.phase == SyncProgressPhase.Checking
                    ) {
                        progressIndicator(percent)
                    } else {
                        null
                    }
            }
        }
        return indicator?.let { SyncProgressToolbarActionUiState.Visible(it) }
            ?: SyncProgressToolbarActionUiState.Hidden
    }

    private fun SyncEnginePauseCause.toIndicator(percent: Int?): SyncProgressIndicator = when (this) {
        SyncEnginePauseCause.TransfersPaused -> SyncProgressIndicator.Blocked(SyncProgressBlockReason.Paused, percent)
        is SyncEnginePauseCause.Syncs -> when (cause) {
            // Pause all sets the cause to `User`. Show it as Paused while files are interrupted,
            // because the desktop tray also shows a paused state then.
            is SyncPauseCause.Condition, SyncPauseCause.User ->
                SyncProgressIndicator.Blocked(SyncProgressBlockReason.Paused, percent)

            SyncPauseCause.StorageOverQuota -> SyncProgressIndicator.Blocked(SyncProgressBlockReason.OverQuota, percent)
        }
    }

    private fun SyncProgressPhase.isTransferring(): Boolean = when (this) {
        SyncProgressPhase.Transferring -> true
        SyncProgressPhase.NoSyncs, SyncProgressPhase.Checking, is SyncProgressPhase.Paused,
        is SyncProgressPhase.Error, SyncProgressPhase.Completed, SyncProgressPhase.UpToDate -> false
    }

    private fun progressIndicator(percent: Int?): SyncProgressIndicator =
        percent?.let { SyncProgressIndicator.InProgress(it) } ?: SyncProgressIndicator.Indeterminate

    // Floor and cap at 99 because only Completed may show 100 %.
    // `Progress.intValue` would round 0.995 up to 100.
    private fun Float.toDisplayPercent(): Int = floor(this * 100).toInt().coerceIn(0, 99)
}
