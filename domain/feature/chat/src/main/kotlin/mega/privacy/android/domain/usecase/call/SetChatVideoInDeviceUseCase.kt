package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.repository.CallRepository
import mega.privacy.android.domain.repository.CameraDeviceRepository
import javax.inject.Inject

/**
 * Sets the camera device that the SDK uses for the local video of a call.
 */
class SetChatVideoInDeviceUseCase @Inject constructor(
    private val callRepository: CallRepository,
    private val cameraDeviceRepository: CameraDeviceRepository,
) {

    /**
     * Sets the requested camera device. If the device has no camera that faces the requested
     * direction, the camera that faces the other direction is used.
     *
     * @param isFrontCamera True to use the front camera, false to use the back camera
     * @throws IllegalStateException if the device has no camera
     */
    suspend operator fun invoke(isFrontCamera: Boolean = true) {
        val cameraDevice = getCameraDeviceName(isFrontCamera)
            ?: getCameraDeviceName(!isFrontCamera)
            ?: error("Camera not found")
        callRepository.setChatVideoInDevice(cameraDevice)
    }

    private suspend fun getCameraDeviceName(isFrontCamera: Boolean): String? =
        if (isFrontCamera) {
            cameraDeviceRepository.getFrontCameraDeviceName()
        } else {
            cameraDeviceRepository.getBackCameraDeviceName()
        }
}
