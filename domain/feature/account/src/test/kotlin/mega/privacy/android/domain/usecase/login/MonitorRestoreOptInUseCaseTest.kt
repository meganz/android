package mega.privacy.android.domain.usecase.login

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.security.RestoreOptInRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorRestoreOptInUseCaseTest {
    private lateinit var underTest: MonitorRestoreOptInUseCase

    private val restoreOptInRepository = mock<RestoreOptInRepository>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorRestoreOptInUseCase(
            restoreOptInRepository = restoreOptInRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(restoreOptInRepository)
    }

    @Test
    fun `test that invoke emits the values from the repository`() = runTest {
        whenever(restoreOptInRepository.monitorRestoreOptIn()).thenReturn(flowOf(false, true))

        underTest().test {
            assertThat(awaitItem()).isFalse()
            assertThat(awaitItem()).isTrue()
            awaitComplete()
        }
    }
}
