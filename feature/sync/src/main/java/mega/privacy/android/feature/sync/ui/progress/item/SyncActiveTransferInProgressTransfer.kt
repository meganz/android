package mega.privacy.android.feature.sync.ui.progress.item

import mega.privacy.android.domain.entity.Progress
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.transfer.InProgressTransfer
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferStatus
import mega.privacy.android.feature.sync.ui.model.progress.SyncActiveTransferUiModel
import java.math.BigInteger

/**
 * The transfer the :core:transfers label helpers read. A sync row has no unique id, priority, path
 * or node. Both paused statuses set `isPaused`, because the label helpers ignore the paused state.
 */
internal fun SyncActiveTransferUiModel.toInProgressTransfer(): InProgressTransfer {
    val isPaused = isOwnPause ||
            status == SyncTransferStatus.Paused ||
            status == SyncTransferStatus.PausedInQueue
    val progress = Progress(progressPermille / 1000f)
    return when (direction) {
        SyncTransferDirection.Upload -> InProgressTransfer.Upload(
            uniqueId = 0L,
            tag = tag,
            totalBytes = totalBytes,
            isPaused = isPaused,
            fileName = fileName,
            speed = speed,
            state = status.toTransferState(),
            priority = BigInteger.ZERO,
            progress = progress,
            localPath = "",
        )

        SyncTransferDirection.Download -> InProgressTransfer.Download(
            uniqueId = 0L,
            tag = tag,
            totalBytes = totalBytes,
            isPaused = isPaused,
            fileName = fileName,
            speed = speed,
            state = status.toTransferState(),
            priority = BigInteger.ZERO,
            progress = progress,
            nodeId = NodeId(-1L),
        )
    }
}

private fun SyncTransferStatus.toTransferState(): TransferState = when (this) {
    SyncTransferStatus.Starting, SyncTransferStatus.Transferring -> TransferState.STATE_ACTIVE
    SyncTransferStatus.Queued -> TransferState.STATE_QUEUED
    SyncTransferStatus.Paused, SyncTransferStatus.PausedInQueue -> TransferState.STATE_PAUSED
    SyncTransferStatus.Retrying,
    SyncTransferStatus.OutOfStorageSpace,
    SyncTransferStatus.OutOfTransferQuota,
        -> TransferState.STATE_RETRYING

    SyncTransferStatus.Completing -> TransferState.STATE_COMPLETING
    SyncTransferStatus.Completed -> TransferState.STATE_COMPLETED
}
