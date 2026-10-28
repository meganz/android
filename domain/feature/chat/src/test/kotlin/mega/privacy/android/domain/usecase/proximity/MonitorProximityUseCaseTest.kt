package mega.privacy.android.domain.usecase.proximity

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.chat.ProximitySensorState
import mega.privacy.android.domain.repository.ProximityRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorProximityUseCaseTest {

    private lateinit var underTest: MonitorProximityUseCase

    private val proximityRepository = mock<ProximityRepository>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorProximityUseCase(proximityRepository = proximityRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(proximityRepository)
    }

    @Test
    fun `test that invoke emits only the changes of the proximity state`() = runTest {
        whenever(proximityRepository.monitorProximity()).thenReturn(
            flowOf(
                ProximitySensorState.Far,
                ProximitySensorState.Far,
                ProximitySensorState.Near,
                ProximitySensorState.Near,
                ProximitySensorState.Far,
            )
        )

        underTest().test {
            assertThat(awaitItem()).isEqualTo(ProximitySensorState.Far)
            assertThat(awaitItem()).isEqualTo(ProximitySensorState.Near)
            assertThat(awaitItem()).isEqualTo(ProximitySensorState.Far)
            awaitComplete()
        }
    }
}
