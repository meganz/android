package mega.privacy.android.feature.sync.ui.mapper.progress

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.persistentMapOf
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedTransfer
import mega.privacy.android.feature.sync.domain.entity.progress.SyncMediaType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferFilterCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferListItem
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressFilteredItem
import mega.privacy.android.feature.sync.ui.progress.active
import mega.privacy.android.feature.sync.ui.progress.blockers
import mega.privacy.android.feature.sync.ui.progress.entry
import mega.privacy.android.feature.sync.ui.progress.finished
import mega.privacy.android.feature.sync.ui.progress.list
import mega.privacy.android.feature.sync.ui.progress.rowState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncProgressFilteredBodyMapperTest {

    private lateinit var underTest: SyncProgressFilteredBodyMapper

    private val activeMapper = mock<SyncActiveTransferUiModelMapper>()

    private val completedMapper = mock<SyncCompletedTransferUiModelMapper>()

    private val blockers = blockers(isOffline = true)

    @BeforeEach
    fun setUp() {
        whenever(activeMapper.invoke(any(), any(), any(), any(), any())).thenAnswer {
            activeModel(tag = (it.arguments[0] as SyncTransferListItem.Active).tag)
        }
        whenever(completedMapper.invoke(any())).thenAnswer {
            completedModel(tag = (it.arguments[0] as SyncCompletedTransfer).entry.tag)
        }
        underTest = SyncProgressFilteredBodyMapper(
            activeMapper = activeMapper,
            completedMapper = completedMapper,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(activeMapper, completedMapper)
    }

    @Test
    fun `test that invoke maps active and completed rows in the list order`() {
        val items = listOf(active(entry(tag = 5)), finished(entry(tag = 3)), active(entry(tag = 2)))

        val result = map(items)

        assertThat(result.items).containsExactly(
            SyncProgressFilteredItem.Active(activeModel(tag = 5)),
            SyncProgressFilteredItem.Completed(completedModel(tag = 3)),
            SyncProgressFilteredItem.Active(activeModel(tag = 2)),
        ).inOrder()
    }

    @Test
    fun `test that invoke passes the blockers to the active row mapper`() {
        val first = active(entry(tag = 7))
        val second = active(entry(tag = 4))
        val rowStates = mapOf(7 to rowState(progressPermille = 7), 4 to rowState(progressPermille = 4))
        val bands = mapOf(7 to 2, 4 to 3)

        underTest(
            list = list(listOf(first, finished(entry(tag = 1)), second)),
            blockers = blockers,
            rowStates = rowStates,
            bands = bands,
            isRetryingTransferOverQuota = true,
        )

        verify(activeMapper).invoke(eq(first), eq(rowStates.getValue(7)), eq(blockers), eq(2), eq(true))
        verify(activeMapper).invoke(eq(second), eq(rowStates.getValue(4)), eq(blockers), eq(3), eq(true))
    }

    @Test
    fun `test that invoke keeps the total count of the filter`() {
        val counts = SyncTransferFilterCounts(
            pending = 600,
            pendingUploads = 400,
            pendingDownloads = 200,
            completed = 140,
            byMediaType = persistentMapOf(SyncMediaType.Image to 740),
            searchUploads = 0,
            searchDownloads = 0,
        )
        val items = (1..500).map { active(entry(tag = it)) }

        val result = underTest(
            list = list(items, totalCount = 740, counts = counts),
            blockers = blockers,
            rowStates = items.associate { it.tag to rowState() },
            bands = items.associate { it.tag to 1 },
            isRetryingTransferOverQuota = false,
        )

        assertThat(result.items).hasSize(500)
        assertThat(result.totalCount).isEqualTo(740)
        assertThat(result.counts).isEqualTo(counts)
    }

    @Test
    fun `test that invoke returns no rows for an empty filter`() {
        val result = map(emptyList())

        assertThat(result.items).isEmpty()
        assertThat(result.totalCount).isEqualTo(0)
    }

    private fun map(items: List<SyncTransferListItem>) = underTest(
        list = list(items),
        blockers = blockers,
        rowStates = items.filterIsInstance<SyncTransferListItem.Active>().associate { it.tag to rowState() },
        bands = items.filterIsInstance<SyncTransferListItem.Active>().associate { it.tag to 1 },
        isRetryingTransferOverQuota = false,
    )

    private fun activeModel(tag: Int) = SyncActiveTransferUiModel(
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

    private fun completedModel(tag: Int) = SyncCompletedTransferUiModel(
        tag = tag,
        fileName = "IMG_$tag.jpg",
        direction = SyncTransferDirection.Download,
        location = "Camera",
        sizeBytes = 1_000L,
        finishedAtMillis = 1_727_700_000_123L,
        averageSpeed = 250L,
    )
}
