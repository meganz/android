package mega.privacy.android.domain.repository

import mega.privacy.android.domain.entity.FolderInfo
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.folderlink.FetchNodeRequestResult
import mega.privacy.android.domain.entity.folderlink.FolderLoginStatus
import mega.privacy.android.domain.entity.node.FolderChildInfo
import mega.privacy.android.domain.entity.node.ImageNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodePage
import mega.privacy.android.domain.entity.node.PageRequest
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.node.UnTypedNode

/**
 * FolderLink repository
 */
interface FolderLinkRepository {
    /**
     * Fetch the filesystem in MEGA
     */
    suspend fun fetchNodes(): FetchNodeRequestResult

    /**
     * Update last public handle in local storage
     */
    suspend fun updateLastPublicHandle(nodeHandle: Long)

    /**
     * Log in to a public folder using a folder link
     *
     * @param folderLink Public link to a folder in MEGA
     */
    suspend fun loginToFolder(folderLink: String): FolderLoginStatus

    /**
     * Get the node for given handle
     *
     * @param handle Base 64 handle of the node
     */
    suspend fun getFolderLinkNode(handle: String): UnTypedNode

    /**
     * Get the root node
     */
    suspend fun getRootNode(): UnTypedNode?

    /**
     * Get the parent node
     *
     * @param nodeId Handle of the node of which to get the parent
     */
    suspend fun getParentNode(nodeId: NodeId): UnTypedNode?

    /**
     * Get a child node
     *
     * @param nodeId of the node, it should be a folder link child node
     */
    suspend fun getChildNode(nodeId: NodeId): UnTypedNode?

    /**
     * Get children nodes by handle
     * @param handle node handle of the folder
     * @param order sorting order
     */
    suspend fun getNodeChildren(handle: Long, order: SortOrder? = null): List<UnTypedNode>

    /**
     * One page of a folder's children, typed and in the given order
     *
     * @param parentId the folder
     * @param order the order the SDK applies before slicing the page
     * @param page the offset and size of the page
     */
    suspend fun getTypedChildrenPage(
        parentId: NodeId,
        order: SortOrder,
        page: PageRequest,
    ): NodePage<TypedNode>

    /**
     * Counts of a folder's direct children, answered by one SDK query over the folder link's
     * node tree. A folder link never hides sensitive nodes, so every child is counted.
     *
     * @param nodeId the folder
     * @param includeMediaCount true to also count the images and videos, which costs more because
     * the type of every child file must be resolved
     * @return the counts, or null when the SDK cannot answer, for example for a missing node
     */
    suspend fun getFolderChildInfo(nodeId: NodeId, includeMediaCount: Boolean): FolderChildInfo?

    /**
     * Get [FolderInfo] of a public link
     * @param folderLink link of the folder. If link is invalid, exception will be thrown.
     */
    suspend fun getPublicLinkInformation(folderLink: String): FolderInfo

    /**
     * Get [ImageNode]s of a public link
     * @param handle handle of the folder. If handle is invalid, exception will be thrown.
     * @param order order of the nodes. If null, default order will be used.
     */
    suspend fun getFolderLinkImageNodes(handle: Long, order: Int? = null): List<ImageNode>
}