package mega.privacy.android.domain.usecase.sync

import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.sync.NodeSync

/**
 * Gets the sync or backup of this device whose remote root is a node.
 */
interface GetSyncByRootNodeUseCase {

    /**
     * @param nodeId The remote root node.
     * @return The sync rooted at [nodeId], or null when no sync of this device is rooted there.
     */
    suspend operator fun invoke(nodeId: NodeId): NodeSync?
}
