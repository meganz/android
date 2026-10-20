package mega.privacy.android.feature.sync.domain.usecase.solvedissue

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import mega.privacy.android.feature.sync.domain.entity.SolvedIssue
import javax.inject.Inject

/**
 * Monitors the solved issues of one sync, the most recently solved first.
 *
 * Rows with the same time, and rows without a time (0), keep the order of the stored list.
 * An issue that the mapper could not attribute has `syncId == -1L` and is in the list of no
 * sync. The caller passes `FolderPair.id`.
 */
internal class MonitorSyncSolvedIssuesBySyncUseCase @Inject constructor(
    private val monitorSyncSolvedIssuesUseCase: MonitorSyncSolvedIssuesUseCase,
) {

    operator fun invoke(syncId: Long): Flow<List<SolvedIssue>> =
        monitorSyncSolvedIssuesUseCase()
            .map { issues ->
                // sortedByDescending is stable, so equal times keep the stored order.
                issues.filter { it.syncId == syncId }.sortedByDescending { it.solvedAt }
            }
            // The table emits again after every change of any sync, so only a change in this
            // sync's own rows may reach the collector.
            .distinctUntilChanged()
}
