package mega.privacy.android.domain.usecase.environment

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.repository.EnvironmentRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal class GetBackgroundExecutionStateUseCaseTest {

    private lateinit var underTest: GetBackgroundExecutionStateUseCase

    private val environmentRepository = mock<EnvironmentRepository>()

    @BeforeAll
    fun setUp() {
        underTest = GetBackgroundExecutionStateUseCase(environmentRepository = environmentRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(environmentRepository)
    }

    @Test
    fun `test that invoke returns the repository state`() = runTest {
        val expected = BackgroundExecutionState(
            isIgnoringBatteryOptimizations = false,
            isBackgroundRestricted = true,
            standbyBucket = AppStandbyBucket.Rare,
            isPowerSaveMode = true,
            isDeviceIdleMode = false,
        )
        whenever(environmentRepository.getBackgroundExecutionState()).thenReturn(expected)

        assertThat(underTest()).isEqualTo(expected)
    }
}
