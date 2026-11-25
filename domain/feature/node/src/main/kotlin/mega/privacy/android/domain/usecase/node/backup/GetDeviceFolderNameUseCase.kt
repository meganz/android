package mega.privacy.android.domain.usecase.node.backup

import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.domain.usecase.backup.GetDeviceNameUseCase
import javax.inject.Inject

/**
 * Use Case that retrieves the device name of a device folder in Backups
 *
 * The SDK names a device folder after the device id, which is not readable. Only the device folder
 * has the device id attribute, so a folder with a device id is a device folder.
 */
class GetDeviceFolderNameUseCase @Inject constructor(
    private val nodeRepository: NodeRepository,
    private val getDeviceNameUseCase: GetDeviceNameUseCase,
) {
    /**
     * Invocation function
     *
     * @param nodeId The [NodeId] of the folder
     * @return The device name, or null if the folder is not a device folder or the device has no name
     */
    suspend operator fun invoke(nodeId: NodeId): String? {
        val deviceId = (nodeRepository.getNodeById(nodeId) as? FolderNode)?.device
            ?.takeIf { it.isNotEmpty() } ?: return null
        return getDeviceNameUseCase(deviceId)?.takeIf { it.isNotEmpty() }
    }
}
