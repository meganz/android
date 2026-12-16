package mega.privacy.android.navigation.destination

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import mega.privacy.android.navigation.contract.navkey.MainNavItemNavKey
import mega.privacy.android.navigation.contract.navkey.NoNodeNavKey
import mega.privacy.android.navigation.contract.navkey.NoSessionNavKey

/**
 * Rubbish bin route args. It is a [NoNodeNavKey] so that it stays reachable without a root node,
 * which the SDK cannot provide while the device is offline.
 */
@Serializable
data class RubbishBinNavKey(
    val handle: Long? = null,
    val highlightedNodeHandle: Long? = null,
) : NoNodeNavKey, MainNavItemNavKey

@Serializable
data object NotificationsNavKey : NavKey

/**
 * Opens media discovery on a folder.
 *
 * @property folderLinkUrl URL of the folder link when [isFromFolderLink] is true. The image viewer
 * and the video player need it to open the link again after a logged-out user logs in.
 */
@Serializable
data class MediaDiscoveryNavKey(
    val nodeHandle: Long,
    val nodeName: String? = null,
    val isFromFolderLink: Boolean = false,
    val folderLinkUrl: String? = null,
) : NoSessionNavKey.Optional {
    override fun toString() =
        "MediaDiscoveryNavKey(nodeHandle=$nodeHandle, isFromFolderLink=$isFromFolderLink, " +
                "hasFolderLinkUrl=${folderLinkUrl != null})"
}
