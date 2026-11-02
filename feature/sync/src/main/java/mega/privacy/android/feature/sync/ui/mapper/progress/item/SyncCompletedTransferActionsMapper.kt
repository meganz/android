package mega.privacy.android.feature.sync.ui.mapper.progress.item

import mega.privacy.android.domain.entity.transfer.CompletedTransfer
import mega.privacy.android.domain.entity.transfer.TransferState
import mega.privacy.android.domain.entity.transfer.TransferType
import mega.privacy.android.feature.sync.domain.entity.progress.SyncTransferDirection
import mega.privacy.android.feature.sync.ui.model.progress.SyncCompletedTransferUiModel
import javax.inject.Inject

/**
 * Maps a completed sync row to the [CompletedTransfer] the Transfers actions read.
 *
 * `path` holds the folder that contains the file and `originalPath` the file itself, as the
 * Transfers mapper stores them, so a download to a content URI is recognised by its folder.
 */
internal class SyncCompletedTransferActionsMapper @Inject constructor() {

    operator fun invoke(row: SyncCompletedTransferUiModel, sizeText: String) = CompletedTransfer(
        id = row.tag,
        fileName = row.fileName,
        type = when (row.direction) {
            SyncTransferDirection.Download -> TransferType.DOWNLOAD
            SyncTransferDirection.Upload -> TransferType.GENERAL_UPLOAD
        },
        state = TransferState.STATE_COMPLETED,
        size = sizeText,
        handle = row.nodeHandle,
        path = folderOf(row.path),
        displayPath = row.location.ifEmpty { null },
        // False because a sync never writes to the Offline folder, and true would send View in
        // folder of a download to Offline instead of to the content-URI download folder.
        isOffline = false,
        timestamp = row.finishedAtMillis,
        error = null,
        errorCode = null,
        originalPath = row.path,
        parentHandle = row.parentHandle,
        appData = emptyList(),
        totalBytes = row.sizeBytes,
    )

    /**
     * The SAF lookups of the Transfers actions resolve the folders after `//` one by one below the
     * tree root, and resolve any other tree URI to the root itself. A SAF sync path appends raw names
     * to the tree root with `/`, so a nested folder must be rewritten to that form. String operations
     * only, because the names are not percent-encoded.
     */
    private fun folderOf(path: String): String {
        val folder = path.substringBeforeLast('/', "")
        val root = contentTreeRootOf(folder) ?: return folder
        val relativeFolders = folder.substring(root.length).split('/').filter { it.isNotEmpty() }
        return if (relativeFolders.isEmpty()) {
            root
        } else {
            root + TREE_FOLDERS_SEPARATOR + relativeFolders.joinToString("/")
        }
    }

    private fun contentTreeRootOf(path: String): String? {
        if (!path.startsWith(CONTENT_SCHEME)) return null
        val treeStart = path.indexOf(TREE_SEGMENT).takeIf { it >= 0 } ?: return null
        val treeIdEnd = path.segmentEnd(treeStart + TREE_SEGMENT.length)
        val rootEnd = if (path.startsWith(DOCUMENT_SEGMENT, treeIdEnd)) {
            path.segmentEnd(treeIdEnd + DOCUMENT_SEGMENT.length)
        } else {
            treeIdEnd
        }
        return path.substring(0, rootEnd)
    }

    private fun String.segmentEnd(start: Int): Int =
        indexOf('/', start).let { if (it < 0) length else it }

    private companion object {
        const val CONTENT_SCHEME = "content://"
        const val TREE_SEGMENT = "/tree/"
        const val DOCUMENT_SEGMENT = "/document/"
        const val TREE_FOLDERS_SEPARATOR = "//"
    }
}
