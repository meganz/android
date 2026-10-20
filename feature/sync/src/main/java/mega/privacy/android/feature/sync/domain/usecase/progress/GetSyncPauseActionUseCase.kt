package mega.privacy.android.feature.sync.domain.usecase.progress

import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import javax.inject.Inject

/**
 * Returns the pause action one sync offers: [SyncPauseAction.Resume] only when the user paused the
 * sync and it is suspended, otherwise [SyncPauseAction.Pause]. A device condition pause and a
 * stale user pause on an active sync therefore offer Pause. It does not say whether the action
 * is available, so the consumer must disable it for a sync with an error.
 */
internal class GetSyncPauseActionUseCase @Inject constructor() {

    operator fun invoke(isPausedByTheUser: Boolean, runState: SyncRunState): SyncPauseAction =
        if (isPausedByTheUser && runState == SyncRunState.Suspended) {
            SyncPauseAction.Resume
        } else {
            SyncPauseAction.Pause
        }
}
