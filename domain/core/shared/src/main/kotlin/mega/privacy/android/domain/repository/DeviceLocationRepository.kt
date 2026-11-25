package mega.privacy.android.domain.repository

import kotlinx.coroutines.flow.Flow
import mega.privacy.android.domain.entity.location.DeviceLocation

/**
 * Repository for the location of the device.
 */
interface DeviceLocationRepository {

    /**
     * Monitors the location of the device.
     *
     * The caller must hold the fine location permission. Without it, the flow fails with
     * [SecurityException].
     *
     * @return Flow that emits the last known location first, if there is one, and then each new
     * location of the device.
     */
    fun monitorDeviceLocation(): Flow<DeviceLocation>
}
