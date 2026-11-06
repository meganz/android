package mega.privacy.android.domain.usecase.network

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.NetworkRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorSecureConnectionUnavailableUseCaseTest {

    private lateinit var underTest: MonitorSecureConnectionUnavailableUseCase

    private val networkRepository = mock<NetworkRepository>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorSecureConnectionUnavailableUseCase(
            networkRepository = networkRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(networkRepository)
    }

    @Test
    fun `test that invoke emits the repository state when the state changes`() = runTest {
        val state = MutableStateFlow(false)
        whenever(networkRepository.monitorSecureConnectionUnavailable()).thenReturn(state)

        underTest().test {
            assertThat(awaitItem()).isFalse()
            state.value = true
            assertThat(awaitItem()).isTrue()
            state.value = false
            assertThat(awaitItem()).isFalse()
        }
    }

    @Test
    fun `test that invoke returns the current value when the state is already on`() {
        whenever(networkRepository.monitorSecureConnectionUnavailable())
            .thenReturn(MutableStateFlow(true))

        assertThat(underTest().value).isTrue()
    }
}
