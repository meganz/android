package mega.privacy.android.data.mapper.node

import mega.privacy.android.data.gateway.MegaLocalRoomGateway
import mega.privacy.android.domain.entity.Offline
import mega.privacy.android.domain.entity.node.NodeId
import nz.mega.sdk.MegaNode
import javax.inject.Inject

/**
 * Node mapper
 *
 * @property folderNodeMapper
 * @property fileNodeMapper
 * @property megaLocalRoomGateway
 * @constructor Create empty Node mapper
 */
internal class NodeMapper @Inject constructor(
    private val folderNodeMapper: FolderNodeMapper,
    private val fileNodeMapper: FileNodeMapper,
    private val megaLocalRoomGateway: MegaLocalRoomGateway,
) {
    /**
     * Invoke
     *
     * @param megaNode  Mega node to map
     * @param fromFolderLink    If the node mapping is from folder link
     * @param requireSerializedData To se the serializedData only when required and not always
     * @param offline    Offline information if the node is available offline
     * @param syncedNodeIds   Set of synced node ids if the node is in a synced folder
     * @param excludeSensitives true so that a folder's child counts leave sensitive (hidden)
     * children out, which matches a list that excludes them
     *
     * @return UntypedNode
     */
    suspend operator fun invoke(
        megaNode: MegaNode,
        fromFolderLink: Boolean = false,
        requireSerializedData: Boolean = false,
        offline: Offline? = null,
        syncedNodeIds: Set<NodeId>? = null,
        excludeSensitives: Boolean = false,
    ) = if (megaNode.isFolder) {
        folderNodeMapper(
            megaNode = megaNode,
            fromFolderLink = fromFolderLink,
            requireSerializedData = requireSerializedData,
            isAvailableOffline = offline?.let { megaLocalRoomGateway.isUnderOfflineRoot(it) }
                ?: false,
            syncedNodeIds = syncedNodeIds,
            excludeSensitives = excludeSensitives,
        )
    } else {
        fileNodeMapper(
            megaNode = megaNode,
            requireSerializedData = requireSerializedData,
            offline = offline
        )
    }
}