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
class IgnoreIncomingCallAlertUseCaseTest {

    private lateinit var underTest: IgnoreIncomingCallAlertUseCase

    private val incomingCallAlertRepository = mock<IncomingCallAlertRepository>()

    @BeforeAll
    fun setUp() {
        underTest = IgnoreIncomingCallAlertUseCase(
            incomingCallAlertRepository = incomingCallAlertRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(incomingCallAlertRepository)
    }

    @Test
    fun `test that invoke only ignores the alert for the chat in the repository`() {
        underTest(CHAT_ID)

        verify(incomingCallAlertRepository).ignoreAlert(CHAT_ID)
        verifyNoMoreInteractions(incomingCallAlertRepository)
    }

    private companion object {
        const val CHAT_ID = 123L
    }
}
