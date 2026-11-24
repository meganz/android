package mega.privacy.android.app.providers

import mega.privacy.android.domain.entity.transfer.Transfer
import mega.privacy.android.domain.entity.transfer.TransferType
import java.io.File

/**
 * Keeps the node handles of the files that [FileProviderActivity] must return for the current
 * attach, and decides which finished transfers belong to that attach.
 *
 * The transfer events include all transfers of the account, so the attach must accept only the
 * downloads that it started itself.
 */
internal class AttachDownloadTracker {

    private val pendingHandles = mutableSetOf<Long>()
    private var destinationFolder: File? = null

    /**
     * True while at least one selected file is not ready yet.
     */
    val isAttachInProgress: Boolean
        get() = pendingHandles.isNotEmpty()

    /**
     * Starts a new attach for the selected files. A previous attach is discarded.
     *
     * @param nodeHandles Handles of the selected file nodes. A duplicate handle counts as one file.
     * @param destinationFolder Folder where the attach downloads are written. A download to a
     * different folder is not part of the attach, because a different feature started it.
     */
    fun start(nodeHandles: Collection<Long>, destinationFolder: String) {
        pendingHandles.clear()
        pendingHandles.addAll(nodeHandles)
        this.destinationFolder = File(destinationFolder)
    }

    /**
     * Stops the current attach, so that no later transfer is returned.
     */
    fun cancel() {
        pendingHandles.clear()
        destinationFolder = null
    }

    /**
     * Marks a selected file as ready without a download, because a local copy is available.
     *
     * @param nodeHandle Handle of the file node.
     */
    fun onLocalFileReady(nodeHandle: Long) {
        pendingHandles.remove(nodeHandle)
    }

    /**
     * Decides what to do with a finished transfer.
     *
     * @param transfer The finished transfer.
     * @param isSuccess True if the transfer finished without an error.
     * @return [AttachDownloadResult.Ignored] if the transfer is not part of the current attach.
     */
    fun onTransferFinish(transfer: Transfer, isSuccess: Boolean): AttachDownloadResult {
        if (!isAttachDownload(transfer) || !pendingHandles.remove(transfer.nodeHandle)) {
            return AttachDownloadResult.Ignored
        }
        return if (isSuccess) AttachDownloadResult.Accepted else AttachDownloadResult.Failed
    }

    private fun isAttachDownload(transfer: Transfer): Boolean {
        val folder = destinationFolder ?: return false
        return transfer.transferType == TransferType.DOWNLOAD
                && !transfer.isStreamingTransfer
                && File(transfer.localPath).parentFile == folder
    }
}

/**
 * Result of [AttachDownloadTracker.onTransferFinish].
 */
internal enum class AttachDownloadResult {
    /**
     * The transfer is not part of the current attach.
     */
    Ignored,

    /**
     * The transfer downloaded a selected file.
     */
    Accepted,

    /**
     * The transfer of a selected file failed. The file must not be returned.
     */
    Failed,
}
