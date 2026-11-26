package mega.privacy.android.domain.usecase.sync

import mega.privacy.android.domain.entity.node.NodeId

/**
 * Applies a user pause to the sync or backup of this device whose remote root is a node. A user pause
 * stays until the user resumes it, so the sync conditions (battery, Wi-Fi) do not undo it.
 */
interface PauseSyncByNodeUseCase {

    /**
     * @param nodeId The remote root node.
     * @return True when the sync was paused, false when no sync is rooted at [nodeId] or the sync cannot pause.
     */
    suspend operator fun invoke(nodeId: NodeId): Boolean
}
