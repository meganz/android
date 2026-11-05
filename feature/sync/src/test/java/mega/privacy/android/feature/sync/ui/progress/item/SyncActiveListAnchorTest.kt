package mega.privacy.android.feature.sync.ui.progress.item

import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toImmutableList
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveListItem
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncActiveListAnchorTest {

    @Test
    fun `test that readingAnchor returns null when the first visible row stays in its group`() {
        val previous = sections((1..10).map { row(it) })
        val current = sections((3..10).map { row(it) })

        assertThat(current.readingAnchor(previous, visibleKeys = listOf(5, 6, 7))).isNull()
    }

    @Test
    fun `test that readingAnchor returns the next visible row when the first visible row finished`() {
        val previous = sections((1..10).map { row(it) })
        val current = sections((1..10).filter { it != 5 }.map { row(it) })

        // Header, then rows 1 to 4, then row 6.
        assertThat(current.readingAnchor(previous, visibleKeys = listOf(5, 6, 7))).isEqualTo(5)
    }

    @Test
    fun `test that readingAnchor skips a row that moved to the completing band`() {
        val previous = sections((1..10).map { row(it) })
        val current = sections(
            listOf(row(5, SyncTransferStatus.Completing)) + (1..10).filter { it != 5 }.map { row(it) }
        )

        // Header, then row 5, then rows 1 to 4, then row 6.
        assertThat(current.readingAnchor(previous, visibleKeys = listOf(5, 6, 7))).isEqualTo(6)
    }

    @Test
    fun `test that readingAnchor skips a row that moved from queued to in progress`() {
        val previous = sections(
            (1..3).map { row(it) } + (4..10).map { row(it, SyncTransferStatus.Queued) }
        )
        val current = sections(
            (1..3).map { row(it) } + row(5) +
                (4..10).filter { it != 5 }.map { row(it, SyncTransferStatus.Queued) }
        )

        // Header, rows 1 to 3 and 5, the queued header, row 4, then row 6.
        assertThat(current.readingAnchor(previous, visibleKeys = listOf(5, 6, 7))).isEqualTo(7)
    }

    @Test
    fun `test that readingAnchor returns null when no visible row stays in its group`() {
        val previous = sections((1..10).map { row(it) })
        val current = sections((1..10).filter { it !in 5..7 }.map { row(it) })

        assertThat(current.readingAnchor(previous, visibleKeys = listOf(5, 6, 7))).isNull()
    }

    private fun sections(items: List<SyncActiveListItem>) =
        SyncProgressBody.Transfers(items.toImmutableList()).toSections()

    private fun row(tag: Int, status: SyncTransferStatus = SyncTransferStatus.Transferring) =
        SyncActiveListItem.Row(
            SyncActiveTransferUiModel(
                tag = tag,
                fileName = "IMG_$tag.jpg",
                direction = SyncTransferDirection.Upload,
                status = status,
                transferredBytes = 0L,
                totalBytes = 1_048_576L,
                progressPermille = 0,
                speed = 0L,
                etaSeconds = null,
                isOwnPause = false,
                isStorageOverQuota = false,
                isTransferOverQuota = false,
                hasIssues = false,
                lastErrorCode = null,
                isDraggable = status != SyncTransferStatus.Completing,
                band = if (status == SyncTransferStatus.Completing) 0 else 1,
            )
        )
}
