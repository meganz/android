package mega.privacy.android.navigation.destination

import android.os.Parcelable
import androidx.navigation3.runtime.NavKey
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.TypeParceler
import kotlinx.serialization.Serializable
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.navigation.contract.dialog.DialogNavKey
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.contract.navkey.NoNodeNavKey
import mega.privacy.android.navigation.contract.navkey.NoSessionNavKey

/**
 * Cloud drive route args.
 *
 * It is a [NoNodeNavKey] so that a folder stays reachable without a root node, which the SDK
 * cannot provide while the device is offline.
 *
 * @property nodeHandle the handle of the node to display
 * @property nodeName optional name to show as screen title
 * @property nodeSourceType the source type of the node
 * @property highlightedNodeHandle the handle of the node to highlight
 * @property highlightedNodeNames the names of the nodes to highlight
 */
@Serializable
@Parcelize
@TypeParceler<NodeSourceType, NodeSourceTypeParceler>()
data class CloudDriveNavKey(
    val nodeHandle: Long = -1L,
    val nodeName: String? = null,
    val nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
    val highlightedNodeHandle: Long? = null,
    val highlightedNodeNames: List<String>? = null,
) : NoNodeNavKey, Parcelable {
    override fun toString() = "CloudDriveNavKey(nodeHandle=$nodeHandle, " +
            "nodeSourceType=$nodeSourceType, highlightedNodeHandle=$highlightedNodeHandle, " +
            "highlightedNodeCount=${highlightedNodeNames?.size})"
}

/**
 * Shares route args. It is a [NoNodeNavKey] so that it stays reachable without a root node, which
 * the SDK cannot provide while the device is offline.
 */
@Serializable
@Parcelize
data object SharesNavKey : NoNodeNavKey, MainNavItemNavKey, Parcelable

/**
 * Offline route args
 */
@Serializable
@Parcelize
data class OfflineNavKey(
    val title: String? = null,
    val nodeId: Int = -1,
    val path: String? = null,
    val highlightedFiles: String? = null,
) : NoNodeNavKey, MainNavItemNavKey, Parcelable {
    override fun toString() = "OfflineNavKey(nodeId=$nodeId, hasPath=${path != null}, " +
            "hasHighlightedFiles=${highlightedFiles != null})"
}

/**
 * The Drive tab. It is a [NoNodeNavKey] so that it stays reachable without a root node, which the
 * SDK cannot provide while the device is offline.
 */
@Serializable
data class DriveSyncNavKey(
    val initialTabIndex: Int = DRIVE_TAB_INDEX,
    val highlightedNodeHandle: Long? = null,
) : NoNodeNavKey, MainNavItemNavKey {

    companion object {
        const val DRIVE_TAB_INDEX = 0
        const val SYNC_TAB_INDEX = 1
    }
}

/**
 * Cloud drive media discovery route args
 * @property folderId the handle of the folder to display media for
 * @property folderName the name of the folder
 * @property fromFolderLink whether the folder is from a folder link
 * @property nodeSourceType the source type of the node
 */
@Serializable
@Parcelize
@TypeParceler<NodeSourceType, NodeSourceTypeParceler>()
data class CloudDriveMediaDiscoveryNavKey(
    val folderId: Long,
    val folderName: String,
    val fromFolderLink: Boolean = false,
    val nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
) : NavKey, Parcelable {
    override fun toString() = "CloudDriveMediaDiscoveryNavKey(folderId=$folderId, " +
            "fromFolderLink=$fromFolderLink, nodeSourceType=$nodeSourceType)"
}

/**
 * Favourites route args. It is a [NoNodeNavKey] so that it stays reachable without a root node,
 * which the SDK cannot provide while the device is offline.
 */
@Serializable
data object FavouritesNavKey : NoNodeNavKey, MainNavItemNavKey

/**
 * Audio section route args. It is a [NoNodeNavKey] so that the section stays reachable without a
 * root node, which the SDK cannot provide while the device is offline. The screen is safe to show
 * in that state because it lists the audio files of the local node cache.
 */
@Serializable
data object AudioNavKey : NoNodeNavKey

/**
 * Search route args
 * @property nodeSourceType the source type of the nodes to search
 * @property parentHandle the handle of the folder to search in
 * @property folderLinkUrl the public folder link URL, only set when searching a folder link
 */
@Serializable
data class SearchNavKey(
    val nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
    val parentHandle: Long,
    val folderLinkUrl: String? = null,
) : NoSessionNavKey.Optional {
    override fun toString() = "SearchNavKey(nodeSourceType=$nodeSourceType, " +
            "parentHandle=$parentHandle, isFolderLink=${folderLinkUrl != null})"
}

/**
 * NavKey for folder link screen
 * @param uriString the uri string of the folder link
 * @param entryFolderHandle handle of a folder inside an already opened folder link to open the
 * screen at, reusing the existing folder session (e.g. opening a folder from search results);
 * pressing back on this folder leaves the screen instead of climbing to its parent
 */
@Serializable
@Parcelize
data class FolderLinkNavKey(
    val uriString: String? = null,
    val entryFolderHandle: Long? = null,
) : NoSessionNavKey.Optional, Parcelable {
    override fun toString() = "FolderLinkNavKey(entryFolderHandle=$entryFolderHandle)"
}

/**
 * NavKey for file link screen
 * @param uriString the uri string of the file link
 */
@Serializable
@Parcelize
data class FileLinkNavKey(
    val uriString: String? = null,
) : NoSessionNavKey.Optional, Parcelable {
    override fun toString() = "FileLinkNavKey()"
}
