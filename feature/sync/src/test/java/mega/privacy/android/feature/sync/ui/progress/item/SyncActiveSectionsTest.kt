package mega.privacy.android.feature.sync.ui.progress.item

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedDay
import mega.privacy.android.feature.sync.domain.entity.progress.SyncCompletedTransfer
import mega.privacy.android.feature.sync.domain.entity.progress.SyncPauseAction
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncActiveTransferUiModelMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncCompletedTransferUiModelMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.SyncProgressBodyMapper
import mega.privacy.android.feature.sync.ui.mapper.progress.item.SyncItemProgressStateMapper
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.model.progress.item.SyncItemProgressTab
import mega.privacy.android.feature.sync.ui.progress.active
import mega.privacy.android.feature.sync.ui.progress.blockers
import mega.privacy.android.feature.sync.ui.progress.engine
import mega.privacy.android.feature.sync.ui.progress.entry
import mega.privacy.android.feature.sync.ui.progress.list
import mega.privacy.android.feature.sync.ui.progress.rowState
import mega.privacy.android.feature.sync.ui.progress.status
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncActiveSectionsTest {

    @Test
    fun `test that toSections puts starting transferring and completing rows in progress`() {
        val result = body(
            row(1, SyncTransferStatus.Starting),
            row(2, SyncTransferStatus.Transferring),
            row(3, SyncTransferStatus.Completing),
        ).toSections()

        assertThat(result.inProgress.map { it.tag }).containsExactly(1, 2, 3).inOrder()
        assertThat(result.queued).isEmpty()
    }

    @Test
    fun `test that toSections puts every other row in queued`() {
        val result = body(
            row(1, SyncTransferStatus.Queued),
            row(2, SyncTransferStatus.Retrying),
            row(3, SyncTransferStatus.OutOfStorageSpace),
            row(4, SyncTransferStatus.OutOfTransferQuota),
            row(5, SyncTransferStatus.Paused),
            row(6, SyncTransferStatus.PausedInQueue),
        ).toSections()

        assertThat(result.inProgress).isEmpty()
        assertThat(result.queued).hasSize(6)
    }

    @Test
    fun `test that toSections keeps the order of the list inside each section`() {
        val result = body(
            row(9, SyncTransferStatus.Transferring),
            row(4, SyncTransferStatus.Queued),
            row(5, SyncTransferStatus.Transferring),
            row(2, SyncTransferStatus.Queued),
        ).toSections()

        assertThat(result.inProgress.map { it.tag }).containsExactly(9, 5).inOrder()
        assertThat(result.queued.map { it.tag }).containsExactly(4, 2).inOrder()
    }

    @Test
    fun `test that toSections reads the footer count from the more waiting item`() {
        val result = body(
            row(1, SyncTransferStatus.Transferring),
            row(2, SyncTransferStatus.Queued),
            SyncActiveListItem.MoreWaiting(163),
        ).toSections()

        assertThat(result.moreWaiting).isEqualTo(163)
    }

    @Test
    fun `test that toSections returns no footer when the list has none`() {
        val result = body(
            row(1, SyncTransferStatus.Transferring),
            row(2, SyncTransferStatus.Queued),
        ).toSections()

        assertThat(result.moreWaiting).isEqualTo(0)
    }

    @Test
    fun `test that toSections agrees with the counts of the state mapper`() {
        val mapper = SyncItemProgressStateMapper(
            bodyMapper = SyncProgressBodyMapper(activeMapper = SyncActiveTransferUiModelMapper()),
            completedMapper = SyncCompletedTransferUiModelMapper(),
        )
        val rows = listOf(
            SyncTransferStatus.Transferring,
            SyncTransferStatus.Queued,
            SyncTransferStatus.Starting,
            SyncTransferStatus.Paused,
            SyncTransferStatus.Completing,
            SyncTransferStatus.OutOfTransferQuota,
            SyncTransferStatus.Retrying,
        ).mapIndexed { index, status ->
            active(entry(tag = index + 1, direction = SyncTransferDirection.Upload), status = status)
        }

        val state = mapper(
            title = null,
            selectedTab = SyncItemProgressTab.Active,
            status = status(pending = 40),
            engine = engine(),
            pendingList = list(rows),
            blockers = blockers(),
            isRootNodeReady = true,
            rowStates = rows.associate { it.tag to rowState(status = it.status) },
            isRetryingTransferOverQuota = false,
            completedDays = emptyList<Pair<SyncCompletedDay, List<SyncCompletedTransfer>>>(),
            issues = emptyList(),
            solvedIssues = emptyList(),
            banner = null,
            pauseAction = SyncPauseAction.Pause,
        )
        val result = (state.activeBody as SyncProgressBody.Transfers).toSections()

        assertThat(result.moreWaiting).isGreaterThan(0)
        assertThat(result.inProgress.size).isEqualTo(state.inProgressCount)
        assertThat(result.queued.size + result.moreWaiting).isEqualTo(state.queuedCount)
    }

    private fun body(vararg items: SyncActiveListItem) =
        SyncProgressBody.Transfers(items.toList().toImmutableList())

    private fun row(tag: Int, status: SyncTransferStatus) = SyncActiveListItem.Row(model(tag, status))

    private fun model(tag: Int, status: SyncTransferStatus) = SyncActiveTransferUiModel(
        tag = tag,
        fileName = "IMG_$tag.jpg",
        direction = SyncTransferDirection.Upload,
        status = status,
        transferredBytes = 1_048_576L * 400 / 1000,
        totalBytes = 1_048_576L,
        progressPermille = 400,
        speed = 4_404_019L,
        etaSeconds = null,
        isOwnPause = false,
        isStorageOverQuota = false,
        isTransferOverQuota = false,
        hasIssues = false,
        lastErrorCode = null,
        isDraggable = status != SyncTransferStatus.Completing,
        band = 0,
    )
}
