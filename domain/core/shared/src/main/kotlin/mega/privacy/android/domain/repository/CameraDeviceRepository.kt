package mega.privacy.android.domain.repository

/**
 * Finds the camera devices that a call can use for local video.
 *
 * A device name is the identifier that [CallRepository.setChatVideoInDevice] accepts.
 */
interface CameraDeviceRepository {

    /**
     * Gets the name of the first front-facing camera device.
     *
     * @return The device name, or null if the device has no front-facing camera.
     */
    suspend fun getFrontCameraDeviceName(): String?

    /**
     * Gets the name of the first back-facing camera device.
     *
     * @return The device name, or null if the device has no back-facing camera.
     */
    suspend fun getBackCameraDeviceName(): String?
}
