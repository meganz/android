package mega.privacy.android.feature.devicecenter.domain.usecase

import mega.privacy.android.domain.entity.backup.BackupInfo
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.domain.repository.NodeRepository
import mega.privacy.android.feature.devicecenter.domain.entity.DeviceFolderNode
import mega.privacy.android.feature.devicecenter.domain.usecase.mapper.DeconfiguredBackupFolderNodeMapper
import timber.log.Timber
import javax.inject.Inject

/**
 * Use Case that retrieves the backup folders of the Current Device that have no Backup Centre
 * record, for example after a logout removed the backups but kept their folders
 */
internal class GetDeconfiguredBackupFoldersUseCase @Inject constructor(
    private val getCurrentDeviceBackupFolderIdUseCase: GetCurrentDeviceBackupFolderIdUseCase,
    private val nodeRepository: NodeRepository,
    private val deconfiguredBackupFolderNodeMapper: DeconfiguredBackupFolderNodeMapper,
) {
    /**
     * Invocation function
     *
     * @param backupInfoList The Backup Centre records of all devices
     * @return The backup folders whose handle is not the root of any record. Empty if the lookup
     * fails, so that a folder is never shown as deconfigured by mistake
     */
    suspend operator fun invoke(backupInfoList: List<BackupInfo>): List<DeviceFolderNode> =
        runCatching {
            val deviceFolderId = getCurrentDeviceBackupFolderIdUseCase()
                ?: return@runCatching emptyList()
            val rootHandles = backupInfoList.mapTo(mutableSetOf()) { it.rootHandle }
            nodeRepository.getNodeChildren(deviceFolderId)
                .filterIsInstance<FolderNode>()
                .filterNot { it.id in rootHandles }
                .map { deconfiguredBackupFolderNodeMapper(it) }
        }.onFailure { Timber.w(it) }.getOrDefault(emptyList())
}
