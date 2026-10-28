package mega.privacy.android.domain.usecase.proximity

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.ProximityRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class KeepScreenOffWhileNearUseCaseTest {

    private lateinit var underTest: KeepScreenOffWhileNearUseCase

    private val proximityRepository = mock<ProximityRepository>()

    @BeforeAll
    fun setUp() {
        underTest = KeepScreenOffWhileNearUseCase(proximityRepository = proximityRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(proximityRepository)
    }

    @Test
    fun `test that invoke keeps the screen off while near with the repository`() = runTest {
        underTest()

        verify(proximityRepository).keepScreenOffWhileNear()
    }
}
