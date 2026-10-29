package mega.privacy.android.data.facade.call

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ProximitySensorFacadeTest {

    private lateinit var underTest: ProximitySensorFacade

    private val sensorManager = mock<SensorManager>()
    private val sensor = mock<Sensor>()

    @BeforeEach
    fun setUp() {
        reset(sensorManager, sensor)
        whenever(sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)).thenReturn(sensor)
        whenever(sensor.maximumRange).thenReturn(MAXIMUM_RANGE_CM)
        underTest = ProximitySensorFacade(sensorManager = sensorManager)
    }

    @Test
    fun `test that monitorIsNear emits true below the maximum range and false at it`() = runTest {
        underTest.monitorIsNear().test {
            val listener = captureListener()

            listener.onSensorChanged(sensorEvent(distanceCm = 0f))
            assertThat(awaitItem()).isTrue()

            listener.onSensorChanged(sensorEvent(distanceCm = MAXIMUM_RANGE_CM))
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that monitorIsNear unregisters the listener when the collection stops`() = runTest {
        underTest.monitorIsNear().test {
            val listener = captureListener()

            cancelAndIgnoreRemainingEvents()

            verify(sensorManager).unregisterListener(listener)
        }
    }

    @Test
    fun `test that monitorIsNear completes without a value when the device has no sensor`() =
        runTest {
            whenever(sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)).thenReturn(null)

            underTest.monitorIsNear().test {
                awaitComplete()
            }
            verify(sensorManager, never()).registerListener(
                any<SensorEventListener>(),
                any<Sensor>(),
                any<Int>(),
            )
        }

    private fun captureListener(): SensorEventListener = argumentCaptor<SensorEventListener>().run {
        verify(sensorManager).registerListener(
            capture(),
            eq(sensor),
            eq(SensorManager.SENSOR_DELAY_NORMAL),
        )
        firstValue
    }

    // SensorEvent has no public constructor and its values field is final, so the test sets the
    // field of a mock.
    private fun sensorEvent(distanceCm: Float): SensorEvent = mock<SensorEvent>().also { event ->
        SensorEvent::class.java.getField("values").apply { isAccessible = true }
            .set(event, floatArrayOf(distanceCm))
    }

    private companion object {
        const val MAXIMUM_RANGE_CM = 5f
    }
}
