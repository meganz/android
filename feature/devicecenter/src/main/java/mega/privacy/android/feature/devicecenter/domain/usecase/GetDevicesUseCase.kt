package mega.privacy.android.feature.devicecenter.domain.usecase

import mega.privacy.android.domain.usecase.backup.GetBackupInfoUseCase
import mega.privacy.android.domain.usecase.backup.GetDeviceIdAndNameMapUseCase
import mega.privacy.android.domain.usecase.backup.GetDeviceIdUseCase
import mega.privacy.android.feature.devicecenter.domain.entity.DeviceNode
import mega.privacy.android.feature.devicecenter.domain.usecase.mapper.DeviceNodeMapper
import javax.inject.Inject

/**
 * Use Case that retrieves all of the User's Backup Devices
 *
 * @property getBackupInfoUseCase [GetBackupInfoUseCase]
 * @property getDeviceIdAndNameMapUseCase [GetDeviceIdAndNameMapUseCase]
 * @property getDeviceIdUseCase [GetDeviceIdUseCase]
 * @property getDeconfiguredBackupFoldersUseCase [GetDeconfiguredBackupFoldersUseCase]
 */
internal class GetDevicesUseCase @Inject constructor(
    private val deviceNodeMapper: DeviceNodeMapper,
    private val getBackupInfoUseCase: GetBackupInfoUseCase,
    private val getDeviceIdAndNameMapUseCase: GetDeviceIdAndNameMapUseCase,
    private val getDeviceIdUseCase: GetDeviceIdUseCase,
    private val getDeconfiguredBackupFoldersUseCase: GetDeconfiguredBackupFoldersUseCase,
) {
    /**
     * Invocation function
     *
     * @return The User's Backup Devices
     */
    suspend operator fun invoke(): List<DeviceNode> {
        val backupInfoList = getBackupInfoUseCase()
        return deviceNodeMapper(
            currentDeviceId = getDeviceIdUseCase().orEmpty(),
            backupInfoList = backupInfoList,
            deviceIdAndNameMap = getDeviceIdAndNameMapUseCase(),
            deconfiguredBackupFolders = getDeconfiguredBackupFoldersUseCase(backupInfoList),
        )
    }
}
