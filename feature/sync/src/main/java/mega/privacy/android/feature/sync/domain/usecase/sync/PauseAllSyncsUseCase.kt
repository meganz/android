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
 * Pauses every sync without an SDK error and marks it paused by the user, so the condition monitor
 * and the storage resume leave it paused. Returns how many syncs it acted on.
 */
internal class PauseAllSyncsUseCase @Inject constructor(
    private val getFolderPairsUseCase: GetFolderPairsUseCase,
    private val setUserPausedSyncUseCase: SetUserPausedSyncUseCase,
    private val pauseSyncUseCase: PauseSyncUseCase,
) {
    suspend operator fun invoke(): Int {
        val syncs = getFolderPairsUseCase().filter { it.hasNoError() }
        withContext(NonCancellable) { // leaving the caller must not leave the syncs half paused
            syncs.forEach { sync ->
                runCatching { setUserPausedSyncUseCase(sync.id, paused = true) }
                    .logAndSwallowExceptions()
                if (sync.isActive()) {
                    runCatching { pauseSyncUseCase(sync.id) }.logAndSwallowExceptions()
                }
            }
        }
        return syncs.size
    }
}

private fun FolderPair.hasNoError() = syncError == null || syncError == SyncError.NO_SYNC_ERROR

private fun FolderPair.isActive() =
    syncStatus == SyncStatus.SYNCING || syncStatus == SyncStatus.SYNCED
