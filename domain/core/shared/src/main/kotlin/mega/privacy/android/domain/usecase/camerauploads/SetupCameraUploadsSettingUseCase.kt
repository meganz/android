package mega.privacy.android.domain.usecase.camerauploads

import mega.privacy.android.domain.entity.BackupState
import mega.privacy.android.domain.entity.backgroundwork.BackgroundWorkKind
import mega.privacy.android.domain.entity.camerauploads.CameraUploadFolderType
import mega.privacy.android.domain.repository.CameraUploadsRepository
import mega.privacy.android.domain.usecase.backgroundwork.ClearBackgroundWorkRunTimingUseCase
import javax.inject.Inject

/**
 * Use case that Setups Camera Uploads Setting and backup
 *
 * @property cameraUploadsRepository [CameraUploadsRepository]
 * @property updateBackupStateUseCase [UpdateBackupStateUseCase]
 * @property setUploadFileNamesKeptUseCase [SetUploadFileNamesKeptUseCase]
 * @property clearBackgroundWorkRunTimingUseCase [ClearBackgroundWorkRunTimingUseCase]
 */
class SetupCameraUploadsSettingUseCase @Inject constructor(
    private val cameraUploadsRepository: CameraUploadsRepository,
    private val updateBackupStateUseCase: UpdateBackupStateUseCase,
    private val setUploadFileNamesKeptUseCase: SetUploadFileNamesKeptUseCase,
    private val clearBackgroundWorkRunTimingUseCase: ClearBackgroundWorkRunTimingUseCase,
) {

    /**
     * Invocation function
     *
     * @param isEnabled [Boolean]
     */
    suspend operator fun invoke(isEnabled: Boolean) {
        val currentValue = cameraUploadsRepository.isCameraUploadsEnabled()
        if (isEnabled && currentValue == null) {
            setUploadFileNamesKeptUseCase(true)
        }
        cameraUploadsRepository.setCameraUploadsEnabled(isEnabled)
        cameraUploadsRepository.getBackupFolderId(CameraUploadFolderType.Primary)?.let { backupId ->
            updateBackupStateUseCase(
                backupId = backupId,
                backupState = if (isEnabled) BackupState.ACTIVE else BackupState.DISABLED
            )
        }
        // A run before the change must not be the reference for the first run after it.
        if ((currentValue == true) != isEnabled) {
            clearBackgroundWorkRunTimingUseCase(BackgroundWorkKind.CameraUploads)
        }
    }
}
