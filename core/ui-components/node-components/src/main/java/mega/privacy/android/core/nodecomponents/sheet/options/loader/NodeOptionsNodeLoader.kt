package mega.privacy.android.core.nodecomponents.sheet.options.loader

import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategy
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode

/**
 * Loads the node that the node options sheet shows, for the sources in [supportedSourceTypes].
 */
interface NodeOptionsNodeLoader : NodeSourceStrategy {

    /**
     * Loads the node for [request].
     *
     * @return the node, or null when the node cannot be found. This function must not throw.
     */
    suspend fun load(request: NodeOptionsNodeRequest): NodeOptionsNode?
}

/**
 * The data that a [NodeOptionsNodeLoader] can use to load the node of the node options sheet.
 *
 * @property nodeId The id of the node
 * @property chatId The id of the chat that contains the node, for a chat attachment
 * @property msgId The id of the message that contains the node, for a chat attachment
 * @property publicLinkUrl The public link of the node, for a file link
 * @property localFilePath The local path of the file, for a file in a zip file
 * @property serializedData The serialized node, for a folder link
 * @property zipFilePath The path of the zip file, for an entry in the zip browser
 * @property zipEntryPath The path of the entry inside the zip file, for an entry in the zip browser
 * @property excludeSensitives True so that a folder's child counts leave sensitive (hidden)
 * children out, which matches the list the sheet was opened from
 */
data class NodeOptionsNodeRequest(
    val nodeId: NodeId,
    val chatId: Long?,
    val msgId: Long?,
    val publicLinkUrl: String?,
    val localFilePath: String?,
    val serializedData: String?,
    val zipFilePath: String? = null,
    val zipEntryPath: String? = null,
    val excludeSensitives: Boolean = false,
)

/**
 * The node that the node options sheet shows.
 *
 * @property node The loaded node
 * @property isOwnedByAnotherUser True when the node is a chat attachment from another user. The
 * sheet hides Info for this node, because Info requires that the current user owns the node.
 */
data class NodeOptionsNode(
    val node: TypedNode,
    val isOwnedByAnotherUser: Boolean,
)
