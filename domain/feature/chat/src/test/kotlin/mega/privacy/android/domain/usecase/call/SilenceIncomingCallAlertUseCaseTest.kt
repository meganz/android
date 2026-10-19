package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.repository.IncomingCallAlertRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SilenceIncomingCallAlertUseCaseTest {

    private lateinit var underTest: SilenceIncomingCallAlertUseCase

    private val incomingCallAlertRepository = mock<IncomingCallAlertRepository>()

    @BeforeAll
    fun setUp() {
        underTest = SilenceIncomingCallAlertUseCase(
            incomingCallAlertRepository = incomingCallAlertRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(incomingCallAlertRepository)
    }

    @Test
    fun `test that invoke only silences the alert in the repository`() {
        underTest()

        verify(incomingCallAlertRepository).silenceAlert()
        verifyNoMoreInteractions(incomingCallAlertRepository)
    }
}
