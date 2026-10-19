package mega.privacy.android.data.repository.call

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.CameraDeviceRepository
import org.webrtc.CameraEnumerator
import javax.inject.Inject

/**
 * [CameraDeviceRepository] implementation that finds the camera devices with the WebRTC
 * [CameraEnumerator], because the SDK captures local video with WebRTC and uses its device names.
 */
internal class CameraDeviceRepositoryImpl @Inject constructor(
    private val cameraEnumerator: CameraEnumerator,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CameraDeviceRepository {

    override suspend fun getFrontCameraDeviceName(): String? =
        firstDeviceName(cameraEnumerator::isFrontFacing)

    override suspend fun getBackCameraDeviceName(): String? =
        firstDeviceName(cameraEnumerator::isBackFacing)

    private suspend fun firstDeviceName(predicate: (String) -> Boolean): String? =
        withContext(ioDispatcher) {
            cameraEnumerator.deviceNames.firstOrNull(predicate)
        }
}
