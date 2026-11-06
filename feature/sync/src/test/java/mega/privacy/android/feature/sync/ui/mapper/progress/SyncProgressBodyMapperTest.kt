package mega.privacy.android.feature.sync.ui.mapper.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.feature.sync.domain.entity.SyncPauseReason
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEnginePauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressBlockers
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferListItem
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferRowState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.progress.active
import mega.privacy.android.feature.sync.ui.progress.blockers
import mega.privacy.android.feature.sync.ui.progress.engine
import mega.privacy.android.feature.sync.ui.progress.entry
import mega.privacy.android.feature.sync.ui.progress.list
import mega.privacy.android.feature.sync.ui.progress.rowState
import mega.privacy.android.feature.sync.ui.progress.status
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncProgressBodyMapperTest {

    private lateinit var underTest: SyncProgressBodyMapper

    private val activeMapper = mock<SyncActiveTransferUiModelMapper>()

    private val blockers = blockers()

    @BeforeEach
    fun setUp() {
        whenever(activeMapper.invoke(any(), any(), any(), any(), any())).thenAnswer {
            model(tag = (it.arguments[0] as SyncTransferListItem.Active).tag)
        }
        underTest = SyncProgressBodyMapper(activeMapper = activeMapper)
    }

    @AfterEach
    fun tearDown() {
        reset(activeMapper)
    }

    @Test
    fun `test that invoke returns Loading when the status is not seeded`() {
        val rows = rows(1, 2)

        val result = map(status = status(isSeeded = false), list = list(rows))

        assertThat(result).isEqualTo(SyncProgressBody.Loading)
        verify(activeMapper, never()).invoke(any(), any(), any(), any(), any())
    }

    @Test
    fun `test that invoke returns Loading when the list has not arrived`() {
        assertThat(map(list = null)).isEqualTo(SyncProgressBody.Loading)
    }

    @Test
    fun `test that invoke returns Loading when the store is not seeded`() {
        assertThat(map(list = list(rows(1), isSeeded = false))).isEqualTo(SyncProgressBody.Loading)
    }

    @Test
    fun `test that invoke returns Loading when the root node is not ready`() {
        assertThat(map(list = list(rows(1)), isRootNodeReady = false))
            .isEqualTo(SyncProgressBody.Loading)
    }

    @Test
    fun `test that invoke returns Transfers with one row per active item in order`() {
        val rows = rows(5, 2, 9)

        val result = map(status = status(pending = 3), list = list(rows))

        assertThat(result).isEqualTo(
            SyncProgressBody.Transfers(
                items = listOf(5, 2, 9).map { SyncActiveListItem.Row(model(tag = it)) }
                    .toImmutableList(),
            )
        )
    }

    @Test
    fun `test that invoke passes each row, its row state, its band and the blockers to the row mapper`() {
        val rows = rows(1, 2, 3)
        val rowStates = rowStatesOf(rows)
        val bands = rows.associate { it.tag to it.tag + 10 }

        map(list = list(rows), rowStates = rowStates, bands = bands)

        rows.forEach { item ->
            verify(activeMapper).invoke(
                item,
                rowStates.getValue(item.tag),
                blockers,
                bands.getValue(item.tag),
                false,
            )
        }
    }

    @Test
    fun `test that invoke fails when a row has no bands entry`() {
        val rows = rows(4)
        val rowStates = rowStatesOf(rows)

        assertThrows<NoSuchElementException> {
            map(list = list(rows), rowStates = rowStates, bands = emptyMap())
        }
    }

    @Test
    fun `test that invoke appends the more waiting footer when pending items exceed the shown rows`() {
        val result = map(status = status(pending = 250), list = list(rows(1, 2, 3, 4, 5)))

        val items = (result as SyncProgressBody.Transfers).items
        assertThat(items).hasSize(6)
        assertThat(items.last()).isEqualTo(SyncActiveListItem.MoreWaiting(245))
    }

    @Test
    fun `test that invoke adds no footer when every pending item has a row`() {
        val result = map(status = status(pending = 5), list = list(rows(1, 2, 3, 4, 5)))

        val items = (result as SyncProgressBody.Transfers).items
        assertThat(items.filterIsInstance<SyncActiveListItem.MoreWaiting>()).isEmpty()
    }

    @Test
    fun `test that invoke never returns a negative more waiting count`() {
        val result = map(status = status(pending = 1), list = list(rows(1, 2, 3)))

        val items = (result as SyncProgressBody.Transfers).items
        assertThat(items).hasSize(3)
        assertThat(items.filterIsInstance<SyncActiveListItem.MoreWaiting>()).isEmpty()
    }

    @Test
    fun `test that invoke returns Transfers in every phase when rows exist`() {
        listOf(
            SyncProgressPhase.Paused(SyncPauseCause.User),
            SyncProgressPhase.Completed,
            SyncProgressPhase.UpToDate,
            SyncProgressPhase.Checking,
        ).forEach { phase ->
            val result = map(status = status(phase = phase), list = list(rows(1)))

            assertThat(result).isInstanceOf(SyncProgressBody.Transfers::class.java)
        }
    }

    @Test
    fun `test that invoke returns Loading when the list has no rows`() {
        assertThat(map(list = list())).isEqualTo(SyncProgressBody.Loading)
    }

    @Test
    fun `test that invoke passes the retrying transfer over quota signal to the row mapper`() {
        val rows = rows(1, 2)
        val rowStates = rowStatesOf(rows)
        val bands = rows.associate { it.tag to 1 }

        map(list = list(rows), rowStates = rowStates, bands = bands, isRetryingTransferOverQuota = true)

        rows.forEach { item ->
            verify(activeMapper).invoke(item, rowStates.getValue(item.tag), blockers, 1, true)
        }
    }

    @Test
    fun `test that invoke returns NoSyncs when no sync is configured`() {
        val result = map(status = status(phase = SyncProgressPhase.NoSyncs), list = list(), engine = engine())

        assertThat(result).isEqualTo(SyncProgressBody.NoSyncs)
    }

    @Test
    fun `test that invoke returns NoSyncs even when stale rows remain`() {
        val result = map(
            status = status(phase = SyncProgressPhase.NoSyncs),
            list = list(rows(1)),
            engine = engine(),
        )

        assertThat(result).isEqualTo(SyncProgressBody.NoSyncs)
        verify(activeMapper, never()).invoke(any(), any(), any(), any(), any())
    }

    @Test
    fun `test that invoke returns Loading when the root node is not ready even if no sync is configured`() {
        val result = map(
            status = status(phase = SyncProgressPhase.NoSyncs),
            list = list(),
            isRootNodeReady = false,
            engine = engine(),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Loading)
    }

    @Test
    fun `test that invoke returns Transfers when rows exist before the engine status arrives`() {
        val result = map(list = list(rows(1, 2)), engine = null)

        assertThat(result).isInstanceOf(SyncProgressBody.Transfers::class.java)
    }

    @Test
    fun `test that invoke returns Loading without rows while the engine status is not seeded`() {
        val result = map(list = list(), engine = engine(status = SyncEngineStatus.NotSeeded))

        assertThat(result).isEqualTo(SyncProgressBody.Loading)
    }

    @Test
    fun `test that invoke still returns Transfers when rows exist in an idle phase`() {
        val result = map(
            status = status(phase = SyncProgressPhase.UpToDate),
            list = list(rows(1)),
            engine = engine(status = SyncEngineStatus.UpToDate(false)),
        )

        assertThat(result).isInstanceOf(SyncProgressBody.Transfers::class.java)
    }

    @Test
    fun `test that invoke shows the rows when every pending row is paused one by one`() {
        val rows = rows(1, 2)
        val rowStates = rows.associate {
            it.tag to rowState(status = SyncTransferStatus.Paused, isOwnPause = true)
        }

        val result = map(
            list = list(rows),
            rowStates = rowStates,
            engine = engine(
                status = SyncEngineStatus.Busy(SyncEngineWork.Syncing),
                busyWork = SyncEngineWork.Syncing,
            ),
        )

        assertThat(result).isInstanceOf(SyncProgressBody.Transfers::class.java)
    }

    @Test
    fun `test that invoke returns Paused with transfers paused when all transfers are paused`() {
        val result = map(
            status = status(pending = 12),
            list = list(),
            engine = engine(status = SyncEngineStatus.Paused(SyncEnginePauseCause.TransfersPaused)),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Paused(SyncEnginePauseCause.TransfersPaused, 12))
    }

    @Test
    fun `test that invoke returns Paused with interrupted files when a condition paused the syncs`() {
        val cause = SyncPauseCause.Condition(SyncPauseReason.NoWifi)

        val result = map(
            status = status(phase = SyncProgressPhase.Paused(cause), interrupted = 4_100),
            list = list(),
            engine = engine(status = SyncEngineStatus.Paused(SyncEnginePauseCause.Syncs(cause))),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Paused(SyncEnginePauseCause.Syncs(cause), 4_100))
    }

    @Test
    fun `test that invoke returns Paused by the user after Pause all`() {
        val cause = SyncEnginePauseCause.Syncs(SyncPauseCause.User)

        val result = map(
            status = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User), interrupted = 40),
            list = list(),
            engine = engine(status = SyncEngineStatus.Paused(cause)),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Paused(cause, 40))
    }

    @Test
    fun `test that invoke returns Paused over busy work`() {
        val result = map(
            status = status(pending = 3),
            list = list(),
            engine = engine(
                status = SyncEngineStatus.Paused(SyncEnginePauseCause.TransfersPaused),
                busyWork = SyncEngineWork.Scanning,
            ),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Paused(SyncEnginePauseCause.TransfersPaused, 3))
    }

    @Test
    fun `test that invoke returns Paused from the phase when offline outranks the pause`() {
        val cause = SyncPauseCause.Condition(SyncPauseReason.NoWifi)

        val result = map(
            status = status(phase = SyncProgressPhase.Paused(cause), interrupted = 4_100),
            list = list(),
            engine = engine(status = SyncEngineStatus.Offline),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Paused(SyncEnginePauseCause.Syncs(cause), 4_100))
    }

    @Test
    fun `test that invoke returns Paused from the phase when issues outrank the pause`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User), interrupted = 40),
            list = list(),
            engine = engine(status = SyncEngineStatus.IssuesFound(2), issueCount = 2),
        )

        assertThat(result).isEqualTo(
            SyncProgressBody.Paused(SyncEnginePauseCause.Syncs(SyncPauseCause.User), 40)
        )
    }

    @Test
    fun `test that invoke returns Busy when the engine is busy while the phase is paused`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Paused(SyncPauseCause.User), interrupted = 40),
            list = list(),
            engine = busy(SyncEngineWork.Syncing),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Busy(SyncEngineWork.Syncing))
    }

    @Test
    fun `test that invoke returns Busy scanning when the engine scans without rows`() {
        val result = map(list = list(), engine = busy(SyncEngineWork.Scanning))

        assertThat(result).isEqualTo(SyncProgressBody.Busy(SyncEngineWork.Scanning))
    }

    @Test
    fun `test that invoke returns Busy syncing when the engine syncs without rows`() {
        val result = map(list = list(), engine = busy(SyncEngineWork.Syncing))

        assertThat(result).isEqualTo(SyncProgressBody.Busy(SyncEngineWork.Syncing))
    }

    @Test
    fun `test that invoke returns Busy waiting when the engine waits without rows`() {
        val result = map(list = list(), engine = busy(SyncEngineWork.Waiting))

        assertThat(result).isEqualTo(SyncProgressBody.Busy(SyncEngineWork.Waiting))
    }

    @Test
    fun `test that invoke returns Busy transferring when only the other direction transfers`() {
        val result = map(list = list(), engine = busy(SyncEngineWork.Transferring))

        assertThat(result).isEqualTo(SyncProgressBody.Busy(SyncEngineWork.Transferring))
    }

    @Test
    fun `test that invoke returns Busy syncing when only paused rows of the other direction exist`() {
        val otherDirectionRowStates = mapOf(
            7 to rowState(status = SyncTransferStatus.Paused, isOwnPause = true),
            8 to rowState(status = SyncTransferStatus.PausedInQueue, isOwnPause = true),
        )

        val result = map(
            list = list(),
            rowStates = otherDirectionRowStates,
            bands = mapOf(7 to 1, 8 to 1),
            engine = busy(SyncEngineWork.Syncing),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Busy(SyncEngineWork.Syncing))
    }

    @Test
    fun `test that invoke keeps the busy work when issues are found`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Transferring, pending = 5),
            list = list(),
            engine = engine(
                status = SyncEngineStatus.IssuesFound(2),
                busyWork = SyncEngineWork.Syncing,
                issueCount = 2,
            ),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Busy(SyncEngineWork.Syncing))
    }

    @Test
    fun `test that invoke returns Busy over Preparing while the engine scans`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Transferring, pending = 312),
            list = list(),
            engine = busy(SyncEngineWork.Scanning),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Busy(SyncEngineWork.Scanning))
    }

    @Test
    fun `test that invoke returns Preparing when stats have pending files without rows`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Transferring, pending = 312),
            list = list(),
            engine = engine(status = SyncEngineStatus.UpToDate(false)),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Preparing(312))
    }

    @Test
    fun `test that invoke returns Completed during the completed hold`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Completed),
            list = list(),
            engine = engine(),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Completed)
    }

    @Test
    fun `test that invoke returns UpToDate when nothing is pending`() {
        val result = map(
            status = status(phase = SyncProgressPhase.UpToDate),
            list = list(),
            engine = engine(status = SyncEngineStatus.UpToDate(false)),
        )

        assertThat(result).isEqualTo(SyncProgressBody.UpToDate(isAccountFull = false))
    }

    @Test
    fun `test that invoke returns account full when up to date and storage is over quota`() {
        val result = map(
            status = status(phase = SyncProgressPhase.UpToDate),
            list = list(),
            blockers = blockers(isStorageOverQuota = true),
            engine = engine(status = SyncEngineStatus.UpToDate(true)),
        )

        assertThat(result).isEqualTo(SyncProgressBody.UpToDate(isAccountFull = true))
    }

    @Test
    fun `test that invoke returns account full from the blocker when another status falls through`() {
        val result = map(
            status = status(phase = SyncProgressPhase.UpToDate),
            list = list(),
            blockers = blockers(isOffline = true, isStorageOverQuota = true),
            engine = engine(status = SyncEngineStatus.Offline),
        )

        assertThat(result).isEqualTo(SyncProgressBody.UpToDate(isAccountFull = true))
    }

    @Test
    fun `test that invoke returns UpToDate when offline with nothing to do`() {
        val result = map(
            status = status(phase = SyncProgressPhase.UpToDate),
            list = list(),
            engine = engine(status = SyncEngineStatus.Offline, busyWork = null),
        )

        assertThat(result).isEqualTo(SyncProgressBody.UpToDate(isAccountFull = false))
    }

    @Test
    fun `test that invoke returns UpToDate when the phase is checking and the engine is idle`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Checking),
            list = list(),
            engine = engine(status = SyncEngineStatus.UpToDate(false), busyWork = null),
        )

        assertThat(result).isEqualTo(SyncProgressBody.UpToDate(isAccountFull = false))
    }

    @Test
    fun `test that invoke adds no more waiting footer when showMoreWaiting is false`() {
        val rows = rows(1, 2, 3, 4, 5)

        val result = underTest(
            status = status(pending = 250),
            list = list(rows),
            blockers = blockers,
            isRootNodeReady = true,
            rowStates = rowStatesOf(rows),
            bands = rows.associate { it.tag to 1 },
            isRetryingTransferOverQuota = false,
            showMoreWaiting = false,
        )

        assertThat((result as SyncProgressBody.Transfers).items)
            .containsExactlyElementsIn(listOf(1, 2, 3, 4, 5).map { SyncActiveListItem.Row(model(tag = it)) })
            .inOrder()
    }

    @Test
    fun `test that invoke keeps the more waiting footer by default`() {
        val rows = rows(1, 2, 3, 4, 5)

        val result = underTest(
            status = status(pending = 250),
            list = list(rows),
            blockers = blockers,
            isRootNodeReady = true,
            rowStates = rowStatesOf(rows),
            bands = rows.associate { it.tag to 1 },
            isRetryingTransferOverQuota = false,
        )

        assertThat((result as SyncProgressBody.Transfers).items.last())
            .isEqualTo(SyncActiveListItem.MoreWaiting(245))
    }

    @Test
    fun `test that invoke appends the more waiting footer from the remaining items when the stats report more pending items`() {
        val result = map(status = status(pending = 250, remaining = 40), list = list(rows(1, 2, 3, 4, 5)))

        val items = (result as SyncProgressBody.Transfers).items
        assertThat(items).hasSize(6)
        assertThat(items.last()).isEqualTo(SyncActiveListItem.MoreWaiting(35))
    }

    @Test
    fun `test that invoke adds no footer when the remaining items fit the shown rows`() {
        val result = map(status = status(pending = 250, remaining = 3), list = list(rows(1, 2, 3, 4, 5)))

        val items = (result as SyncProgressBody.Transfers).items
        assertThat(items).hasSize(5)
        assertThat(items.filterIsInstance<SyncActiveListItem.MoreWaiting>()).isEmpty()
    }

    @Test
    fun `test that invoke omits the MoreWaiting footer when the remaining files are finishing`() {
        val result = map(status = status(pending = 8, remaining = 8, finishing = 4), list = list(rows(1, 2, 3, 4)))

        val items = (result as SyncProgressBody.Transfers).items
        assertThat(items).hasSize(4)
        assertThat(items.filterIsInstance<SyncActiveListItem.MoreWaiting>()).isEmpty()
    }

    @Test
    fun `test that invoke counts MoreWaiting when files remain beyond the finishing ones`() {
        val result = map(
            status = status(pending = 50, remaining = 50, finishing = 4),
            list = list(rows(1, 2, 3, 4, 5, 6, 7, 8)),
        )

        val items = (result as SyncProgressBody.Transfers).items
        assertThat(items.last()).isEqualTo(SyncActiveListItem.MoreWaiting(38))
    }

    @Test
    fun `test that invoke returns Preparing with the remaining items when the stats report more pending items`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Transferring, pending = 312, remaining = 40),
            list = list(),
            engine = engine(status = SyncEngineStatus.UpToDate(false)),
        )

        assertThat(result).isEqualTo(SyncProgressBody.Preparing(40))
    }

    @Test
    fun `test that invoke falls through Preparing when no file remains`() {
        val result = map(
            status = status(phase = SyncProgressPhase.Transferring, pending = 2, remaining = 0),
            list = list(),
            engine = engine(status = SyncEngineStatus.UpToDate(false)),
        )

        assertThat(result).isEqualTo(SyncProgressBody.UpToDate(isAccountFull = false))
    }

    private fun busy(work: SyncEngineWork) =
        engine(status = SyncEngineStatus.Busy(work), busyWork = work)

    private fun map(
        status: SyncProgressStatus = status(),
        list: SyncTransferList?,
        isRootNodeReady: Boolean = true,
        rowStates: Map<Int, SyncTransferRowState>? = null,
        bands: Map<Int, Int>? = null,
        isRetryingTransferOverQuota: Boolean = false,
        blockers: SyncProgressBlockers = this.blockers,
        engine: SyncEngineState? = null,
    ): SyncProgressBody {
        val rows = list?.items?.filterIsInstance<SyncTransferListItem.Active>().orEmpty()
        return underTest(
            status = status,
            list = list,
            blockers = blockers,
            isRootNodeReady = isRootNodeReady,
            rowStates = rowStates ?: rowStatesOf(rows),
            bands = bands ?: rows.associate { it.tag to 1 },
            isRetryingTransferOverQuota = isRetryingTransferOverQuota,
            engine = engine,
        )
    }

    private fun rows(vararg tags: Int) = tags.map { active(entry(tag = it)) }

    private fun rowStatesOf(rows: List<SyncTransferListItem.Active>) =
        rows.associate { it.tag to rowState(progressPermille = it.tag) }

    private fun model(tag: Int) = SyncActiveTransferUiModel(
        tag = tag,
        fileName = "IMG_$tag.jpg",
        direction = SyncTransferDirection.Upload,
        status = SyncTransferStatus.Transferring,
        transferredBytes = 400L,
        totalBytes = 1_000L,
        progressPermille = 400,
        speed = 100L,
        etaSeconds = null,
        isOwnPause = false,
        isStorageOverQuota = false,
        isTransferOverQuota = false,
        hasIssues = false,
        lastErrorCode = null,
        isDraggable = true,
        band = 1,
    )
}
