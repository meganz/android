package mega.privacy.android.domain.usecase.call

import mega.privacy.android.domain.repository.IncomingCallAlertRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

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

    @Test
    fun `test that invoke throws when the repository fails`() {
        whenever(incomingCallAlertRepository.startAlert(CHAT_ID)).thenThrow(RuntimeException())

        assertThrows<RuntimeException> { underTest(CHAT_ID) }
    }

    private companion object {
        const val CHAT_ID = 123L
    }
}
