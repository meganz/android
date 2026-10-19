package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.repository.IncomingCallAlertRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StartIncomingCallAlertUseCaseTest {

    private lateinit var underTest: StartIncomingCallAlertUseCase

    private val incomingCallAlertRepository = mock<IncomingCallAlertRepository>()

    @BeforeAll
    fun setUp() {
        underTest = StartIncomingCallAlertUseCase(
            incomingCallAlertRepository = incomingCallAlertRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(incomingCallAlertRepository)
    }

    @Test
    fun `test that invoke starts the alert for the chat in the repository`() {
        underTest(CHAT_ID)

        verify(incomingCallAlertRepository).startAlert(CHAT_ID)
    }

    private companion object {
        const val CHAT_ID = 123L
    }
}
