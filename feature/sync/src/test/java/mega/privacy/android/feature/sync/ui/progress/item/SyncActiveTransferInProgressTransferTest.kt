package mega.privacy.android.feature.sync.ui.progress.item

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.transfer.InProgressTransfer
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.math.BigInteger

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class SyncActiveTransferInProgressTransferTest {

    @Test
    fun `test that toInProgressTransfer builds an upload when the row is an upload`() {
        val result = model(7).toInProgressTransfer()

        assertThat(result).isInstanceOf(InProgressTransfer.Upload::class.java)
        val upload = result as InProgressTransfer.Upload
        assertThat(upload.uniqueId).isEqualTo(0L)
        assertThat(upload.tag).isEqualTo(7)
        assertThat(upload.fileName).isEqualTo("IMG_7.jpg")
        assertThat(upload.localPath).isEmpty()
        assertThat(upload.priority).isEqualTo(BigInteger.ZERO)
    }

    @Test
    fun `test that toInProgressTransfer builds a download when the row is a download`() {
        val result = model(7, direction = SyncTransferDirection.Download).toInProgressTransfer()

        assertThat(result).isInstanceOf(InProgressTransfer.Download::class.java)
        assertThat((result as InProgressTransfer.Download).nodeId).isEqualTo(NodeId(-1L))
    }

    @ParameterizedTest(name = "{0} gives {1}")
    @MethodSource("statesByStatus")
    fun `test that toInProgressTransfer maps each status to the state the label helpers read`(
        status: SyncTransferStatus,
        expected: TransferState,
    ) {
        assertThat(model(1, status = status).toInProgressTransfer().state).isEqualTo(expected)
    }

    private fun statesByStatus() = listOf(
        Arguments.of(SyncTransferStatus.Starting, TransferState.STATE_ACTIVE),
        Arguments.of(SyncTransferStatus.Transferring, TransferState.STATE_ACTIVE),
        Arguments.of(SyncTransferStatus.Queued, TransferState.STATE_QUEUED),
        Arguments.of(SyncTransferStatus.Paused, TransferState.STATE_PAUSED),
        Arguments.of(SyncTransferStatus.PausedInQueue, TransferState.STATE_PAUSED),
        Arguments.of(SyncTransferStatus.Retrying, TransferState.STATE_RETRYING),
        Arguments.of(SyncTransferStatus.OutOfStorageSpace, TransferState.STATE_RETRYING),
        Arguments.of(SyncTransferStatus.OutOfTransferQuota, TransferState.STATE_RETRYING),
        Arguments.of(SyncTransferStatus.Completing, TransferState.STATE_COMPLETING),
        Arguments.of(SyncTransferStatus.Completed, TransferState.STATE_COMPLETED),
    )

    @Test
    fun `test that toInProgressTransfer marks the transfer paused when the status is paused`() {
        assertThat(model(1, status = SyncTransferStatus.Paused).toInProgressTransfer().isPaused)
            .isTrue()
        assertThat(model(1, status = SyncTransferStatus.PausedInQueue).toInProgressTransfer().isPaused)
            .isTrue()
        assertThat(model(1, isOwnPause = true).toInProgressTransfer().isPaused).isTrue()
        assertThat(model(1, isOwnPause = false).toInProgressTransfer().isPaused).isFalse()
    }

    @Test
    fun `test that toInProgressTransfer turns the per mille into a progress fraction`() {
        assertThat(model(1, progressPermille = 400).toInProgressTransfer().progress.floatValue)
            .isEqualTo(0.4f)
        assertThat(model(1, progressPermille = 1000).toInProgressTransfer().progress.floatValue)
            .isEqualTo(1f)
        assertThat(model(1, progressPermille = 0).toInProgressTransfer().progress.floatValue)
            .isEqualTo(0f)
    }

    @Test
    fun `test that toInProgressTransfer keeps the speed and the total bytes`() {
        val result = model(1, speed = 348_160L).toInProgressTransfer()

        assertThat(result.speed).isEqualTo(348_160L)
        assertThat(result.totalBytes).isEqualTo(1_048_576L)
    }

    private fun model(
        tag: Int,
        direction: SyncTransferDirection = SyncTransferDirection.Upload,
        status: SyncTransferStatus = SyncTransferStatus.Transferring,
        progressPermille: Int = 400,
        speed: Long = 4_404_019L,
        isOwnPause: Boolean = false,
    ) = SyncActiveTransferUiModel(
        tag = tag,
        fileName = "IMG_$tag.jpg",
        direction = direction,
        status = status,
        transferredBytes = 1_048_576L * progressPermille / 1000,
        totalBytes = 1_048_576L,
        progressPermille = progressPermille,
        speed = speed,
        etaSeconds = null,
        isOwnPause = isOwnPause,
        isStorageOverQuota = false,
        isTransferOverQuota = false,
        hasIssues = false,
        lastErrorCode = null,
        isDraggable = status != SyncTransferStatus.Completing,
        band = 0,
    )
}
