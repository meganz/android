package mega.privacy.android.data.gateway

import android.location.Location
import kotlinx.coroutines.flow.Flow

/**
 * Gateway to the location service of the device.
 */
internal interface DeviceLocationGateway {

    /**
     * Monitors the location of the device with high accuracy.
     *
     * The caller must hold the fine location permission. Without it, the flow fails with
     * [SecurityException]. The location updates stop when the collector is cancelled.
     *
     * @return Flow that emits the last known location first, if there is one, and then each new
     * location of the device.
     */
    fun monitorLocation(): Flow<Location>
}
