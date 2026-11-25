package mega.privacy.android.domain.usecase.chat.location

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.location.DeviceLocation
import mega.privacy.android.domain.repository.DeviceLocationRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorDeviceLocationUseCaseTest {

    private lateinit var underTest: MonitorDeviceLocationUseCase

    private val deviceLocationRepository = mock<DeviceLocationRepository>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorDeviceLocationUseCase(
            deviceLocationRepository = deviceLocationRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(deviceLocationRepository)
    }

    @Test
    fun `test that invoke emits the locations from the repository`() = runTest {
        val first = DeviceLocation(latitude = 52.09, longitude = 5.12)
        val second = DeviceLocation(latitude = 52.10, longitude = 5.13)
        whenever(deviceLocationRepository.monitorDeviceLocation()).thenReturn(flowOf(first, second))

        underTest().test {
            assertThat(awaitItem()).isEqualTo(first)
            assertThat(awaitItem()).isEqualTo(second)
            awaitComplete()
        }
    }
}
