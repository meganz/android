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
import mega.privacy.android.feature.sync.domain.usecase.sync.option.IsSyncPausedByTheUserUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.MonitorShouldSyncUseCase
import mega.privacy.android.feature.sync.domain.usecase.sync.option.SetUserPausedSyncUseCase
import javax.inject.Inject

/**
 * Clears the user pause of one sync and resumes it unless a sync condition holds it back; a held
 * sync resumes when its condition clears. Returns true when the user pause was cleared. A sync
 * that is not listed, or that the user did not pause, is left untouched and the result is false.
 */
internal class ResumeSyncByUserUseCase @Inject constructor(
    private val monitorSyncRunSnapshotUseCase: MonitorSyncRunSnapshotUseCase,
    private val getFolderPairsUseCase: GetFolderPairsUseCase,
    private val isSyncPausedByTheUserUseCase: IsSyncPausedByTheUserUseCase,
    private val setUserPausedSyncUseCase: SetUserPausedSyncUseCase,
    private val resumeSyncUseCase: ResumeSyncUseCase,
    private val monitorShouldSyncUseCase: MonitorShouldSyncUseCase,
) {
    suspend operator fun invoke(syncId: Long): Boolean {
        // The mark read is cheap, so a tap that cannot act reads nothing else
        if (!isSyncPausedByTheUserUseCase(syncId)) return false
        val shouldSync = monitorShouldSyncUseCase().first()
        val sync = readSync(syncId) ?: return false
        return withContext(NonCancellable) { // leaving the caller must not leave the sync half resumed
            val isCleared = runCatching { setUserPausedSyncUseCase(syncId, paused = false) }
                .logAndSwallowExceptions()
                .isSuccess
            // A sync resumed with its mark still present would be paused for good at the next
            // condition change
            if (isCleared && shouldSync && sync.hasNoError && sync.isPaused) {
                runCatching { resumeSyncUseCase(syncId) }.logAndSwallowExceptions()
            }
            isCleared
        }
    }

    // The run snapshot comes first, because the folder pairs read takes the SDK lock for each
    // folder name, and an upload can hold that lock for seconds.
    private suspend fun readSync(syncId: Long): SyncResumeState? =
        monitorSyncRunSnapshotUseCase().first().takeIf { it.isSeeded }
            ?.syncs?.firstOrNull { it.syncId == syncId }?.let { SyncResumeState(it) }
            ?: getFolderPairsUseCase().firstOrNull { it.id == syncId }?.let { SyncResumeState(it) }
}

private class SyncResumeState(val hasNoError: Boolean, val isPaused: Boolean) {
    constructor(sync: SyncWorkState) : this(
        hasNoError = !sync.hasError,
        isPaused = sync.runState == SyncRunState.Suspended && !sync.isStorageOverQuota,
    )

    constructor(pair: FolderPair) : this(
        hasNoError = pair.syncError == null || pair.syncError == SyncError.NO_SYNC_ERROR,
        isPaused = pair.syncStatus == SyncStatus.PAUSED,
    )
}
