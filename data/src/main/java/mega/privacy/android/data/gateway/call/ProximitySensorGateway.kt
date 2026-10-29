package mega.privacy.android.data.gateway.call

import kotlinx.coroutines.flow.Flow

/**
 * Reads the proximity sensor of the device.
 */
internal interface ProximitySensorGateway {

    /**
     * Monitors whether an object is near the screen. The flow emits true for near and false for
     * far each time the sensor reports a value. The sensor listener is registered only while the
     * flow is collected. The flow completes without a value when the device has no proximity
     * sensor.
     */
    fun monitorIsNear(): Flow<Boolean>
}
