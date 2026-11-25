package mega.privacy.android.navigation.destination

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.TypeParceler
import kotlinx.serialization.Serializable
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.navigation.contract.navkey.NoSessionNavKey

/**
 * Navigation key for the viewer of Word, Excel and PowerPoint files.
 *
 * @param nodeHandle The handle of the node to show. Use -1L for a file without a MEGA node.
 * @param nodeSourceType The source of the node (cloud drive, chat, folder link, etc.)
 * @param fileName The name of the file. The extension selects the format.
 * @param localPath The path of a local copy of the file, when one exists. Null when the viewer
 *  must get the file from the node.
 * @param chatId The chat ID, when the file is opened from a chat
 * @param messageId The message ID, when the file is opened from a chat
 * @param publicLinkUrl The public file-link URL, when the file is opened from a file link
 * @param isFromZip True when the file was opened from a zip file
 * @param isExternalFile True when the file was opened from another app
 */
@Serializable
@Parcelize
@TypeParceler<NodeSourceType, NodeSourceTypeParceler>()
data class OfficeViewerNavKey(
    val nodeHandle: Long = -1L,
    val nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
    val fileName: String,
    val localPath: String? = null,
    val chatId: Long? = null,
    val messageId: Long? = null,
    val publicLinkUrl: String? = null,
    val isFromZip: Boolean = false,
    val isExternalFile: Boolean = false,
) : NoSessionNavKey.Optional, Parcelable {

    override fun toString() = "OfficeViewerNavKey(nodeHandle=$nodeHandle, " +
            "nodeSourceType=$nodeSourceType, hasLocalPath=${localPath != null}, " +
            "chatId=$chatId, messageId=$messageId, hasPublicLink=${publicLinkUrl != null}, " +
            "isFromZip=$isFromZip, isExternalFile=$isExternalFile)"
}
