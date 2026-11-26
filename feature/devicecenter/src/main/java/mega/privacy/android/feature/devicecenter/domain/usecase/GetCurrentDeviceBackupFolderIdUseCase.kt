package mega.privacy.android.feature.devicecenter.domain.usecase

import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.backup.GetDeviceIdUseCase
import javax.inject.Inject

/**
 * Use Case that retrieves the folder of the Current Device in the "My backups" folder
 *
 * The device folders are children of "My backups", not of the Backups (vault) root. The folder is
 * found by its device id attribute, not by the Backup Centre records, so that it is found also
 * when the backups of the Current Device are no longer registered.
 */
internal class GetCurrentDeviceBackupFolderIdUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
    private val getDeviceIdUseCase: GetDeviceIdUseCase,
) {
    /**
     * Invocation function
     *
     * @return The [NodeId] of the Current Device folder, or null if it does not exist
     */
    suspend operator fun invoke(): NodeId? {
        val deviceId = getDeviceIdUseCase() ?: return null
        // The "My backups" user attribute is not set until the first backup is created.
        val myBackupsFolderId =
            runCatching { nodeRepository.getBackupFolderId() }.getOrNull() ?: return null
        return nodeRepository.getNodeChildren(myBackupsFolderId)
            .filterIsInstance<FolderNode>()
            .firstOrNull { it.device == deviceId }
            ?.id
    }
}
