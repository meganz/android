package mega.privacy.android.domain.usecase.backup

import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.repository.BackupRepository
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.sync.GetSyncByRootNodeUseCase
import javax.inject.Inject

/**
 * Checks if a node is the root folder of a backup that no backup of any device uses any more.
 * The user can delete such a folder, so every check must pass. The local checks run first,
 * because the Backup Centre records are read from the server.
 */
class IsDeconfiguredBackupFolderUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
    private val backupRepository: BackupRepository,
    private val getSyncByRootNodeUseCase: GetSyncByRootNodeUseCase,
) {

    /**
     * @param node The node to check.
     * @return True only when [node] is a child of a device folder in My backups, no sync of this
     * device is rooted at it, and no Backup Centre record has it as its root.
     * @throws Exception when a lookup fails. The caller must then treat [node] as in use.
     */
    suspend operator fun invoke(node: TypedNode): Boolean {
        if (node !is TypedFolderNode || node.isSynced) return false
        val deviceFolder = nodeRepository.getNodeById(node.parentId) as? FolderNode
            ?: return false
        if (deviceFolder.device.isNullOrBlank()) return false
        if (deviceFolder.parentId != nodeRepository.getBackupFolderId()) return false
        if (getSyncByRootNodeUseCase(node.id) != null) return false
        return node.id !in backupRepository.getBackupRootNodeIds()
    }
}
