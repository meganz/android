package mega.privacy.android.app.domain.usecase

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.domain.repository.QARepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorLocalFeatureFlagNamesUseCaseTest {
    private lateinit var underTest: MonitorLocalFeatureFlagNamesUseCase

    private val qaRepository = mock<QARepository>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorLocalFeatureFlagNamesUseCase(qaRepository = qaRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(qaRepository)
    }

    @Test
    fun `test that invoke emits the names of all local values when some are false`() = runTest {
        whenever(qaRepository.monitorLocalFeatureFlags())
            .thenReturn(flowOf(mapOf("enabledLocally" to true, "disabledLocally" to false)))

        underTest().test {
            assertThat(awaitItem()).containsExactly("enabledLocally", "disabledLocally")
            awaitComplete()
        }
    }
}
