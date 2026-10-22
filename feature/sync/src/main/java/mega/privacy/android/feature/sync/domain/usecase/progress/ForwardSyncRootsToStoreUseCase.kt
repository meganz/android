package mega.privacy.android.feature.sync.domain.usecase.progress

import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import mega.privacy.android.core.coroutine.logAndSwallowExceptions
import mega.privacy.android.feature.sync.domain.entity.progress.SyncRoot
import mega.privacy.android.feature.sync.domain.entity.progress.SyncWorkState
import mega.privacy.android.feature.sync.domain.repository.SyncTransferStoreRepository
import javax.inject.Inject

/**
 * Sends the local root of every sync to the sync transfer store, so the store can attribute a
 * transfer to its sync. It sends again when a root is added, changed or removed.
 * Suspends until cancelled.
 */
internal class ForwardSyncRootsToStoreUseCase @Inject constructor(
    private val monitorSyncRunSnapshotUseCase: MonitorSyncRunSnapshotUseCase,
    private val syncTransferStoreRepository: SyncTransferStoreRepository,
) {

    suspend operator fun invoke() {
        monitorSyncRunSnapshotUseCase()
            .filter { it.isSeeded }
            .map { snapshot -> snapshot.syncs.mapNotNull { it.toSyncRoot() } }
            .distinctUntilChanged()
            .collect { roots ->
                runCatching { syncTransferStoreRepository.setSyncRoots(roots) }
                    .logAndSwallowExceptions()
            }
    }

    // A blank root would hold every absolute path in a prefix match.
    private fun SyncWorkState.toSyncRoot(): SyncRoot? =
        localRoot?.takeIf { it.isNotBlank() }?.let { SyncRoot(syncId = syncId, path = it) }
}
