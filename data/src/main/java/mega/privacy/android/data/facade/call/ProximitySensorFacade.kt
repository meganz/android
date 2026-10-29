package mega.privacy.android.data.facade.call

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import mega.privacy.android.data.gateway.call.ProximitySensorGateway

/**
 * [ProximitySensorGateway] implementation that uses [SensorManager].
 *
 * @property sensorManager The sensor service of the device.
 */
internal class ProximitySensorFacade(
    private val sensorManager: SensorManager,
) : ProximitySensorGateway {

    override fun monitorIsNear(): Flow<Boolean> = callbackFlow {
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        if (sensor == null) {
            close()
            return@callbackFlow
        }
        val listener = object : SensorEventListener {
            // Most proximity sensors report only two distances: 0 cm for near, and the maximum
            // range for far. A distance below the maximum range is near for every sensor.
            override fun onSensorChanged(event: SensorEvent) {
                trySend(event.values[0] < sensor.maximumRange)
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        awaitClose { sensorManager.unregisterListener(listener) }
    }
}
