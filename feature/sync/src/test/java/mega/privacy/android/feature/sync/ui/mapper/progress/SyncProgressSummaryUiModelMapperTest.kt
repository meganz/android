package mega.privacy.android.feature.sync.ui.mapper.progress

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseCause
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressPhase
import mega.privacy.android.feature.sync.domain.entity.progress.SyncProgressStatus
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferBatchProgress
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferCounts
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferSpeeds
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStoreState
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressSummaryUiModel
import mega.privacy.android.feature.sync.ui.progress.completed
import mega.privacy.android.feature.sync.ui.progress.counts
import mega.privacy.android.feature.sync.ui.progress.status
import mega.privacy.android.feature.sync.ui.progress.store
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SyncProgressSummaryUiModelMapperTest {

    private lateinit var underTest: SyncProgressSummaryUiModelMapper

    @BeforeEach
    fun setUp() {
        underTest = SyncProgressSummaryUiModelMapper()
    }

    @Test
    fun `test that invoke returns null when the status is not seeded`() {
        assertThat(map(status = status(isSeeded = false))).isNull()
    }

    @Test
    fun `test that invoke returns null when the store is not seeded`() {
        assertThat(map(store = store(isSeeded = false))).isNull()
    }

    @Test
    fun `test that invoke returns an unknown percent when the fraction is unknown`() {
        val result = map(status = status(fraction = null))

        assertThat(result).isNotNull()
        assertThat(result?.percent).isNull()
    }

    @Test
    fun `test that invoke floors the percent`() {
        assertThat(map(status = status(fraction = 0.579f))?.percent).isEqualTo(57)
    }

    @Test
    fun `test that invoke caps the percent at 99 while files are left`() {
        assertThat(map(status = status(fraction = 0.996f))?.percent).isEqualTo(99)
        assertThat(
            map(status = status(phase = SyncProgressPhase.Transferring, fraction = 1f))?.percent
        ).isEqualTo(99)
    }

    @Test
    fun `test that invoke returns 0 at the start of a determinate run`() {
        assertThat(map(status = status(fraction = 0f))?.percent).isEqualTo(0)
    }

    @Test
    fun `test that invoke returns 100 when completed`() {
        val status = status(phase = SyncProgressPhase.Completed, fraction = null)

        assertThat(map(status = status)?.percent).isEqualTo(100)
    }

    @Test
    fun `test that invoke returns the batch progress from the counters`() {
        val result = map(store = store(counts = counts(batchUp = 3 to 2)))

        assertThat(result?.batchProgress).isEqualTo(SyncTransferBatchProgress(current = 2, total = 3))
    }

    @Test
    fun `test that invoke returns no batch progress while the batch is empty`() {
        val result = map(store = store(counts = SyncTransferCounts.Empty))

        assertThat(result?.batchProgress).isNull()
    }

    @Test
    fun `test that invoke returns the lowered batch after clear all removed evicted completions`() {
        val counts = counts(lifetimeUp = 500 to 500, batchUp = 500 to 500)

        val result = map(store = store(counts = counts))

        assertThat(result?.batchProgress).isEqualTo(SyncTransferBatchProgress(current = 1, total = 500))
    }

    @Test
    fun `test that invoke keeps the episode percent when the counter is absent`() {
        val result = map(
            status = status(pending = 312, fraction = 0.4f),
            store = store(counts = SyncTransferCounts.Empty),
        )

        assertThat(result?.percent).isEqualTo(40)
        assertThat(result?.batchProgress).isNull()
    }

    @Test
    fun `test that invoke keeps the counter when the episode percent is unknown`() {
        val result = map(
            status = status(fraction = null),
            store = store(counts = counts(batchUp = 3 to 3)),
        )

        assertThat(result?.percent).isNull()
        assertThat(result?.batchProgress).isEqualTo(SyncTransferBatchProgress(current = 1, total = 3))
    }

    @Test
    fun `test that invoke keeps the percent and drops the pill after Pause all`() {
        val result = map(
            status = status(
                phase = SyncProgressPhase.Paused(SyncPauseCause.User),
                interrupted = 40,
                fraction = 0.4f,
            ),
            store = store(counts = SyncTransferCounts.Empty),
            speeds = SyncTransferSpeeds(uploadSpeed = null, downloadSpeed = null),
        )

        assertThat(result).isEqualTo(
            SyncProgressSummaryUiModel(
                percent = 40,
                batchProgress = null,
                batchArrow = null,
                uploadSpeed = null,
                downloadSpeed = null,
            )
        )
    }

    @Test
    fun `test that invoke takes the upload and download speeds`() {
        val result = map(
            store = store(counts = counts(lifetimeUp = 2 to 1, lifetimeDown = 1 to 1)),
            speeds = SyncTransferSpeeds(uploadSpeed = 1_572_864L, downloadSpeed = 348_160L),
        )

        assertThat(result?.uploadSpeed).isEqualTo(1_572_864L)
        assertThat(result?.downloadSpeed).isEqualTo(348_160L)
    }

    @Test
    fun `test that invoke hides a speed while its direction has no pending transfer`() {
        val result = map(
            store = store(counts = counts(lifetimeUp = 4 to 2, lifetimeDown = 3 to 0)),
            speeds = SyncTransferSpeeds(uploadSpeed = 500L, downloadSpeed = 300L),
        )

        assertThat(result?.uploadSpeed).isEqualTo(500L)
        assertThat(result?.downloadSpeed).isNull()
    }

    @Test
    fun `test that invoke hides the upload speed while only downloads are pending`() {
        val result = map(
            store = store(counts = counts(lifetimeUp = 4 to 0, lifetimeDown = 3 to 2)),
            speeds = SyncTransferSpeeds(uploadSpeed = 500L, downloadSpeed = 300L),
        )

        assertThat(result?.uploadSpeed).isNull()
        assertThat(result?.downloadSpeed).isEqualTo(300L)
    }

    @Test
    fun `test that invoke hides both speeds before the speeds arrive`() {
        val result = map(
            store = store(counts = counts(lifetimeUp = 2 to 2)),
            speeds = null,
        )

        assertThat(result).isNotNull()
        assertThat(result?.uploadSpeed).isNull()
        assertThat(result?.downloadSpeed).isNull()
    }

    @Test
    fun `test that invoke returns the upload arrow while an upload is pending`() {
        val result = map(store = store(counts = counts(batchUp = 2 to 1, batchDown = 2 to 1)))

        assertThat(result?.batchArrow).isEqualTo(SyncTransferDirection.Upload)
    }

    @Test
    fun `test that invoke returns the download arrow while only a download is pending`() {
        val result = map(store = store(counts = counts(batchUp = 2 to 0, batchDown = 1 to 1)))

        assertThat(result?.batchArrow).isEqualTo(SyncTransferDirection.Download)
    }

    @Test
    fun `test that invoke returns the newest completed direction when nothing is pending`() {
        val store = store(
            counts = SyncTransferCounts.Empty,
            completed = listOf(
                completed(tag = 9, direction = SyncTransferDirection.Download),
                completed(tag = 3, direction = SyncTransferDirection.Upload),
            ),
        )

        assertThat(map(store = store)?.batchArrow).isEqualTo(SyncTransferDirection.Download)
    }

    @Test
    fun `test that invoke returns no arrow when nothing is pending or completed`() {
        val result = map(store = store(counts = SyncTransferCounts.Empty, completed = emptyList()))

        assertThat(result).isNotNull()
        assertThat(result?.batchArrow).isNull()
    }

    private fun map(
        status: SyncProgressStatus = status(),
        store: SyncTransferStoreState = store(),
        speeds: SyncTransferSpeeds? = null,
    ) = underTest(status = status, store = store, speeds = speeds)
}
