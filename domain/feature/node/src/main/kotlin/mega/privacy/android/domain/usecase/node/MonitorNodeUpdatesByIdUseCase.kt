package mega.privacy.android.domain.usecase.node

import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.Node
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.NodeUpdate
import mega.privacy.android.domain.node.NodeSourcePolicyRegistry
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.account.MonitorRefreshSessionUseCase
import mega.privacy.android.domain.usecase.contact.MonitorContactNameUpdatesUseCase
import mega.privacy.android.domain.usecase.login.MonitorFetchNodesFinishUseCase
import javax.inject.Inject

/**
 * Monitor both online and offline node updates by folder node id
 */
class MonitorNodeUpdatesByIdUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val monitorRefreshSessionUseCase: MonitorRefreshSessionUseCase,
    private val monitorContactNameUpdatesUseCase: MonitorContactNameUpdatesUseCase,
    private val monitorFetchNodesFinishUseCase: MonitorFetchNodesFinishUseCase,
    private val nodeSourcePolicyRegistry: NodeSourcePolicyRegistry,
) {
    /**
     * Invoke
     *
     * @param nodeId the id of the node to monitor updates for
     * @param nodeSourceType the source type of the node
     * @param acceptAllUpdates when true, accepts all updates forcefully
     * @return a flow of NodeChanges
     */
    @OptIn(FlowPreview::class)
    operator fun invoke(
        nodeId: NodeId,
        nodeSourceType: NodeSourceType = NodeSourceType.CLOUD_DRIVE,
        acceptAllUpdates: Boolean = false,
    ) = flow {
        val effectiveNodeId = resolveEffectiveNodeId(
            nodeId = nodeId,
            nodeSourceType = nodeSourceType
        )
        emitAll(
            merge(
                monitorOnlineNodeUpdates(
                    effectiveNodeId = effectiveNodeId,
                    nodeSourceType = nodeSourceType,
                    acceptAllUpdates = acceptAllUpdates,
                ),
                monitorOfflineNodeUpdates(),
                monitorRefreshSessionUpdates(),
                monitorFetchNodesFinishUpdates(),
                monitorContactNameUpdates(nodeSourceType)
            ).conflate().debounce(500L)
        )
    }

    /**
     * Fetch cloud drive root node id if the provided node id is -1L and the source type is cloud drive
     */
    private suspend fun resolveEffectiveNodeId(
        nodeId: NodeId,
        nodeSourceType: NodeSourceType,
    ) = if (nodeId.longValue == -1L && nodeSourceType == NodeSourceType.CLOUD_DRIVE) {
        getRootNodeUseCase()?.id ?: nodeId
    } else {
        nodeId
    }

    private fun monitorOnlineNodeUpdates(
        effectiveNodeId: NodeId,
        nodeSourceType: NodeSourceType,
        acceptAllUpdates: Boolean,
    ): Flow<NodeChanges> {
        // At its root a category lists nodes from the whole account, so any node can enter or
        // leave it; below the root it lists a folder like any other source
        val isCategoryRoot = nodeSourcePolicyRegistry[nodeSourceType].listCategory != null
                && effectiveNodeId.isInvalid()
        return nodeRepository.monitorNodeUpdates()
            .filter { update ->
                acceptAllUpdates || isCategoryRoot || update.changes.keys.any { node ->
                    node.parentId == effectiveNodeId
                            || node.id == effectiveNodeId
                            || update.isChangesInOutgoingShares(node, nodeSourceType)
                            || isChangesInLinks(nodeSourceType, effectiveNodeId)
                } || update.changesRowOfChildIn(effectiveNodeId)
            }
            .map {
                val isNodeRemoved = it.changes.keys.any { node ->
                    if (node !is FolderNode || node.id != effectiveNodeId) return@any false

                    // A folder of the rubbish bin is gone once it was restored or deleted; any other
                    // folder is gone once it was moved to the rubbish bin
                    val isRemovedFromRubbishBin = nodeSourceType == NodeSourceType.RUBBISH_BIN
                            && (!node.isInRubbishBin || !nodeRepository.doesNodeExist(
                        effectiveNodeId
                    ))
                    val isMovedToRubbishBin = nodeSourceType != NodeSourceType.RUBBISH_BIN
                            && node.isInRubbishBin
                    // isIncomingShare is only true for the share root, so for subfolders
                    // confirm the node is actually gone before treating it as removed.
                    val isRemovedFromIncomingShares =
                        nodeSourceType == NodeSourceType.INCOMING_SHARES
                                && !node.isIncomingShare
                                && !nodeRepository.doesNodeExist(effectiveNodeId)

                    isRemovedFromRubbishBin || isMovedToRubbishBin || isRemovedFromIncomingShares
                }
                if (isNodeRemoved) NodeChanges.Remove else NodeChanges.Attributes
            }
    }

    /**
     * Two changes to a grandchild of the folder change the row of a child, but the SDK reports
     * only the grandchild:
     * - An older version of a file is a child of the newer version, not of the folder. When older
     * versions are removed, the folder must be refreshed for the file to show that it has no
     * versions.
     * - The row of a child folder counts its children that are not sensitive. When a node in the
     * child folder is marked or unmarked as sensitive ([NodeChanges.Sensitive]), the folder must
     * be refreshed for the count to change.
     *
     * Each parent is looked up only once, because a bulk change can report thousands of nodes
     * that share a small number of parents.
     */
    private suspend fun NodeUpdate.changesRowOfChildIn(folderId: NodeId): Boolean =
        changes
            .filter { (node, nodeChanges) ->
                node.parentId != folderId && (NodeChanges.Sensitive in nodeChanges
                        || (node is FileNode && NodeChanges.Remove in nodeChanges))
            }
            .keys
            .mapTo(mutableSetOf()) { it.parentId }
            .any { nodeRepository.getParentNodeId(it) == folderId }

    /**
     * Check if there are changes in root directory of outgoing shares
     */
    private fun NodeUpdate.isChangesInOutgoingShares(
        node: Node,
        nodeSourceType: NodeSourceType,
    ) = nodeSourceType == NodeSourceType.OUTGOING_SHARES
            && ((node as? FolderNode)?.isShared == true
            || this.changes[node]?.contains(NodeChanges.Outshare) == true)

    /**
     * Check if there are changes in root directory of links
     */
    private fun isChangesInLinks(
        nodeSourceType: NodeSourceType,
        effectiveNodeId: NodeId,
    ) = nodeSourceType == NodeSourceType.LINKS && effectiveNodeId.longValue == -1L

    private fun monitorOfflineNodeUpdates() =
        nodeRepository.monitorOfflineNodeIds()
            .drop(1) // Skip the first emission (initial load from database)
            .distinctUntilChanged() // Only emit when the filtered list actually changes
            .map { NodeChanges.Attributes }

    private fun monitorRefreshSessionUpdates() = monitorRefreshSessionUseCase().map {
        NodeChanges.Attributes
    }

    /**
     * The SDK reports the first fetch of the nodes with an update that carries no node list, and
     * [NodeRepository.monitorNodeUpdates] drops such an update. Without this signal a listing that
     * was built before the nodes arrived, for example after an offline start, never reloads.
     */
    private fun monitorFetchNodesFinishUpdates() = monitorFetchNodesFinishUseCase().map {
        NodeChanges.Attributes
    }

    /**
     * Monitor contact name updates only for incoming shares and outgoing shares
     */
    private fun monitorContactNameUpdates(nodeSourceType: NodeSourceType) =
        if (nodeSourceType == NodeSourceType.INCOMING_SHARES || nodeSourceType == NodeSourceType.OUTGOING_SHARES) {
            monitorContactNameUpdatesUseCase(updateContactCache = true).map {
                NodeChanges.Attributes
            }
        } else emptyFlow()
}
