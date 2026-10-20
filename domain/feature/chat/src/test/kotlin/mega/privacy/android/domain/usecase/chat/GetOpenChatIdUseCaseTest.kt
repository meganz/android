package mega.privacy.android.domain.usecase.chat

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.repository.ChatRepository
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetOpenChatIdUseCaseTest {
    private lateinit var underTest: GetOpenChatIdUseCase

    private val chatRepository = mock<ChatRepository>()

    @BeforeAll
    fun setup() {
        underTest = GetOpenChatIdUseCase(chatRepository)
    }

    @BeforeEach
    fun resetMocks() {
        reset(chatRepository)
    }

    @Test
    fun `test that invoke returns the open chat ID when a chat room is open`() {
        val chatId = 123L
        whenever(chatRepository.getOpenChatId()).thenReturn(chatId)

        assertThat(underTest()).isEqualTo(chatId)
    }

    @Test
    fun `test that invoke returns null when no chat room is open`() {
        whenever(chatRepository.getOpenChatId()).thenReturn(null)

        assertThat(underTest()).isNull()
    }
}
