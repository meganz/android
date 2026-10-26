package mega.privacy.android.domain.usecase.camerauploads

import mega.privacy.android.domain.entity.BackupState
import mega.privacy.android.domain.repository.CameraUploadsRepository
import javax.inject.Inject

/**
 * Use Case to update the [BackupState] of the Primary Folder of Camera Uploads
 *
 * @property cameraUploadsRepository [CameraUploadsRepository]
 * @property updateBackupStateUseCase [UpdateBackupStateUseCase]
 */
class UpdatePrimaryFolderBackupStateUseCase @Inject constructor(
    private val cameraUploadsRepository: CameraUploadsRepository,
    private val updateBackupStateUseCase: UpdateBackupStateUseCase,
) {
    /**
     * Invocation function
     *
     * @param backupState The new [BackupState] of the Primary Folder
     * @param force true to send [backupState] to the server even when the locally stored
     * state is the same, because the locally stored state can differ from the server state
     */
    suspend operator fun invoke(backupState: BackupState, force: Boolean = false) {
        if (cameraUploadsRepository.isCameraUploadsEnabled() == true) {
            cameraUploadsRepository.getCuBackUp()?.let { backup ->
                if ((force || backupState != backup.state) && backup.backupId != cameraUploadsRepository.getInvalidHandle()) {
                    updateBackupStateUseCase(
                        backupId = backup.backupId,
                        backupState = backupState,
                    )
                }
            }
        }
    }
}
