package mega.privacy.android.domain.usecase.environment

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.environment.ProcessExitReason
import mega.privacy.android.domain.repository.EnvironmentRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetLastProcessExitReasonUseCaseTest {

    private lateinit var underTest: GetLastProcessExitReasonUseCase

    private val environmentRepository = mock<EnvironmentRepository>()

    @BeforeAll
    fun setUp() {
        underTest = GetLastProcessExitReasonUseCase(environmentRepository = environmentRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(environmentRepository)
    }

    @ParameterizedTest(name = "reason: {0}")
    @EnumSource(ProcessExitReason::class)
    fun `test that invoke returns the repository reason`(reason: ProcessExitReason) = runTest {
        whenever(environmentRepository.getLastProcessExitReason()).thenReturn(reason)

        assertThat(underTest()).isEqualTo(reason)
    }
}
