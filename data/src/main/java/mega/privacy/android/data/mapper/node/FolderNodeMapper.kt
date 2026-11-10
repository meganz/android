package mega.privacy.android.data.mapper.node

import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.mapper.StringListMapper
import mega.privacy.android.data.mapper.node.label.NodeLabelMapper
import mega.privacy.android.data.model.node.DefaultFolderNode
import mega.privacy.android.data.extensions.expirationTimeOrNull
import mega.privacy.android.domain.entity.node.ExportedData
import mega.privacy.android.domain.entity.node.FolderChildInfo
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaNode
import javax.inject.Inject

/**
 * Folder node mapper
 *
 * @property megaApiGateway
 * @property megaApiFolderGateway
 * @property fetChildrenMapper
 * @property stringListMapper
 * @property nodeLabelMapper
 * @property folderChildInfoMapper
 * @constructor Create empty Folder node mapper
 */
internal class FolderNodeMapper @Inject constructor(
    private val megaApiGateway: MegaApiGateway,
    private val megaApiFolderGateway: MegaApiFolderGateway,
    private val fetChildrenMapper: FetchChildrenMapper,
    private val stringListMapper: StringListMapper,
    private val nodeLabelMapper: NodeLabelMapper,
    private val folderChildInfoMapper: FolderChildInfoMapper,
) {
    /**
     * Invoke
     *
     * @param megaNode
     * @param requireSerializedData
     * @param fromFolderLink
     * @param isAvailableOffline
     * @param syncedNodeIds
     * @param excludeSensitives true so that the child counts leave sensitive (hidden) children
     * out, which matches a list that excludes them
     *
     * @return FolderNode
     */
    suspend operator fun invoke(
        megaNode: MegaNode,
        fromFolderLink: Boolean,
        requireSerializedData: Boolean,
        isAvailableOffline: Boolean,
        syncedNodeIds: Set<NodeId>? = null,
        excludeSensitives: Boolean = false,
    ): FolderNode {
        val childInfo = childInfo(megaNode, fromFolderLink, excludeSensitives)
        return DefaultFolderNode(
            id = NodeId(megaNode.handle),
            name = megaNode.name,
            label = megaNode.label,
            nodeLabel = nodeLabelMapper(megaNode.label),
            parentId = NodeId(megaNode.parentHandle),
            base64Id = megaNode.base64Handle,
            restoreId = NodeId(megaNode.restoreHandle).takeIf {
                it.longValue != MegaApiJava.INVALID_HANDLE
            },
            childFolderCount = childInfo?.folders ?: 0,
            childFileCount = childInfo?.files ?: 0,
            isFavourite = megaNode.isFavourite,
            isMarkedSensitive = megaNode.isMarkedSensitive,
            isSensitiveInherited = megaApiGateway.isSensitiveInherited(megaNode),
            exportedData = megaNode.takeIf { megaNode.isExported }?.let {
                ExportedData(it.publicLink, it.publicLinkCreationTime, it.expirationTimeOrNull())
            },
            isTakenDown = megaNode.isTakenDown,
            isInRubbishBin = megaApiGateway.isInRubbish(megaNode),
            isIncomingShare = megaNode.isInShare,
            isShared = megaNode.isOutShare,
            isPendingShare = megaApiGateway.isPendingShare(megaNode),
            isSynced = syncedNodeIds?.contains(NodeId(megaNode.handle)) ?: isSynced(megaNode),
            device = megaNode.deviceId,
            isNodeKeyDecrypted = megaNode.isNodeKeyDecrypted,
            isS4Container = megaApiGateway.isNodeS4Container(megaNode.handle),
            creationTime = megaNode.creationTime,
            fetchChildren = fetChildrenMapper(megaNode),
            serializedData = if (requireSerializedData) megaNode.serialize() else null,
            isAvailableOffline = isAvailableOffline,
            versionCount = (megaApiGateway.getNumVersions(megaNode) - 1).coerceAtLeast(0),
            description = megaNode.description,
            tags = megaNode.tags?.let { stringListMapper(it) }
        )
    }

    // The viewer of a folder link has no hidden nodes setting, so the folder link api takes no flag
    private suspend fun childInfo(
        megaNode: MegaNode,
        fromFolderLink: Boolean,
        excludeSensitives: Boolean,
    ): FolderChildInfo? {
        val info = if (fromFolderLink) {
            megaApiFolderGateway.getFolderDirectChildInfo(
                node = megaNode,
                queryMimeTypeNum = false,
            )
        } else {
            megaApiGateway.getFolderDirectChildInfo(
                node = megaNode,
                excludeSensitives = excludeSensitives,
                queryMimeTypeNum = false,
            )
        }
        return folderChildInfoMapper(info = info, hasMediaCounts = false)
    }

    // Legacy method working as a fallback in case syncedNodeIds are not provided
    private fun isSynced(megaNode: MegaNode): Boolean {
        val syncs = megaApiGateway.getSyncs()
        for (i in 0..syncs.size()) {
            syncs.get(i)?.let { syncNode ->
                if (syncNode.megaHandle == megaNode.handle) {
                    return true
                }
            }
        }
        return false
    }
}
