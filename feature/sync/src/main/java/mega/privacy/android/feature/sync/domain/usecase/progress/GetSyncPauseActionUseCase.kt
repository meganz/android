package mega.privacy.android.feature.sync.domain.usecase.progress

import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import javax.inject.Inject

/**
 * Returns the pause action one sync offers: [SyncPauseAction.Resume] when the sync is suspended and
 * the user paused it or an SDK error stopped it, otherwise [SyncPauseAction.Pause]. A device condition
 * pause, a storage quota stop and a stale user pause on an active sync therefore offer Pause. It does
 * not say whether the action is available, so the consumer must disable it for a sync with an error.
 */
internal class GetSyncPauseActionUseCase @Inject constructor() {

    operator fun invoke(isPausedByTheUser: Boolean, sync: SyncWorkState): SyncPauseAction =
        if (sync.runState == SyncRunState.Suspended && (isPausedByTheUser || sync.isStoppedByError)) {
            SyncPauseAction.Resume
        } else {
            SyncPauseAction.Pause
        }
}
