package mega.privacy.android.app.providers

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.entity.transfer.TransferType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AttachDownloadTrackerTest {

    private lateinit var underTest: AttachDownloadTracker

    @BeforeEach
    fun setUp() {
        underTest = AttachDownloadTracker()
    }

    @Test
    fun `test that onTransferFinish ignores a download when no attach is in progress`() {
        val result = underTest.finishDownload(nodeHandle = SELECTED_HANDLE)

        assertThat(result).isEqualTo(AttachDownloadResult.Ignored)
        assertThat(underTest.isAttachInProgress).isFalse()
    }

    @Test
    fun `test that onTransferFinish ignores a download of a node that is not selected`() {
        underTest.start(listOf(SELECTED_HANDLE, OTHER_SELECTED_HANDLE), DESTINATION_FOLDER)

        val result = underTest.finishDownload(nodeHandle = UNRELATED_HANDLE)

        assertThat(result).isEqualTo(AttachDownloadResult.Ignored)
        assertThat(underTest.isAttachInProgress).isTrue()
    }

    @Test
    fun `test that onTransferFinish accepts a successful download of a selected node`() {
        underTest.start(listOf(SELECTED_HANDLE), DESTINATION_FOLDER)

        val result = underTest.finishDownload(nodeHandle = SELECTED_HANDLE)

        assertThat(result).isEqualTo(AttachDownloadResult.Accepted)
        assertThat(underTest.isAttachInProgress).isFalse()
    }

    @Test
    fun `test that onTransferFinish accepts a download when the destination folder ends with a separator`() {
        underTest.start(listOf(SELECTED_HANDLE), "$DESTINATION_FOLDER/")

        val result = underTest.finishDownload(nodeHandle = SELECTED_HANDLE)

        assertThat(result).isEqualTo(AttachDownloadResult.Accepted)
    }

    @Test
    fun `test that onTransferFinish ignores a download of a selected node to a different folder`() {
        underTest.start(listOf(SELECTED_HANDLE), DESTINATION_FOLDER)

        val result = underTest.finishDownload(
            nodeHandle = SELECTED_HANDLE,
            localPath = "$OTHER_FOLDER/$FILE_NAME",
        )

        assertThat(result).isEqualTo(AttachDownloadResult.Ignored)
        assertThat(underTest.isAttachInProgress).isTrue()
    }

    @Test
    fun `test that onTransferFinish keeps the attach in progress until all selected nodes finish`() {
        underTest.start(listOf(SELECTED_HANDLE, OTHER_SELECTED_HANDLE), DESTINATION_FOLDER)

        underTest.finishDownload(nodeHandle = SELECTED_HANDLE)

        assertThat(underTest.isAttachInProgress).isTrue()
        assertThat(underTest.finishDownload(nodeHandle = OTHER_SELECTED_HANDLE))
            .isEqualTo(AttachDownloadResult.Accepted)
        assertThat(underTest.isAttachInProgress).isFalse()
    }

    @Test
    fun `test that onTransferFinish ignores a streaming transfer of a selected node`() {
        underTest.start(listOf(SELECTED_HANDLE), DESTINATION_FOLDER)

        val result = underTest.finishDownload(nodeHandle = SELECTED_HANDLE, isStreaming = true)

        assertThat(result).isEqualTo(AttachDownloadResult.Ignored)
        assertThat(underTest.isAttachInProgress).isTrue()
    }

    @Test
    fun `test that onTransferFinish ignores an upload of a selected node`() {
        underTest.start(listOf(SELECTED_HANDLE), DESTINATION_FOLDER)

        val result = underTest.finishDownload(
            nodeHandle = SELECTED_HANDLE,
            type = TransferType.GENERAL_UPLOAD,
        )

        assertThat(result).isEqualTo(AttachDownloadResult.Ignored)
        assertThat(underTest.isAttachInProgress).isTrue()
    }

    @Test
    fun `test that onTransferFinish returns Failed when the download of a selected node fails`() {
        underTest.start(listOf(SELECTED_HANDLE), DESTINATION_FOLDER)

        val result = underTest.finishDownload(nodeHandle = SELECTED_HANDLE, isSuccess = false)

        assertThat(result).isEqualTo(AttachDownloadResult.Failed)
        assertThat(underTest.isAttachInProgress).isFalse()
    }

    @Test
    fun `test that onTransferFinish ignores a second download of the same node`() {
        underTest.start(listOf(SELECTED_HANDLE, OTHER_SELECTED_HANDLE), DESTINATION_FOLDER)
        underTest.finishDownload(nodeHandle = SELECTED_HANDLE)

        val result = underTest.finishDownload(nodeHandle = SELECTED_HANDLE)

        assertThat(result).isEqualTo(AttachDownloadResult.Ignored)
        assertThat(underTest.isAttachInProgress).isTrue()
    }

    @Test
    fun `test that onTransferFinish ignores a download of a node that has a local copy`() {
        underTest.start(listOf(SELECTED_HANDLE, OTHER_SELECTED_HANDLE), DESTINATION_FOLDER)

        underTest.onLocalFileReady(SELECTED_HANDLE)

        assertThat(underTest.finishDownload(nodeHandle = SELECTED_HANDLE))
            .isEqualTo(AttachDownloadResult.Ignored)
        assertThat(underTest.isAttachInProgress).isTrue()
    }

    @Test
    fun `test that start counts a duplicate handle as one file`() {
        underTest.start(listOf(SELECTED_HANDLE, SELECTED_HANDLE), DESTINATION_FOLDER)

        underTest.onLocalFileReady(SELECTED_HANDLE)

        assertThat(underTest.isAttachInProgress).isFalse()
    }

    @Test
    fun `test that onTransferFinish ignores a download of a selected node when the attach is cancelled`() {
        underTest.start(listOf(SELECTED_HANDLE), DESTINATION_FOLDER)
        underTest.cancel()

        val result = underTest.finishDownload(nodeHandle = SELECTED_HANDLE)

        assertThat(result).isEqualTo(AttachDownloadResult.Ignored)
        assertThat(underTest.isAttachInProgress).isFalse()
    }

    @Test
    fun `test that start discards the nodes of the previous attach`() {
        underTest.start(listOf(SELECTED_HANDLE), DESTINATION_FOLDER)
        underTest.start(listOf(OTHER_SELECTED_HANDLE), DESTINATION_FOLDER)

        assertThat(underTest.finishDownload(nodeHandle = SELECTED_HANDLE))
            .isEqualTo(AttachDownloadResult.Ignored)
        assertThat(underTest.finishDownload(nodeHandle = OTHER_SELECTED_HANDLE))
            .isEqualTo(AttachDownloadResult.Accepted)
    }

    private fun AttachDownloadTracker.finishDownload(
        nodeHandle: Long,
        type: TransferType = TransferType.DOWNLOAD,
        isStreaming: Boolean = false,
        localPath: String = "$DESTINATION_FOLDER/$FILE_NAME",
        isSuccess: Boolean = true,
    ): AttachDownloadResult {
        val transfer = mock<Transfer> {
            on { this.nodeHandle } doReturn nodeHandle
            on { transferType } doReturn type
            on { isStreamingTransfer } doReturn isStreaming
            on { this.localPath } doReturn localPath
        }
        return onTransferFinish(transfer = transfer, isSuccess = isSuccess)
    }

    companion object {
        private const val SELECTED_HANDLE = 1L
        private const val OTHER_SELECTED_HANDLE = 2L
        private const val UNRELATED_HANDLE = 3L
        private const val DESTINATION_FOLDER = "/storage/cache"
        private const val OTHER_FOLDER = "/storage/Download"
        private const val FILE_NAME = "file.pdf"
    }
}
