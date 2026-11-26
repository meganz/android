package mega.privacy.android.feature.devicecenter.domain.usecase.mapper

import mega.privacy.android.domain.entity.backup.BackupInfoType
import mega.privacy.android.domain.entity.backup.BackupInfoUserAgent
import mega.privacy.android.domain.entity.node.FolderNode
import mega.privacy.android.feature.devicecenter.domain.entity.DeviceFolderNode
import mega.privacy.android.feature.devicecenter.domain.entity.DeviceFolderStatus
import javax.inject.Inject

/**
 * Mapper that converts a backup folder of the Current Device that has no Backup Centre record
 * into a [DeviceFolderNode]
 *
 * The folder is [DeviceFolderStatus.Inactive] because it is not backed up any more.
 */
internal class DeconfiguredBackupFolderNodeMapper @Inject constructor() {

    /**
     * Invocation function
     *
     * @param folder The backup folder in "My backups"
     * @return The corresponding [DeviceFolderNode]
     */
    operator fun invoke(folder: FolderNode) = DeviceFolderNode(
        id = folder.id.longValue.toString(),
        name = folder.name,
        status = DeviceFolderStatus.Inactive,
        rootHandle = folder.id,
        localFolderPath = "",
        type = BackupInfoType.BACKUP_UPLOAD,
        userAgent = BackupInfoUserAgent.ANDROID,
    )
}
