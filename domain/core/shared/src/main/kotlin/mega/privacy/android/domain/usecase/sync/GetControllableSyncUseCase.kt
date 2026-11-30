package mega.privacy.android.domain.usecase.sync

import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.sync.NodeSync
import mega.privacy.android.domain.entity.sync.SyncType
import javax.inject.Inject

/**
 * Gets the sync or backup of this device that the user can pause or stop from a folder. The node
 * is checked first, because [GetSyncByRootNodeUseCase] reads the folder pairs under the SDK lock.
 * Camera uploads and Media uploads are not returned, because their settings control them.
 */
class GetControllableSyncUseCase @Inject constructor(
    private val getSyncByRootNodeUseCase: GetSyncByRootNodeUseCase,
) {

    /**
     * @param node The node that can be the remote root of a sync.
     * @return The sync rooted at [node], or null when the user cannot control a sync from [node].
     */
    suspend operator fun invoke(node: TypedNode): NodeSync? {
        if (node !is TypedFolderNode || !node.isSynced) return null
        return getSyncByRootNodeUseCase(node.id)
            ?.takeIf { it.type == SyncType.TYPE_TWOWAY || it.type == SyncType.TYPE_BACKUP }
    }
}
