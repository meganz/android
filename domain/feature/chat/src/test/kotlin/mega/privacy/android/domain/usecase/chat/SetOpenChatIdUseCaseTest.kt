package mega.privacy.android.domain.usecase.chat

import mega.privacy.android.domain.repository.ChatRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SetOpenChatIdUseCaseTest {
    private lateinit var underTest: SetOpenChatIdUseCase

    private val chatRepository = mock<ChatRepository>()

    @BeforeAll
    fun setup() {
        underTest = SetOpenChatIdUseCase(chatRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(chatRepository)
    }

    @Test
    fun `test that invoke sets the open chat ID in the repository when a chat ID is given`() {
        val chatId = 123L

        underTest(chatId)

        verify(chatRepository).setOpenChatId(chatId)
    }

    @Test
    fun `test that invoke clears the open chat ID in the repository when null is given`() {
        underTest(null)

        verify(chatRepository).setOpenChatId(null)
    }
}
