package mega.privacy.android.navigation.destination

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.TypeParceler
import kotlinx.serialization.Serializable
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.navigation.contract.navkey.NoSessionNavKey

/**
 * Navigation key for the modern Compose PDF Viewer screen.
 *
 * @param nodeHandle The handle of the node to display. Use -1L for external files (no MEGA node).
 * @param localOrExternalUri The content to open without a node lookup: a local file path, a
 *  content URI from another app or from a zip file, or an http(s) link from another app.
 *  It must never be a MEGA streaming URI, because that URI is valid only while the local HTTP
 *  server of the process that made it runs. Null when the viewer must resolve the content from
 *  the node.
 * @param nodeSourceType The source type of the node (cloud drive, chat, folder link, etc.)
 * @param mimeType The MIME type of the file
 * @param chatId The chat ID if opening from chat (optional)
 * @param messageId The message ID if opening from chat (optional)
 * @param title Optional title to display in the toolbar
 * @param isExternalFile True if the PDF was opened from an external app intent (no MEGA node)
 * @param isFromZip True if the PDF was opened from a zip file (no MEGA node)
 * @param publicLinkUrl The public file-link URL, when the PDF is opened from a file link. Used to
 *  resolve the public node for the toolbar actions, since a file-link node is not in the account.
 */
@Serializable
@Parcelize
@TypeParceler<NodeSourceType, NodeSourceTypeParceler>()
data class PdfViewerNavKey(
    val nodeHandle: Long = -1L,
    val localOrExternalUri: String? = null,
    val nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
    val mimeType: String = "application/pdf",
    val chatId: Long? = null,
    val messageId: Long? = null,
    val title: String? = null,
    val isExternalFile: Boolean = false,
    val isFromZip: Boolean = false,
    val publicLinkUrl: String? = null,
) : NoSessionNavKey.Optional, Parcelable {

    override fun toString() = "PdfViewerNavKey(nodeHandle=$nodeHandle, " +
            "hasLocalOrExternalUri=${localOrExternalUri != null}, " +
            "nodeSourceType=$nodeSourceType, mimeType=$mimeType, chatId=$chatId, " +
            "messageId=$messageId, isExternalFile=$isExternalFile, " +
            "hasPublicLink=${publicLinkUrl != null})"

    companion object {
        /**
         * Result key for node options bottom sheet results
         */
        const val RESULT = "PdfViewerNavKey:node_options_result"
    }
}
