package mega.privacy.android.feature.sync.ui.mapper.progress.item

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.sync.SyncError
import mega.privacy.android.domain.entity.sync.SyncType
import mega.privacy.android.feature.sync.domain.entity.SolvedIssue
import mega.privacy.android.feature.sync.domain.entity.StallIssueType
import mega.privacy.android.feature.sync.domain.entity.StalledIssue
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedTransfer
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferListItem
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncActiveTransferUiModelMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncCompletedTransferUiModelMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressBodyMapper
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemIssuesBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressUiState
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemTitle
import mega.privacy.android.feature.sync.ui.progress.active
import mega.privacy.android.feature.sync.ui.progress.blockers
import mega.privacy.android.feature.sync.ui.progress.completed
import mega.privacy.android.feature.sync.ui.progress.engine
import mega.privacy.android.feature.sync.ui.progress.entry
import mega.privacy.android.feature.sync.ui.progress.list
import mega.privacy.android.feature.sync.ui.progress.rowState
import mega.privacy.android.feature.sync.ui.progress.status
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncItemProgressStateMapperTest {

    private lateinit var underTest: SyncItemProgressStateMapper

    @BeforeEach
    fun setUp() {
        underTest = SyncItemProgressStateMapper(
            bodyMapper = SyncProgressBodyMapper(activeMapper = SyncActiveTransferUiModelMapper()),
            completedMapper = SyncCompletedTransferUiModelMapper(),
        )
    }

    @Test
    fun `test that invoke passes the title and the selected tab through`() {
        val title = SyncItemTitle("Camera folder", SyncType.TYPE_TWOWAY)

        val result = map(title = title, selectedTab = SyncItemProgressTab.Completed)

        assertThat(result.title).isEqualTo(title)
        assertThat(result.selectedTab).isEqualTo(SyncItemProgressTab.Completed)
    }

    @Test
    fun `test that invoke passes the banner through`() {
        val result = map(banner = SyncProgressBanner.PausedByUser)

        assertThat(result.banner).isEqualTo(SyncProgressBanner.PausedByUser)
    }

    @Test
    fun `test that invoke passes the pause action through`() {
        val result = map(pauseAction = SyncPauseAction.Resume)

        assertThat(result.pauseAction).isEqualTo(SyncPauseAction.Resume)
    }

    @Test
    fun `test that invoke shows loading in every body until the inputs are known`() {
        val result = map(
            status = status(isSeeded = false),
            engine = null,
            pendingList = null,
            isRootNodeReady = false,
            completedDays = null,
            issues = null,
            solvedIssues = null,
        )

        assertThat(result.activeBody).isEqualTo(SyncProgressBody.Loading)
        assertThat(result.completedBody).isEqualTo(SyncItemCompletedBody.Loading)
        assertThat(result.issuesBody).isEqualTo(SyncItemIssuesBody.Loading)
        assertThat(result.inProgressCount).isEqualTo(0)
        assertThat(result.queuedCount).isEqualTo(0)
        assertThat(result.issuesCount).isEqualTo(0)
    }

    @Test
    fun `test that invoke shows the rows of the narrowed pending list in the active body in list order`() {
        val result = map(
            status = status(pending = 3),
            pendingList = list(listOf(active(entry(5)), active(entry(2)), active(entry(9)))),
        )

        val items = (result.activeBody as SyncProgressBody.Transfers).items
        assertThat(rowModels(result).map { it.tag }).containsExactly(5, 2, 9).inOrder()
        assertThat(items.filterIsInstance<SyncActiveListItem.MoreWaiting>()).isEmpty()
    }

    @Test
    fun `test that invoke gives each row the band of its list item`() {
        val result = map(
            status = status(pending = 3),
            pendingList = list(
                listOf(
                    active(entry(1), status = SyncTransferStatus.Completing),
                    active(entry(2), status = SyncTransferStatus.Transferring),
                    active(entry(3), status = SyncTransferStatus.Paused),
                )
            ),
        )

        assertThat(rowModels(result).map { it.band }).containsExactly(0, 1, 2).inOrder()
    }

    @Test
    fun `test that invoke shows preparing while files are pending and the sync has no row`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Transferring, pending = 312),
            pendingList = list(),
            engine = engine(status = SyncEngineStatus.UpToDate(false)),
        )

        assertThat(result.activeBody).isEqualTo(SyncProgressBody.Preparing(312))
    }

    @Test
    fun `test that invoke shows the paused body without the rows of the list while the sync is paused`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User), interrupted = 40),
            engine = engine(
                status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User))
            ),
            pendingList = list(
                listOf(
                    active(entry(7), status = SyncTransferStatus.Paused, isOwnPause = true),
                    active(entry(8), status = SyncTransferStatus.Paused, isOwnPause = true),
                )
            ),
            rowStates = mapOf(
                7 to rowState(status = SyncTransferStatus.Paused, isOwnPause = true),
                8 to rowState(status = SyncTransferStatus.Paused, isOwnPause = true),
            ),
        )

        assertThat(result.activeBody).isEqualTo(
            SyncProgressBody.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User), 40)
        )
        assertThat(result.inProgressCount).isEqualTo(0)
        assertThat(result.queuedCount).isEqualTo(0)

        // The rows are hidden by the status phase, not by the engine status.
        val offline = map(
            status = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User), interrupted = 40),
            engine = engine(status = SyncEngineStatus.Offline),
            pendingList = list(
                listOf(
                    active(entry(7), status = SyncTransferStatus.Paused, isOwnPause = true),
                )
            ),
            rowStates = mapOf(7 to rowState(status = SyncTransferStatus.Paused, isOwnPause = true)),
        )

        assertThat(offline.activeBody).isEqualTo(
            SyncProgressBody.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User), 40)
        )
    }

    @Test
    fun `test that invoke shows no rows of the list while the sync is stopped by an error`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Error(SyncError.REMOTE_NODE_MOVED_TO_RUBBISH)),
            engine = engine(status = SyncEngineStatus.UpToDate(false)),
            pendingList = list(listOf(active(entry(7), status = SyncTransferStatus.Paused))),
            rowStates = mapOf(7 to rowState(status = SyncTransferStatus.Paused)),
        )

        assertThat(result.activeBody).isEqualTo(SyncProgressBody.UpToDate(false))
        assertThat(result.queuedCount).isEqualTo(0)
    }

    @Test
    fun `test that invoke counts transferring and completing rows as in progress`() {
        val result = map(
            status = status(pending = 2),
            pendingList = list(rows(SyncTransferStatus.Transferring, SyncTransferStatus.Completing)),
        )

        assertThat(result.inProgressCount).isEqualTo(2)
        assertThat(result.queuedCount).isEqualTo(0)
    }

    @Test
    fun `test that invoke counts a Starting row as queued`() {
        val result = map(
            status = status(pending = 2),
            pendingList = list(rows(SyncTransferStatus.Starting, SyncTransferStatus.Transferring)),
        )

        assertThat(result.inProgressCount).isEqualTo(1)
        assertThat(result.queuedCount).isEqualTo(1)
    }

    @Test
    fun `test that invoke counts every other pending row as queued`() {
        val result = map(
            status = status(pending = 6),
            pendingList = list(
                rows(
                    SyncTransferStatus.Queued,
                    SyncTransferStatus.Retrying,
                    SyncTransferStatus.OutOfTransferQuota,
                    SyncTransferStatus.OutOfStorageSpace,
                    SyncTransferStatus.Paused,
                    SyncTransferStatus.PausedInQueue,
                )
            ),
        )

        assertThat(result.inProgressCount).isEqualTo(0)
        assertThat(result.queuedCount).isEqualTo(6)
    }

    @Test
    fun `test that invoke excludes the footer from queuedCount`() {
        val result = map(
            status = status(pending = 250),
            pendingList = list(rows(SyncTransferStatus.Transferring, SyncTransferStatus.Queued)),
        )

        val items = (result.activeBody as SyncProgressBody.Transfers).items
        assertThat(items.last()).isEqualTo(SyncActiveListItem.MoreWaiting(248))
        assertThat(result.inProgressCount).isEqualTo(1)
        assertThat(result.queuedCount).isEqualTo(1)
    }

    @Test
    fun `test that invoke counts no in progress and no queued files when the active body shows no rows`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Checking, pending = 7),
            pendingList = list(),
            engine = engine(
                status = SyncEngineStatus.Busy(SyncEngineWork.Scanning),
                busyWork = SyncEngineWork.Scanning,
            ),
        )

        assertThat(result.activeBody).isEqualTo(SyncProgressBody.Busy(SyncEngineWork.Scanning))
        assertThat(result.inProgressCount).isEqualTo(0)
        assertThat(result.queuedCount).isEqualTo(0)
    }

    @Test
    fun `test that invoke shows loading in the completed body until the completed rows are known`() {
        val result = map(completedDays = null, isRootNodeReady = true)

        assertThat(result.completedBody).isEqualTo(SyncItemCompletedBody.Loading)
    }

    @Test
    fun `test that invoke shows loading in the completed body while the root node is not ready`() {
        val result = map(
            completedDays = listOf(
                SyncCompletedDay.Today to listOf(completed(1, SyncTransferDirection.Upload))
            ),
            isRootNodeReady = false,
        )

        assertThat(result.completedBody).isEqualTo(SyncItemCompletedBody.Loading)
    }

    @Test
    fun `test that invoke shows the empty completed body when the sync has no completed row`() {
        val result = map(completedDays = emptyList())

        assertThat(result.completedBody).isEqualTo(SyncItemCompletedBody.Empty)
    }

    @Test
    fun `test that invoke shows the empty completed body when every day group has no row`() {
        val result = map(
            completedDays = listOf(
                SyncCompletedDay.Today to emptyList(),
                SyncCompletedDay.Yesterday to emptyList(),
            ),
        )

        assertThat(result.completedBody).isEqualTo(SyncItemCompletedBody.Empty)
    }

    @Test
    fun `test that invoke keeps the day groups of the completed rows in their order`() {
        val result = map(
            completedDays = listOf(
                SyncCompletedDay.Today to listOf(
                    completed(3, SyncTransferDirection.Upload),
                    completed(2, SyncTransferDirection.Download),
                ),
                SyncCompletedDay.Yesterday to listOf(completed(1, SyncTransferDirection.Upload)),
                SyncCompletedDay.Date(epochDay = 20_000L) to listOf(
                    completed(4, SyncTransferDirection.Download)
                ),
            ),
        )

        val days = (result.completedBody as SyncItemCompletedBody.Days).days
        assertThat(days.map { day -> day.day to day.items.map { it.tag to it.direction } })
            .containsExactly(
                SyncCompletedDay.Today to listOf(
                    3 to SyncTransferDirection.Upload,
                    2 to SyncTransferDirection.Download,
                ),
                SyncCompletedDay.Yesterday to listOf(1 to SyncTransferDirection.Upload),
                SyncCompletedDay.Date(20_000L) to listOf(4 to SyncTransferDirection.Download),
            )
            .inOrder()
    }

    @Test
    fun `test that invoke shows loading in the issues body until the issues are known`() {
        val result = map(issues = null, solvedIssues = emptyList())

        assertThat(result.issuesBody).isEqualTo(SyncItemIssuesBody.Loading)
        assertThat(result.issuesCount).isEqualTo(0)
    }

    @Test
    fun `test that invoke shows loading in the issues body until the solved issues are known`() {
        val result = map(issues = emptyList(), solvedIssues = null)

        assertThat(result.issuesBody).isEqualTo(SyncItemIssuesBody.Loading)
        assertThat(result.issuesCount).isEqualTo(0)
    }

    @Test
    fun `test that invoke shows the empty issues body when the sync has no stalled and no solved issue`() {
        val result = map(issues = emptyList(), solvedIssues = emptyList())

        assertThat(result.issuesBody).isEqualTo(SyncItemIssuesBody.Empty)
        assertThat(result.issuesCount).isEqualTo(0)
    }

    @Test
    fun `test that invoke lists the stalled issues of the sync in the issues body in their order`() {
        val result = map(
            issues = listOf(issue("c"), issue("a"), issue("b")),
            solvedIssues = emptyList(),
        )

        val body = result.issuesBody as SyncItemIssuesBody.Issues
        assertThat(body.needsAttention.map { it.id }).containsExactly("c", "a", "b").inOrder()
        assertThat(body.resolved).isEmpty()
    }

    @Test
    fun `test that invoke shows the issues body with an empty needs attention list when the sync has only solved issues`() {
        val result = map(issues = emptyList(), solvedIssues = listOf(solved(1), solved(2)))

        assertThat(result.issuesBody).isInstanceOf(SyncItemIssuesBody.Issues::class.java)
        val body = result.issuesBody as SyncItemIssuesBody.Issues
        assertThat(body.needsAttention).isEmpty()
        assertThat(body.resolved).hasSize(2)
    }

    @Test
    fun `test that invoke lists the solved issues of the sync in the issues body in their order`() {
        val result = map(
            issues = listOf(issue("a")),
            solvedIssues = listOf(
                solved(3, solvedAt = 300L),
                solved(1, solvedAt = 100L),
                solved(2, solvedAt = 200L),
            ),
        )

        val body = result.issuesBody as SyncItemIssuesBody.Issues
        assertThat(body.resolved.map { it.id }).containsExactly(3, 1, 2).inOrder()
        assertThat(body.resolved.map { it.solvedAt }).containsExactly(300L, 100L, 200L).inOrder()
        assertThat(body.needsAttention.map { it.id }).containsExactly("a")
    }

    @Test
    fun `test that invoke counts the stalled issues of the sync in the issues count`() {
        val result = map(
            issues = listOf(issue("c"), issue("a"), issue("b")),
            solvedIssues = emptyList(),
        )

        assertThat(result.issuesCount).isEqualTo(3)
    }

    @Test
    fun `test that invoke does not count the solved issues in the issues count`() {
        val solvedIssues = listOf(solved(1), solved(2))

        assertThat(map(issues = listOf(issue("a")), solvedIssues = solvedIssues).issuesCount)
            .isEqualTo(1)
        assertThat(map(issues = emptyList(), solvedIssues = solvedIssues).issuesCount).isEqualTo(0)
    }

    private fun map(
        title: SyncItemTitle? = null,
        selectedTab: SyncItemProgressTab = SyncItemProgressTab.Active,
        status: SyncProgressStatus = status(),
        engine: SyncEngineState? = engine(),
        pendingList: SyncTransferList? = list(),
        blockers: SyncProgressBlockers = blockers(),
        isRootNodeReady: Boolean = true,
        rowStates: Map<Int, SyncTransferRowState>? = null,
        isRetryingTransferOverQuota: Boolean = false,
        completedDays: List<Pair<SyncCompletedDay, List<SyncCompletedTransfer>>>? = emptyList(),
        issues: List<StalledIssue>? = emptyList(),
        solvedIssues: List<SolvedIssue>? = emptyList(),
        banner: SyncProgressBanner? = null,
        pauseAction: SyncPauseAction = SyncPauseAction.Pause,
    ): SyncItemProgressUiState = underTest(
        title = title,
        selectedTab = selectedTab,
        status = status,
        engine = engine,
        pendingList = pendingList,
        blockers = blockers,
        isRootNodeReady = isRootNodeReady,
        rowStates = rowStates
            ?: rowStatesOf(pendingList?.items.orEmpty().filterIsInstance<SyncTransferListItem.Active>()),
        isRetryingTransferOverQuota = isRetryingTransferOverQuota,
        completedDays = completedDays,
        issues = issues,
        solvedIssues = solvedIssues,
        banner = banner,
        pauseAction = pauseAction,
    )

    private fun rows(vararg statuses: SyncTransferStatus) =
        statuses.mapIndexed { index, status -> active(entry(tag = index + 1), status = status) }

    private fun rowStatesOf(rows: List<SyncTransferListItem.Active>) =
        rows.associate { it.tag to rowState(status = it.status) }

    private fun rowModels(result: SyncItemProgressUiState): List<SyncActiveTransferUiModel> =
        (result.activeBody as SyncProgressBody.Transfers).items
            .filterIsInstance<SyncActiveListItem.Row>()
            .map { it.model }

    private fun issue(id: String) = StalledIssue(
        id = id,
        syncId = 7L,
        nodeIds = emptyList(),
        localPaths = emptyList(),
        issueType = StallIssueType.FileIssue,
        conflictName = "",
        nodeNames = emptyList(),
    )

    private fun solved(id: Int, solvedAt: Long = 0L) = SolvedIssue(
        syncId = 7L,
        nodeIds = emptyList(),
        localPaths = emptyList(),
        resolutionExplanation = "Kept the local file",
        id = id,
        solvedAt = solvedAt,
    )
}
