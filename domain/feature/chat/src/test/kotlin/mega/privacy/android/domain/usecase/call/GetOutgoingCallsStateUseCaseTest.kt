package mega.privacy.android.domain.usecase.call

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.call.OutgoingCallsState
import mega.privacy.android.domain.repository.OutgoingCallRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetOutgoingCallsStateUseCaseTest {
    private lateinit var underTest: GetOutgoingCallsStateUseCase

    private val outgoingCallRepository = mock<OutgoingCallRepository>()

    @BeforeAll
    fun setUp() {
        underTest = GetOutgoingCallsStateUseCase(
            outgoingCallRepository = outgoingCallRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(outgoingCallRepository)
    }

    @Test
    fun `test that invoke returns the current state of the repository`() = runTest {
        val expected = OutgoingCallsState(
            answeredCallIds = setOf(1L),
            ringingStoppedCallIds = setOf(2L),
        )
        whenever(outgoingCallRepository.monitorOutgoingCallsState())
            .thenReturn(MutableStateFlow(expected))

        assertThat(underTest()).isEqualTo(expected)
    }
}
