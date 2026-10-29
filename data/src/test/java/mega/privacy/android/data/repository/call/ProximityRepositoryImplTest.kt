package mega.privacy.android.data.repository.call

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.call.ProximityScreenOffGateway
import mega.privacy.android.data.gateway.call.ProximitySensorGateway
import mega.privacy.android.domain.entity.chat.ProximitySensorState
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ProximityRepositoryImplTest {

    private lateinit var underTest: ProximityRepositoryImpl

    private val proximitySensorGateway = mock<ProximitySensorGateway>()
    private val proximityScreenOffGateway = mock<ProximityScreenOffGateway>()

    private lateinit var applicationScope: CoroutineScope
    private lateinit var sensor: MutableSharedFlow<Boolean>
    private var registrations = 0
    private var activeRegistrations = 0

    @BeforeEach
    fun setUp() {
        reset(proximitySensorGateway, proximityScreenOffGateway)
        registrations = 0
        activeRegistrations = 0
        sensor = MutableSharedFlow()
        whenever(proximitySensorGateway.monitorIsNear()).thenReturn(
            sensor
                .onStart {
                    registrations++
                    activeRegistrations++
                }
                .onCompletion { activeRegistrations-- }
        )
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        underTest = ProximityRepositoryImpl(
            proximitySensorGateway = proximitySensorGateway,
            proximityScreenOffGateway = proximityScreenOffGateway,
            applicationScope = applicationScope,
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
    }

    @Test
    fun `test that monitorProximity maps the sensor values to the proximity state`() = runTest {
        underTest.monitorProximity().test {
            sensor.emit(true)
            assertThat(awaitItem()).isEqualTo(ProximitySensorState.Near)

            sensor.emit(true)
            sensor.emit(false)
            assertThat(awaitItem()).isEqualTo(ProximitySensorState.Far)
        }
    }

    @Test
    fun `test that monitorProximity registers the sensor once for two collectors`() = runTest {
        underTest.monitorProximity().test {
            underTest.monitorProximity().test {
                sensor.emit(true)
                assertThat(awaitItem()).isEqualTo(ProximitySensorState.Near)
            }
            assertThat(awaitItem()).isEqualTo(ProximitySensorState.Near)
        }

        assertThat(registrations).isEqualTo(1)
    }

    @Test
    fun `test that monitorProximity unregisters the sensor when the last collector stops`() =
        runTest {
            underTest.monitorProximity().test {
                assertThat(activeRegistrations).isEqualTo(1)
            }

            assertThat(activeRegistrations).isEqualTo(0)
        }

    @Test
    fun `test that monitorProximity does not replay the state of an earlier registration`() =
        runTest {
            underTest.monitorProximity().test {
                sensor.emit(true)
                awaitItem()
            }

            underTest.monitorProximity().test {
                expectNoEvents()
            }
        }

    @Test
    fun `test that keepScreenOffWhileNear keeps the screen off with the gateway`() = runTest {
        underTest.keepScreenOffWhileNear()

        verify(proximityScreenOffGateway).keepScreenOffWhileNear()
    }
}
