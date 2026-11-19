package mega.privacy.android.navigation.destination

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import mega.privacy.android.domain.entity.cloudexplorer.ExplorerMode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.uri.UriPath

@Serializable
sealed interface ExplorerNavKey : NavKey

/**
 * Only one of [shareUris] and [localPaths] is expected to contain items. When both do, the screen
 * uploads [localPaths] and ignores [shareUris].
 *
 * @property shareUris the uris that another app shared. File preparation drops each uri that
 * points into the app private storage.
 * @property localPaths the absolute paths of files or folders that the app created itself, for
 * example the entries extracted from a zip file. They do not go through file preparation, so only
 * in-app code must create a key with paths. Other apps cannot send this key, because it is not
 * Parcelable and MegaActivity accepts nav keys only from its non-exported alias. A folder uploads
 * with its content, and the upload message names the item count and the destination folder.
 */
@Serializable
data class ShareFilesToMegaNavKey(
    val shareUris: List<UriPath> = emptyList(),
    val localPaths: List<String> = emptyList(),
) : ExplorerNavKey {
    override fun toString() = "ShareFilesToMegaNavKey(shareUriCount=${shareUris.size}, " +
            "localPathCount=${localPaths.size})"
}

@Serializable
data class ShareTextToMegaNavKey(
    val text: String,
    val subject: String?,
    val email: String?,
) : ExplorerNavKey {
    override fun toString() =
        "ShareTextToMegaNavKey(hasSubject=${subject != null}, hasEmail=${email != null})"
}

@Serializable
data class UploadScannedDocumentNavKey(
    val uriPath: UriPath,
    val nodeSourceType: NodeSourceType,
    val hasMultipleScans: Boolean = false,
) : ExplorerNavKey {
    override fun toString() = "UploadScannedDocumentNavKey(nodeSourceType=$nodeSourceType, " +
            "hasMultipleScans=$hasMultipleScans)"
}

@Serializable
data object SelectCUFolderNavKey : ExplorerNavKey {
    const val RESULT = "SelectCUFolderNavKey::result"
}

@Serializable
data class ImportNavKey(val nodeIds: List<NodeId>) : ExplorerNavKey {
    companion object {
        const val RESULT = "ImportNavKey::result"
    }
}

@Serializable
data object ImportAlbumNavKey : ExplorerNavKey {
    const val RESULT = "ImportAlbumNavKey::result"
}

@Serializable
data class ShareFilesToChatNavKey(val chatId: Long) : ExplorerNavKey {
    companion object {
        const val RESULT = "ShareFilesToChatNavKey::result"
    }
}

@Serializable
data class AddVideoToPlaylistNavKey(val addedVideoIds: List<NodeId>) : ExplorerNavKey {
    companion object {
        const val RESULT = "AddVideoToPlaylistNavKey::result"
    }
}

/**
 * @property pinnedNodeIds The nodes already pinned to Home; the picker shows them selected and
 * disabled, and they count towards the pin limit
 */
@Serializable
data class PinToHomeNavKey(val pinnedNodeIds: List<NodeId>) : ExplorerNavKey {
    companion object {
        const val RESULT = "PinToHomeNavKey::result"
    }
}

@Serializable
data object SelectProfilePictureNavKey : ExplorerNavKey {
    const val RESULT = "SelectProfilePictureNavKey::result"
}

/**
 * Picks the Cloud drive folder that a whole archive is extracted into. Returns the picked folder's
 * [NodeId] under [RESULT].
 */
@Serializable
data object SelectZipExtractFolderNavKey : ExplorerNavKey {
    const val RESULT = "SelectZipExtractFolderNavKey::result"
}

@Serializable
data object SelectSyncFolderNavKey : ExplorerNavKey

@Serializable
data class SelectStopBackupDestinationNavKey(val folderName: String?) : ExplorerNavKey {
    override fun toString() = "SelectStopBackupDestinationNavKey()"
}

@Serializable
data class CopyNavKey(val nodeIds: List<NodeId>) : ExplorerNavKey {
    companion object {
        const val RESULT = "CopyNavKey::result"
    }
}

@Serializable
data class MoveNavKey(val nodeIds: List<NodeId>, val disabledTargetId: NodeId) : ExplorerNavKey {
    companion object {
        const val RESULT = "MoveNavKey::result"
    }
}

@Serializable
data class CopyResult(val nodeIds: List<NodeId>, val target: NodeId)

@Serializable
data class MoveResult(val nodeIds: List<NodeId>, val target: NodeId)

@Serializable
data class ImportResult(val nodeIds: List<NodeId>, val target: NodeId)

@Serializable
data class NodesExplorerNavKey(
    val nodeId: NodeId,
    val nodeSourceType: NodeSourceType,
    val explorerMode: ExplorerMode,
    val startNavKey: ExplorerNavKey,
    val shareUris: List<UriPath>?,
    val disabledNodeIds: List<NodeId> = emptyList(),
    val maxSelectableCount: Int? = null,
) : NavKey {
    override fun toString() = "NodesExplorerNavKey(nodeId=$nodeId, " +
            "nodeSourceType=$nodeSourceType, explorerMode=$explorerMode, " +
            "startNavKey=${startNavKey::class.simpleName}, shareUriCount=${shareUris?.size}, " +
            "disabledNodeIds=$disabledNodeIds)"
}