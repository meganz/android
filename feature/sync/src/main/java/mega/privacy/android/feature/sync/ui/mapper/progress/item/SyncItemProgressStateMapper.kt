package mega.privacy.android.feature.sync.ui.mapper.progress.item

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.feature.sync.domain.entity.SolvedIssue
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedTransfer
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferListItem
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.domain.usecase.progress.band
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncCompletedTransferUiModelMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressBodyMapper
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedDay
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssuesBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressUiState
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemTitle
import javax.inject.Inject

/** Assembles the state of the progress screen of one sync from its narrowed inputs. */
internal class SyncItemProgressStateMapper @Inject constructor(
    private val bodyMapper: SyncProgressBodyMapper,
    private val completedMapper: SyncCompletedTransferUiModelMapper,
) {

    /**
     * Maps the inputs to the state. [status] and [engine] must come from the user pause rule and [banner] from
     * the per-sync banner mapper. [completedDays], [issues] and [solvedIssues] are null until they are known;
     * an empty list means none. [rowStates] must hold an entry for every row of [pendingList], or the body
     * mapper throws.
     */
    operator fun invoke(
        title: SyncItemTitle?,
        selectedTab: SyncItemProgressTab,
        status: SyncProgressStatus,
        engine: SyncEngineState?,
        pendingList: SyncTransferList?,
        blockers: SyncProgressBlockers,
        isRootNodeReady: Boolean,
        rowStates: Map<Int, SyncTransferRowState>,
        isRetryingTransferOverQuota: Boolean,
        completedDays: List<Pair<SyncCompletedDay, List<SyncCompletedTransfer>>>?,
        issues: List<StalledIssue>?,
        solvedIssues: List<SolvedIssue>?,
        banner: SyncProgressBanner?,
        pauseAction: SyncPauseAction,
    ): SyncItemProgressUiState {
        val shownList = pendingList.withoutRowsWhilePaused(status)
        val activeBody = bodyMapper(
            status = status,
            list = shownList,
            blockers = blockers,
            isRootNodeReady = isRootNodeReady,
            rowStates = rowStates,
            bands = shownList?.items.orEmpty()
                .filterIsInstance<SyncTransferListItem.Active>()
                .associate { it.tag to it.band },
            isRetryingTransferOverQuota = isRetryingTransferOverQuota,
            engine = engine,
        )
        val items = (activeBody as? SyncProgressBody.Transfers)?.items.orEmpty()
        val rows = items.filterIsInstance<SyncActiveListItem.Row>()
        val inProgress = rows.count { it.model.status in IN_PROGRESS_STATUSES }
        val beyondRows = items.filterIsInstance<SyncActiveListItem.MoreWaiting>().sumOf { it.count }
        return SyncItemProgressUiState(
            title = title,
            selectedTab = selectedTab,
            activeBody = activeBody,
            completedBody = completedBodyOf(completedDays, isRootNodeReady),
            issuesBody = issuesBodyOf(issues, solvedIssues),
            inProgressCount = inProgress,
            queuedCount = rows.size - inProgress + beyondRows,
            issuesCount = issues?.size ?: 0,
            banner = banner,
            pauseAction = pauseAction,
        )
    }

    // The SDK restores the pending transfers of a suspended sync as paused after a restart, but a
    // paused sync must show no rows.
    private fun SyncTransferList?.withoutRowsWhilePaused(status: SyncProgressStatus): SyncTransferList? =
        if (status.phase is SyncProgressPhase.Paused) {
            this?.copy(items = persistentListOf(), totalCount = 0)
        } else {
            this
        }

    private fun completedBodyOf(
        days: List<Pair<SyncCompletedDay, List<SyncCompletedTransfer>>>?,
        isRootNodeReady: Boolean,
    ): SyncItemCompletedBody {
        if (days == null || !isRootNodeReady) return SyncItemCompletedBody.Loading
        val groups = days.filter { (_, rows) -> rows.isNotEmpty() }
            .map { (day, rows) ->
                SyncItemCompletedDay(day, rows.map { completedMapper(it) }.toImmutableList())
            }
        return if (groups.isEmpty()) {
            SyncItemCompletedBody.Empty
        } else {
            SyncItemCompletedBody.Days(groups.toImmutableList())
        }
    }

    private fun issuesBodyOf(
        issues: List<StalledIssue>?,
        solvedIssues: List<SolvedIssue>?,
    ): SyncItemIssuesBody = when {
        issues == null || solvedIssues == null -> SyncItemIssuesBody.Loading
        issues.isEmpty() && solvedIssues.isEmpty() -> SyncItemIssuesBody.Empty
        else -> SyncItemIssuesBody.Issues(issues.toImmutableList(), solvedIssues.toImmutableList())
    }

    private companion object {
        val IN_PROGRESS_STATUSES = setOf(
            SyncTransferStatus.Starting,
            SyncTransferStatus.Transferring,
            SyncTransferStatus.Completing,
        )
    }
}
