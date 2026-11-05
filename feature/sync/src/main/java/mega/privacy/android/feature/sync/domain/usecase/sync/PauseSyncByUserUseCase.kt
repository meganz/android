package mega.privacy.android.feature.sync.domain.usecase.sync

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRunState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.usecase.progress.MonitorSyncRunSnapshotUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.SetUserPausedSyncUseCase
import javax.inject.Inject

/**
 * Marks one sync as paused by the user and suspends it when it is active, so the condition monitor
 * and the storage resume leave it paused. Returns true when at least one write succeeded. A sync
 * that is not listed, or that has an SDK error, is left untouched and the result is false.
 */
internal class PauseSyncByUserUseCase @Inject constructor(
    private val monitorSyncRunSnapshotUseCase: MonitorSyncRunSnapshotUseCase,
    private val getFolderPairsUseCase: GetFolderPairsUseCase,
    private val setUserPausedSyncUseCase: SetUserPausedSyncUseCase,
    private val pauseSyncUseCase: PauseSyncUseCase,
) {
    suspend operator fun invoke(syncId: Long): Boolean {
        val sync = readSync(syncId)
        if (sync == null || !sync.hasNoError) return false
        return withContext(NonCancellable) { // leaving the caller must not leave the sync half paused
            // The mark comes first, so the condition monitor never sees the suspended sync without it
            val isMarked = runCatching { setUserPausedSyncUseCase(syncId, paused = true) }
                .logAndSwallowExceptions()
                .isSuccess
            val isPaused = sync.isActive &&
                    runCatching { pauseSyncUseCase(syncId) }.logAndSwallowExceptions().isSuccess
            isMarked || isPaused
        }
    }

    // The run snapshot comes first, because the folder pairs read takes the SDK lock for each
    // folder name, and an upload can hold that lock for seconds.
    private suspend fun readSync(syncId: Long): SyncPauseState? =
        monitorSyncRunSnapshotUseCase().first().takeIf { it.isSeeded }
            ?.syncs?.firstOrNull { it.syncId == syncId }?.let { SyncPauseState(it) }
            ?: getFolderPairsUseCase().firstOrNull { it.id == syncId }?.let { SyncPauseState(it) }
}

private class SyncPauseState(val hasNoError: Boolean, val isActive: Boolean) {
    constructor(sync: SyncWorkState) : this(
        hasNoError = !sync.hasError,
        isActive = sync.runState == SyncRunState.Pending ||
                sync.runState == SyncRunState.Loading ||
                sync.runState == SyncRunState.Running,
    )

    constructor(pair: FolderPair) : this(
        hasNoError = pair.syncError == null || pair.syncError == SyncError.NO_SYNC_ERROR,
        isActive = pair.syncStatus == SyncStatus.SYNCING || pair.syncStatus == SyncStatus.SYNCED,
    )
}
