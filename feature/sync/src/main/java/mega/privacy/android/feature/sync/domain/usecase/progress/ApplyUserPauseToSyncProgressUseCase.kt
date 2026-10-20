package mega.privacy.android.feature.sync.domain.usecase.progress

import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import javax.inject.Inject

/**
 * Applies the user pause to the status and the engine state of one sync. A device condition and a user
 * pause can hold together; the user pause wins, because it is the one the user can undo.
 */
internal class ApplyUserPauseToSyncProgressUseCase @Inject constructor() {

    /**
     * Returns [status] and [engine] with a `Condition` pause cause replaced by `User` when [isPausedByUser].
     * The storage over quota cause, the app-wide transfer pause and every other value stay as they are.
     * [engine] is null until it arrives, and stays null.
     */
    operator fun invoke(
        status: SyncProgressStatus,
        engine: SyncEngineState?,
        isPausedByUser: Boolean,
    ): Result {
        if (!isPausedByUser) return Result(status = status, engine = engine)
        return Result(
            status = status.copy(phase = status.phase.withUserCause()),
            engine = engine?.copy(status = engine.status.withUserCause()),
        )
    }

    private fun SyncProgressPhase.withUserCause(): SyncProgressPhase =
        if (this is SyncProgressPhase.Paused && cause is SyncPauseCause.Condition) {
            SyncProgressPhase.Paused(SyncPauseCause.User)
        } else {
            this
        }

    private fun SyncEngineStatus.withUserCause(): SyncEngineStatus {
        val syncs = (this as? SyncEngineStatus.Paused)?.cause as? SyncEnginePauseCause.Syncs
        return if (syncs?.cause is SyncPauseCause.Condition) {
            SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User))
        } else {
            this
        }
    }

    /**
     * @property status The status; only the cause of a `Paused` phase can change
     * @property engine The engine state; only the cause of a `Paused(Syncs(...))` status can change
     */
    data class Result(val status: SyncProgressStatus, val engine: SyncEngineState?)
}
