package mega.privacy.android.data.mapper.node

import mega.privacy.android.domain.entity.FolderType
import mega.privacy.android.domain.entity.FolderTypeData
import mega.privacy.android.domain.entity.Offline
import mega.privacy.android.domain.entity.node.DefaultTypedFileNode
import mega.privacy.android.domain.entity.node.DefaultTypedFolderNode
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.extension.getNodeMappingStrategy
import mega.privacy.android.domain.extension.mapAsync
import nz.mega.sdk.MegaNode
import javax.inject.Inject

/**
 * Mapper that converts MegaNode to TypedNode by combining node conversion and folder type determination.
 */
internal class TypedNodeMapper @Inject constructor(
    private val nodeMapper: NodeMapper,
    private val folderTypeMapper: FolderTypeMapper,
) {

    /**
     * Converts a MegaNode to a TypedNode using pre-fetched folder type data.
     *
     * @param megaNode The MegaNode to convert
     * @param folderTypeData Pre-fetched data for folder type determination
     * @param offline Optional offline information
     * @param fromFolderLink Whether the node is from a folder link
     * @param requireSerializedData Whether to include serialized data
     * @param excludeSensitives true so that a folder's child counts leave sensitive (hidden)
     * children out, which matches a list that excludes them
     * @return The converted TypedNode
     */
    suspend operator fun invoke(
        megaNode: MegaNode,
        folderTypeData: FolderTypeData?,
        offline: Offline? = null,
        fromFolderLink: Boolean = false,
        requireSerializedData: Boolean = false,
        excludeSensitives: Boolean = false,
    ): TypedNode? {
        val unTypedNode = nodeMapper(
            megaNode = megaNode,
            fromFolderLink = fromFolderLink,
            requireSerializedData = requireSerializedData,
            offline = offline,
            syncedNodeIds = folderTypeData?.syncedNodeIds,
            excludeSensitives = excludeSensitives,
        ) ?: return null
        return when (unTypedNode) {
            is TypedNode -> unTypedNode
            is FileNode -> DefaultTypedFileNode(fileNode = unTypedNode)
            is FolderNode -> {
                val folderType = folderTypeData?.let {
                    folderTypeMapper(unTypedNode, it)
                } ?: FolderType.Default
                DefaultTypedFolderNode(
                    folderNode = unTypedNode,
                    type = folderType
                )
            }
        }
    }

    /**
     * Converts the nodes of a page to [TypedNode]s, leaving out the nodes that cannot be mapped.
     *
     * The concurrency follows the list size, because a reconcile re-reads the whole loaded prefix
     * and one call can then map several pages.
     *
     * @param megaNodes the rows of the page
     * @param folderTypeData Pre-fetched data for folder type determination
     * @param offlineItems the offline nodes by handle, null when the nodes have no offline state
     * @param fromFolderLink Whether the nodes are from a folder link
     * @param excludeSensitives true so that a folder's child counts leave sensitive (hidden)
     * children out, which matches a list that excludes them
     */
    suspend operator fun invoke(
        megaNodes: List<MegaNode>,
        folderTypeData: FolderTypeData?,
        offlineItems: Map<String, Offline>? = null,
        fromFolderLink: Boolean = false,
        excludeSensitives: Boolean = false,
    ): List<TypedNode> = megaNodes.mapAsync(getNodeMappingStrategy(megaNodes.size)) { megaNode ->
        invoke(
            megaNode = megaNode,
            folderTypeData = folderTypeData,
            offline = offlineItems?.get(megaNode.handle.toString()),
            fromFolderLink = fromFolderLink,
            excludeSensitives = excludeSensitives,
        )
    }.filterNotNull()
}
