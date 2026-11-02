package mega.privacy.android.feature.sync.ui.mapper.progress.item

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferEntry
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SyncCompletedTransferActionsMapperTest {

    private lateinit var underTest: SyncCompletedTransferActionsMapper

    @BeforeEach
    fun setUp() {
        underTest = SyncCompletedTransferActionsMapper()
    }

    @Test
    fun `test that invoke returns a content uri download when a download has a content uri path`() {
        val path = "content://tree/1/document/1/IMG_1.jpg"

        val result = underTest(
            row(direction = SyncTransferDirection.Download, path = path),
            SIZE_TEXT,
        )

        assertThat(result.type).isEqualTo(TransferType.DOWNLOAD)
        assertThat(result.isOffline).isFalse()
        assertThat(result.isContentUriDownload).isTrue()
        assertThat(result.path).isEqualTo("content://tree/1/document/1")
        assertThat(result.originalPath).isEqualTo(path)
    }

    @Test
    fun `test that invoke returns a general upload when the row is an upload`() {
        val result = underTest(row(direction = SyncTransferDirection.Upload), SIZE_TEXT)

        assertThat(result.type).isEqualTo(TransferType.GENERAL_UPLOAD)
        assertThat(result.type.isUploadType()).isTrue()
        assertThat(result.state).isEqualTo(TransferState.STATE_COMPLETED)
    }

    @Test
    fun `test that invoke returns the folder as path when the download path is absolute`() {
        val path = "/storage/emulated/0/Sync/a/IMG_1.jpg"

        val result = underTest(
            row(direction = SyncTransferDirection.Download, path = path),
            SIZE_TEXT,
        )

        assertThat(result.path).isEqualTo("/storage/emulated/0/Sync/a")
        assertThat(result.originalPath).isEqualTo(path)
        assertThat(result.isContentUriDownload).isFalse()
    }

    @Test
    fun `test that invoke returns an empty path when the row has no path`() {
        val result = underTest(
            row(direction = SyncTransferDirection.Download, path = ""),
            SIZE_TEXT,
        )

        assertThat(result.path).isEmpty()
        assertThat(result.originalPath).isEmpty()
    }

    @Test
    fun `test that invoke copies the handles and the finish time`() {
        val known = underTest(
            row(tag = 42, nodeHandle = 1234L, parentHandle = 5678L, sizeBytes = 2_048L),
            SIZE_TEXT,
        )
        val unknown = underTest(row(), SIZE_TEXT)

        assertThat(known.handle).isEqualTo(1234L)
        assertThat(known.parentHandle).isEqualTo(5678L)
        assertThat(known.timestamp).isEqualTo(FINISHED_AT_MILLIS)
        assertThat(known.totalBytes).isEqualTo(2_048L)
        assertThat(known.size).isEqualTo(SIZE_TEXT)
        assertThat(known.id).isEqualTo(42)
        assertThat(known.appData).isEmpty()
        assertThat(unknown.handle).isEqualTo(SyncTransferEntry.NO_HANDLE)
        assertThat(unknown.parentHandle).isEqualTo(SyncTransferEntry.NO_HANDLE)
    }

    @Test
    fun `test that invoke does not decode a path with percent characters`() {
        val root = "content://tree/1/document/1"
        val folder = "a%20b #c?d"

        val result = underTest(
            row(direction = SyncTransferDirection.Download, path = "$root/$folder/IMG 1%41.jpg"),
            SIZE_TEXT,
        )

        assertThat(result.path).isEqualTo("$root//$folder")
    }

    @Test
    fun `test that invoke returns the tree root and the folder after a double slash when a saf download is nested`() {
        val result = underTest(
            row(direction = SyncTransferDirection.Download, path = "$SAF_TREE_ROOT/a/IMG_1.jpg"),
            SIZE_TEXT,
        )

        assertThat(result.path).isEqualTo("$SAF_TREE_ROOT//a")
        assertThat(result.isContentUriDownload).isTrue()
    }

    @Test
    fun `test that invoke returns every folder after the double slash when a saf download is two levels deep`() {
        val result = underTest(
            row(direction = SyncTransferDirection.Download, path = "$SAF_TREE_ROOT/a/b/IMG_1.jpg"),
            SIZE_TEXT,
        )

        assertThat(result.path).isEqualTo("$SAF_TREE_ROOT//a/b")
    }

    @Test
    fun `test that invoke returns the tree root after its document id when a saf download is nested`() {
        val root = "$SAF_TREE_ROOT/document/primary%3ASync"

        val result = underTest(
            row(direction = SyncTransferDirection.Download, path = "$root/a/IMG_1.jpg"),
            SIZE_TEXT,
        )

        assertThat(result.path).isEqualTo("$root//a")
    }

    @Test
    fun `test that invoke returns the tree root when a saf download is in the sync root`() {
        val result = underTest(
            row(direction = SyncTransferDirection.Download, path = "$SAF_TREE_ROOT/IMG_1.jpg"),
            SIZE_TEXT,
        )

        assertThat(result.path).isEqualTo(SAF_TREE_ROOT)
    }

    @Test
    fun `test that invoke does not add a double slash when a plain download is nested`() {
        val result = underTest(
            row(
                direction = SyncTransferDirection.Download,
                path = "/storage/emulated/0/Sync/a/b/IMG_1.jpg",
            ),
            SIZE_TEXT,
        )

        assertThat(result.path).isEqualTo("/storage/emulated/0/Sync/a/b")
    }

    private fun row(
        tag: Int = 5,
        direction: SyncTransferDirection = SyncTransferDirection.Upload,
        path: String = "/storage/emulated/0/Sync/IMG_1.jpg",
        nodeHandle: Long = SyncTransferEntry.NO_HANDLE,
        parentHandle: Long = SyncTransferEntry.NO_HANDLE,
        sizeBytes: Long = 1_024L,
    ) = SyncCompletedTransferUiModel(
        tag = tag,
        fileName = "IMG_1.jpg",
        direction = direction,
        location = "Sync",
        sizeBytes = sizeBytes,
        finishedAtMillis = FINISHED_AT_MILLIS,
        averageSpeed = 0L,
        path = path,
        nodeHandle = nodeHandle,
        parentHandle = parentHandle,
    )

    private companion object {
        const val SIZE_TEXT = "2 KB"
        const val FINISHED_AT_MILLIS = 1_760_538_420_000L
        const val SAF_TREE_ROOT =
            "content://com.android.externalstorage.documents/tree/primary%3ASync"
    }
}
