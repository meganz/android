package mega.privacy.android.feature.sync.domain.usecase.sync

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.feature.sync.domain.entity.FolderPair
import mega.privacy.android.feature.sync.domain.entity.SyncStatus
import mega.privacy.android.feature.sync.domain.usecase.sync.option.SetUserPausedSyncUseCase
import javax.inject.Inject

/**
 * Marks one sync as paused by the user and suspends it when it is active, so the condition monitor
 * and the storage resume leave it paused. Returns true when at least one write succeeded. A sync
 * that is not listed, or that has an SDK error, is left untouched and the result is false.
 */
internal class PauseSyncByUserUseCase @Inject constructor(
    private val getFolderPairsUseCase: GetFolderPairsUseCase,
    private val setUserPausedSyncUseCase: SetUserPausedSyncUseCase,
    private val pauseSyncUseCase: PauseSyncUseCase,
) {
    suspend operator fun invoke(syncId: Long): Boolean {
        val sync = getFolderPairsUseCase().firstOrNull { it.id == syncId }
        if (sync == null || !sync.hasNoError()) return false
        return withContext(NonCancellable) { // leaving the caller must not leave the sync half paused
            // The mark comes first, so the condition monitor never sees the suspended sync without it
            val isMarked = runCatching { setUserPausedSyncUseCase(syncId, paused = true) }
                .logAndSwallowExceptions()
                .isSuccess
            val isPaused = sync.isActive() &&
                    runCatching { pauseSyncUseCase(syncId) }.logAndSwallowExceptions().isSuccess
            isMarked || isPaused
        }
    }
}

private fun FolderPair.hasNoError() = syncError == null || syncError == SyncError.NO_SYNC_ERROR

private fun FolderPair.isActive() =
    syncStatus == SyncStatus.SYNCING || syncStatus == SyncStatus.SYNCED
