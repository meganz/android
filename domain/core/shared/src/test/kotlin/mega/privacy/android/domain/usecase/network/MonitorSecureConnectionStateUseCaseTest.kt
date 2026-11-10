package mega.privacy.android.domain.usecase.network

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.repository.NetworkRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorSecureConnectionStateUseCaseTest {

    private lateinit var underTest: MonitorSecureConnectionStateUseCase

    private val networkRepository = mock<NetworkRepository>()

    @BeforeAll
    fun setUp() {
        underTest = MonitorSecureConnectionStateUseCase(
            networkRepository = networkRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(networkRepository)
    }

    @Test
    fun `test that invoke returns the repository state`() {
        val state = MutableStateFlow<SecureConnectionState>(
            SecureConnectionState.FailedAcknowledged
        )
        whenever(networkRepository.monitorSecureConnectionState()).thenReturn(state)

        assertThat(underTest()).isSameInstanceAs(state)
    }
}
