package mega.privacy.android.data.repository

import android.location.Location
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.data.gateway.DeviceLocationGateway
import mega.privacy.android.domain.entity.location.DeviceLocation
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DeviceLocationRepositoryImplTest {

    private lateinit var underTest: DeviceLocationRepositoryImpl

    private val deviceLocationGateway = mock<DeviceLocationGateway>()

    @BeforeAll
    fun setUp() {
        underTest = DeviceLocationRepositoryImpl(deviceLocationGateway = deviceLocationGateway)
    }

    @BeforeEach
    fun resetMocks() {
        reset(deviceLocationGateway)
    }

    @Test
    fun `test that monitorDeviceLocation emits the coordinates of each location from the gateway`() =
        runTest {
            val first = mock<Location> {
                on { latitude } doReturn 52.09
                on { longitude } doReturn 5.12
            }
            val second = mock<Location> {
                on { latitude } doReturn -36.85
                on { longitude } doReturn 174.76
            }
            whenever(deviceLocationGateway.monitorLocation()).thenReturn(flowOf(first, second))

            underTest.monitorDeviceLocation().test {
                assertThat(awaitItem()).isEqualTo(DeviceLocation(52.09, 5.12))
                assertThat(awaitItem()).isEqualTo(DeviceLocation(-36.85, 174.76))
                awaitComplete()
            }
        }
}
