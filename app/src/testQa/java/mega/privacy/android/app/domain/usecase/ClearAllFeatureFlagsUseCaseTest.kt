package mega.privacy.android.app.domain.usecase

import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.domain.repository.QARepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ClearAllFeatureFlagsUseCaseTest {
    private lateinit var underTest: ClearAllFeatureFlagsUseCase

    private val qaRepository = mock<QARepository>()

    @BeforeAll
    fun setUp() {
        underTest = ClearAllFeatureFlagsUseCase(qaRepository = qaRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(qaRepository)
    }

    @Test
    fun `test that invoke clears the local values of all features in the repository`() = runTest {
        underTest()

        verify(qaRepository).clearAllFeatures()
    }
}
