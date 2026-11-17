package mega.privacy.android.domain.usecase.camerauploads

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.repository.CameraUploadsRepository
import javax.inject.Inject

/**
 * Disable camera uploads and clean up settings and resources
 */
class DisableCameraUploadsUseCase @Inject constructor(
    private val disableCameraUploadsSettingsUseCase: DisableCameraUploadsSettingsUseCase,
    private val cameraUploadsRepository: CameraUploadsRepository,
) {

    /**
     * Disable camera uploads, then cancel the Camera Uploads, heartbeat and new media work
     */
    suspend operator fun invoke() {
        try {
            disableCameraUploadsSettingsUseCase()
        } finally {
            // The Camera Uploads worker calls this to disable itself, and the cancel also stops
            // that worker. NonCancellable makes sure that all the work tags are still cancelled.
            withContext(NonCancellable) {
                cameraUploadsRepository.stopCameraUploadsAndBackupHeartbeat()
            }
        }
    }
}
