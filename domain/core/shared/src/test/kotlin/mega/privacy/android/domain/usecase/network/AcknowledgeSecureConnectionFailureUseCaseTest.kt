package mega.privacy.android.domain.usecase.network

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.NetworkRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AcknowledgeSecureConnectionFailureUseCaseTest {

    private lateinit var underTest: AcknowledgeSecureConnectionFailureUseCase

    private val networkRepository = mock<NetworkRepository>()

    @BeforeAll
    fun setUp() {
        underTest = AcknowledgeSecureConnectionFailureUseCase(
            networkRepository = networkRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(networkRepository)
    }

    @Test
    fun `test that invoke acknowledges the failure in the repository`() = runTest {
        underTest()

        verify(networkRepository).acknowledgeSecureConnectionFailure()
    }
}
