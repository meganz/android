package mega.privacy.android.domain.usecase.sync

import mega.privacy.android.domain.entity.node.NodeId

/**
 * Clears the user pause of the sync or backup of this device whose remote root is a node. The sync
 * runs again only if no sync condition (battery, Wi-Fi) keeps it paused.
 */
interface ResumeSyncByNodeUseCase {

    /**
     * @param nodeId The remote root node.
     * @return True when the user pause was cleared, false when no sync paused by the user is rooted at [nodeId].
     */
    suspend operator fun invoke(nodeId: NodeId): Boolean
}
