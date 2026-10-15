package mega.privacy.android.feature.sync.ui.mapper.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseToggle
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilter
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilterCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBanner
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressCompletedBody
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressFilteredBody
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressStatusLine
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressSummaryUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressTab
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressUiState
import mega.privacy.android.feature.sync.ui.progress.active
import mega.privacy.android.feature.sync.ui.progress.blockers
import mega.privacy.android.feature.sync.ui.progress.engine
import mega.privacy.android.feature.sync.ui.progress.entry
import mega.privacy.android.feature.sync.ui.progress.finished
import mega.privacy.android.feature.sync.ui.progress.list
import mega.privacy.android.feature.sync.ui.progress.rowState
import mega.privacy.android.feature.sync.ui.progress.status
import mega.privacy.android.feature.sync.ui.progress.store
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.same
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncProgressUiStateMapperTest {

    private lateinit var underTest: SyncProgressUiStateMapper

    private val bodyMapper = mock<SyncProgressBodyMapper>()

    private val bannerMapper = mock<SyncProgressBannerMapper>()

    private val summaryMapper = mock<SyncProgressSummaryUiModelMapper>()
    private val filteredBodyMapper = mock<SyncProgressFilteredBodyMapper>()

    private val activeBody = SyncProgressBody.Transfers(persistentListOf())

    @BeforeEach
    fun setUp() {
        whenever(bodyMapper.invoke(any(), anyOrNull(), any(), any(), any(), any(), any(), anyOrNull(), any()))
            .thenReturn(activeBody)
        underTest = SyncProgressUiStateMapper(
            bodyMapper = bodyMapper,
            bannerMapper = bannerMapper,
            summaryMapper = summaryMapper,
            filteredBodyMapper = filteredBodyMapper,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(bodyMapper, bannerMapper, summaryMapper, filteredBodyMapper)
    }

    @Test
    fun `test that invoke takes the active body from the body mapper`() {
        val status = status(pending = 3)
        val pendingList = list(listOf(active(entry(tag = 1))))
        val blockers = blockers(isOffline = true)
        val rowStates = mapOf(1 to rowState())
        val bands = mapOf(1 to 1)

        val result = map(
            status = status,
            pendingList = pendingList,
            blockers = blockers,
            isRootNodeReady = false,
            rowStates = rowStates,
            bands = bands,
        )

        assertThat(result.activeBody).isEqualTo(activeBody)
        verify(bodyMapper).invoke(
            status = status,
            list = pendingList,
            blockers = blockers,
            isRootNodeReady = false,
            rowStates = rowStates,
            bands = bands,
            isRetryingTransferOverQuota = false,
        )
    }

    @Test
    fun `test that invoke passes the row states and the bands to the body mapper`() {
        val rowStates = mapOf(1 to rowState(), 2 to rowState(progressPermille = 2))
        val bands = mapOf(1 to 1, 2 to 2)

        map(rowStates = rowStates, bands = bands)

        verify(bodyMapper).invoke(
            any(),
            anyOrNull(),
            any(),
            any(),
            same(rowStates),
            same(bands),
            any(),
            anyOrNull(),
            any(),
        )
    }

    @Test
    fun `test that invoke keeps the completed body it is given`() {
        val completedBody = SyncProgressCompletedBody.Transfers(
            items = persistentListOf(
                SyncCompletedTransferUiModel(
                    tag = 1,
                    fileName = "IMG_1.jpg",
                    direction = SyncTransferDirection.Upload,
                    location = "Camera",
                    sizeBytes = 1_000L,
                    finishedAtMillis = 1_727_700_000_123L,
                    averageSpeed = 1_000L,
                ),
            ),
        )

        val result = map(completedList = list(listOf(finished(entry(tag = 1)))), completedBody = completedBody)

        assertThat(result.completedBody).isSameInstanceAs(completedBody)
    }

    @Test
    fun `test that invoke takes files left from the status`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User), interrupted = 40),
        )

        assertThat(result.filesLeft).isEqualTo(40)
    }

    @Test
    fun `test that invoke takes the app wide pause from the blockers`() {
        assertThat(map(blockers = blockers(areTransfersPaused = true)).areTransfersPaused).isTrue()
    }

    @Test
    fun `test that invoke takes the filter counts from the pending list`() {
        val pendingList = list(counts = counts(pending = 7))

        val result = map(pendingList = pendingList, completedList = list(counts = counts(pending = 1)))

        assertThat(result.filterCounts).isEqualTo(pendingList.counts)
    }

    @Test
    fun `test that invoke takes the filter counts from the completed list before the pending list arrives`() {
        val completedList = list(counts = counts(pending = 3))

        val result = map(pendingList = null, completedList = completedList)

        assertThat(result.filterCounts).isEqualTo(completedList.counts)
    }

    @Test
    fun `test that invoke leaves the filter counts empty before any list arrives`() {
        val result = map(pendingList = null, completedList = null)

        assertThat(result.filterCounts).isEqualTo(SyncTransferFilterCounts.Empty)
    }

    @Test
    fun `test that invoke leaves the selected tab on active`() {
        assertThat(map().selectedTab).isEqualTo(SyncProgressTab.Active)
    }

    @Test
    fun `test that invoke passes the retrying transfer over quota signal to the body mapper`() {
        map(isRetryingTransferOverQuota = true)

        verify(bodyMapper).invoke(
            any(),
            anyOrNull(),
            any(),
            any(),
            any(),
            any(),
            eq(true),
            anyOrNull(),
            any(),
        )
    }

    @Test
    fun `test that invoke passes the engine state to the body mapper`() {
        val status = status(pending = 3)
        val pendingList = list(listOf(active(entry(tag = 1))))
        val blockers = blockers()
        val rowStates = mapOf(1 to rowState())
        val bands = mapOf(1 to 1)
        val engine = engine(status = SyncEngineStatus.Busy(SyncEngineWork.Syncing), busyWork = SyncEngineWork.Syncing)

        map(
            status = status,
            pendingList = pendingList,
            blockers = blockers,
            rowStates = rowStates,
            bands = bands,
            engine = engine,
        )

        verify(bodyMapper).invoke(
            status = status,
            list = pendingList,
            blockers = blockers,
            isRootNodeReady = true,
            rowStates = rowStates,
            bands = bands,
            isRetryingTransferOverQuota = false,
            engine = engine,
        )
    }

    @Test
    fun `test that invoke exposes the engine status`() {
        val result = map(
            engine = engine(status = SyncEngineStatus.Busy(SyncEngineWork.Waiting), busyWork = SyncEngineWork.Waiting),
        )

        assertThat(result.engineStatus).isEqualTo(SyncEngineStatus.Busy(SyncEngineWork.Waiting))
    }

    @Test
    fun `test that invoke leaves the engine status null before it arrives`() {
        assertThat(map(engine = null).engineStatus).isNull()
    }

    @Test
    fun `test that invoke takes the banner from the banner mapper`() {
        val status = status(pending = 2)
        val blockers = blockers(isOffline = true)
        val engine = engine(status = SyncEngineStatus.Offline)
        val pendingList = list(listOf(active(entry(tag = 1))))
        val rowStates = mapOf(1 to rowState())
        whenever(bannerMapper.invoke(any(), any(), anyOrNull(), anyOrNull(), any(), any()))
            .thenReturn(SyncProgressBanner.Offline)

        val result = map(
            status = status,
            pendingList = pendingList,
            blockers = blockers,
            rowStates = rowStates,
            bands = mapOf(1 to 1),
            engine = engine,
        )

        assertThat(result.banner).isEqualTo(SyncProgressBanner.Offline)
        verify(bannerMapper).invoke(
            status = status,
            blockers = blockers,
            engine = engine,
            list = pendingList,
            rowStates = rowStates,
            isRetryingTransferOverQuota = false,
        )
    }

    @Test
    fun `test that invoke passes the retrying transfer over quota signal to the banner mapper`() {
        map(isRetryingTransferOverQuota = true)

        verify(bannerMapper).invoke(any(), any(), anyOrNull(), anyOrNull(), any(), eq(true))
    }

    @Test
    fun `test that the issues banner is shown alongside the primary banner`() {
        whenever(bannerMapper.invoke(any(), any(), anyOrNull(), anyOrNull(), any(), any()))
            .thenReturn(SyncProgressBanner.Offline)

        val result = map(engine = engine(status = SyncEngineStatus.Offline, issueCount = 2))

        assertThat(result.banner).isEqualTo(SyncProgressBanner.Offline)
        assertThat(result.showIssuesBanner).isTrue()
    }

    @Test
    fun `test that the issues banner is hidden when the stall flag is off even if issues were listed`() {
        val result = map(blockers = blockers(stalledIssueCount = 3), engine = engine(issueCount = 0))

        assertThat(result.showIssuesBanner).isFalse()
    }

    @Test
    fun `test that the issues banner is shown when there is no primary banner`() {
        val result = map(engine = engine(status = SyncEngineStatus.IssuesFound(1), issueCount = 1))

        assertThat(result.banner).isNull()
        assertThat(result.showIssuesBanner).isTrue()
    }

    @Test
    fun `test that the issues banner is hidden before the engine state arrives`() {
        assertThat(map(engine = null).showIssuesBanner).isFalse()
    }

    @Test
    fun `test that invoke shows the engine status as the status line`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Transferring, pending = 5),
            engine = engine(status = SyncEngineStatus.Busy(SyncEngineWork.Syncing), busyWork = SyncEngineWork.Syncing),
        )

        assertThat(result.statusLine)
            .isEqualTo(SyncProgressStatusLine.Engine(SyncEngineStatus.Busy(SyncEngineWork.Syncing)))
    }

    @Test
    fun `test that invoke shows Preparing as the status line while the episode transfers and the engine is up to date`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Transferring, pending = 1_000),
            engine = engine(status = SyncEngineStatus.UpToDate(false)),
        )

        assertThat(result.statusLine).isEqualTo(SyncProgressStatusLine.Preparing(1_000))
    }

    @Test
    fun `test that invoke shows the engine status as the status line while the phase is checking`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Checking, pending = 5),
            engine = engine(status = SyncEngineStatus.UpToDate(false)),
        )

        assertThat(result.statusLine).isEqualTo(SyncProgressStatusLine.Engine(SyncEngineStatus.UpToDate(false)))
    }

    @Test
    fun `test that invoke keeps the account full status line when the episode is not transferring`() {
        val result = map(
            status = status(phase = SyncProgressPhase.UpToDate),
            engine = engine(status = SyncEngineStatus.UpToDate(true)),
        )

        assertThat(result.statusLine).isEqualTo(SyncProgressStatusLine.Engine(SyncEngineStatus.UpToDate(true)))
    }

    @Test
    fun `test that invoke keeps the paused status line while files are interrupted`() {
        val paused = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User))

        val result = map(
            status = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User), interrupted = 40),
            engine = engine(status = paused),
        )

        assertThat(result.statusLine).isEqualTo(SyncProgressStatusLine.Engine(paused))
    }

    @Test
    fun `test that invoke leaves the status line null before the engine state arrives`() {
        assertThat(map(engine = null).statusLine).isNull()
        assertThat(map(engine = engine(status = SyncEngineStatus.NotSeeded)).statusLine).isNull()
    }

    @Test
    fun `test that invoke takes the summary from the summary mapper`() {
        val status = status(fraction = 0.5f)
        val store = store()
        val speeds = SyncTransferSpeeds(uploadSpeed = 10L, downloadSpeed = null)
        val summary = SyncProgressSummaryUiModel(
            percent = 50,
            batchProgress = null,
            batchArrow = SyncTransferDirection.Upload,
            uploadSpeed = 10L,
            downloadSpeed = null,
        )
        whenever(summaryMapper.invoke(status, store, speeds)).thenReturn(summary)

        val result = mapSummary(status = status, store = store, speeds = speeds)

        assertThat(result.summary).isEqualTo(summary)
        verify(summaryMapper).invoke(status = status, store = store, speeds = speeds)
    }

    @Test
    fun `test that invoke leaves the summary null before the store arrives`() {
        val result = mapSummary(store = null)

        assertThat(result.summary).isNull()
        verifyNoInteractions(summaryMapper)
    }

    @Test
    fun `test that invoke computes the summary whatever the body`() {
        whenever(bodyMapper.invoke(any(), anyOrNull(), any(), any(), any(), any(), any(), anyOrNull(), any()))
            .thenReturn(SyncProgressBody.Loading)
        val status = status()
        val store = store()

        val result = mapSummary(status = status, store = store)

        assertThat(result.activeBody).isEqualTo(SyncProgressBody.Loading)
        verify(summaryMapper).invoke(status = status, store = store, speeds = null)
    }

    @Test
    fun `test that invoke passes the selected tab`() {
        assertThat(map(selectedTab = SyncProgressTab.Downloads).selectedTab)
            .isEqualTo(SyncProgressTab.Downloads)
    }

    @Test
    fun `test that invoke passes the pause toggle`() {
        assertThat(map(pauseToggle = SyncPauseToggle.ResumeAll).pauseToggle)
            .isEqualTo(SyncPauseToggle.ResumeAll)
    }

    // The tab arrives by name because a public test function cannot take the internal enum.
    @ParameterizedTest(name = "on the {0} tab")
    @MethodSource("tabNames")
    fun `test that invoke keeps the pause toggle on every tab`(tabName: String) {
        val result = map(pauseToggle = SyncPauseToggle.ResumeAll, selectedTab = SyncProgressTab.valueOf(tabName))

        assertThat(result.pauseToggle).isEqualTo(SyncPauseToggle.ResumeAll)
    }

    @Test
    fun `test that invoke keeps the pause toggle without rows`() {
        val result = map(
            pendingList = list(),
            completedList = list(),
            pauseToggle = SyncPauseToggle.ResumeAll,
        )

        assertThat(result.pauseToggle).isEqualTo(SyncPauseToggle.ResumeAll)
    }

    @Test
    fun `test that the direction tabs ask for no more waiting footer`() {
        listOf(SyncProgressTab.Uploads, SyncProgressTab.Downloads).forEach { tab ->
            map(selectedTab = tab)
        }

        verify(bodyMapper, times(2)).invoke(
            status = any(),
            list = anyOrNull(),
            blockers = any(),
            isRootNodeReady = any(),
            rowStates = any(),
            bands = any(),
            isRetryingTransferOverQuota = any(),
            engine = anyOrNull(),
            showMoreWaiting = eq(false),
        )
    }

    @Test
    fun `test that the active and completed tabs ask for the more waiting footer`() {
        listOf(SyncProgressTab.Active, SyncProgressTab.Completed).forEach { tab ->
            map(selectedTab = tab)
        }

        verify(bodyMapper, times(2)).invoke(
            status = any(),
            list = anyOrNull(),
            blockers = any(),
            isRootNodeReady = any(),
            rowStates = any(),
            bands = any(),
            isRetryingTransferOverQuota = any(),
            engine = anyOrNull(),
            showMoreWaiting = eq(true),
        )
    }

    @Test
    fun `test that invoke exposes the mapped filtered body`() {
        val filter = SyncTransferFilter.Media(SyncMediaType.Image)
        val filteredList = list(listOf(active(entry(tag = 8)), finished(entry(tag = 2))))
        val blockers = blockers(isTransferOverQuota = true)
        val rowStates = mapOf(8 to rowState())
        val bands = mapOf(8 to 2)
        val filteredBody = SyncProgressFilteredBody(items = persistentListOf(), totalCount = 2)
        whenever(filteredBodyMapper.invoke(any(), any(), any(), any(), any())).thenReturn(filteredBody)

        val result = map(
            blockers = blockers,
            rowStates = rowStates,
            bands = bands,
            isRetryingTransferOverQuota = true,
            filter = filter,
            filteredList = filteredList,
        )

        assertThat(result.filteredBody).isSameInstanceAs(filteredBody)
        assertThat(result.filter).isEqualTo(filter)
        verify(filteredBodyMapper).invoke(
            eq(filteredList),
            eq(blockers),
            same(rowStates),
            same(bands),
            eq(true),
        )
    }

    @Test
    fun `test that invoke leaves the filtered body null without a filter`() {
        val result = map(filter = null, filteredList = list(listOf(active(entry(tag = 8)))))

        assertThat(result.filteredBody).isNull()
        verifyNoInteractions(filteredBodyMapper)
    }

    @Test
    fun `test that invoke leaves the filtered body null before the filter list arrives`() {
        val filter = SyncTransferFilter.Search("cat")

        val result = map(filter = filter, filteredList = null)

        assertThat(result.filteredBody).isNull()
        assertThat(result.filter).isEqualTo(filter)
    }

    @Test
    fun `test that invoke leaves the filtered body null while the store is not seeded`() {
        val filter = SyncTransferFilter.Search("cat")

        val result = map(filter = filter, filteredList = list(listOf(active(entry(tag = 8))), isSeeded = false))

        assertThat(result.filteredBody).isNull()
        assertThat(result.filter).isEqualTo(filter)
        verifyNoInteractions(filteredBodyMapper)
    }

    private fun map(
        status: SyncProgressStatus = status(),
        pendingList: SyncTransferList? = list(),
        completedList: SyncTransferList? = list(),
        completedBody: SyncProgressCompletedBody = SyncProgressCompletedBody.Loading,
        blockers: SyncProgressBlockers = blockers(),
        isRootNodeReady: Boolean = true,
        rowStates: Map<Int, SyncTransferRowState> = emptyMap(),
        bands: Map<Int, Int> = emptyMap(),
        isRetryingTransferOverQuota: Boolean = false,
        engine: SyncEngineState? = null,
        pauseToggle: SyncPauseToggle = SyncPauseToggle.PauseAll,
        selectedTab: SyncProgressTab = SyncProgressTab.Active,
        filter: SyncTransferFilter? = null,
        filteredList: SyncTransferList? = null,
    ): SyncProgressUiState = underTest(
        status = status,
        pendingList = pendingList,
        completedList = completedList,
        completedBody = completedBody,
        blockers = blockers,
        isRootNodeReady = isRootNodeReady,
        rowStates = rowStates,
        bands = bands,
        isRetryingTransferOverQuota = isRetryingTransferOverQuota,
        engine = engine,
        pauseToggle = pauseToggle,
        selectedTab = selectedTab,
        filter = filter,
        filteredList = filteredList,
    )

    private fun tabNames() = SyncProgressTab.entries.map { it.name }

    private fun counts(pending: Int) = SyncTransferFilterCounts(
        pending = pending,
        pendingUploads = pending,
        pendingDownloads = 0,
        completed = 2,
        byMediaType = persistentMapOf(SyncMediaType.Image to 9),
        searchUploads = 0,
        searchDownloads = 0,
    )

    private fun mapSummary(
        status: SyncProgressStatus = status(),
        store: SyncTransferStoreState?,
        speeds: SyncTransferSpeeds? = null,
    ): SyncProgressUiState = underTest(
        status = status,
        pendingList = list(),
        completedList = list(),
        completedBody = SyncProgressCompletedBody.Loading,
        blockers = blockers(),
        isRootNodeReady = true,
        rowStates = emptyMap(),
        bands = emptyMap(),
        isRetryingTransferOverQuota = false,
        store = store,
        speeds = speeds,
    )
}
