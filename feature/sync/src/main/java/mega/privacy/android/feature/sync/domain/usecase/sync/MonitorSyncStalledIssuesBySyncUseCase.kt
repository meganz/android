package mega.privacy.android.feature.sync.domain.usecase.sync

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import javax.inject.Inject

/**
 * Monitors the stalled issues of one sync, in the order of the global list.
 *
 * An issue that the mapper could not attribute to a sync has `syncId == -1L` and is in the list
 * of no sync. The caller passes `FolderPair.id`.
 */
internal class MonitorSyncStalledIssuesBySyncUseCase @Inject constructor(
    private val monitorSyncStalledIssuesUseCase: MonitorSyncStalledIssuesUseCase,
) {

    operator fun invoke(syncId: Long): Flow<List<StalledIssue>> =
        monitorSyncStalledIssuesUseCase()
            .map { issues -> issues.filter { it.syncId == syncId } }
            // The repository emits the list again after every sync event, so only a change in
            // the issues of this sync may reach the collector.
            .distinctUntilChanged()
}
