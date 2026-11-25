package mega.privacy.android.domain.usecase.chat.location

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.location.DeviceLocation
import mega.privacy.android.domain.repository.DeviceLocationRepository
import javax.inject.Inject

/**
 * Monitors the location of the device, so that the chat location picker can offer to send it.
 */
class MonitorDeviceLocationUseCase @Inject constructor(
    private val deviceLocationRepository: DeviceLocationRepository,
) {

    /**
     * Invoke.
     *
     * The caller must hold the fine location permission.
     *
     * @return Flow of the locations of the device.
     */
    operator fun invoke(): Flow<DeviceLocation> = deviceLocationRepository.monitorDeviceLocation()
}
