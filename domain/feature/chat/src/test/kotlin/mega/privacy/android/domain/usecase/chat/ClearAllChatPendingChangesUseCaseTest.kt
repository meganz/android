package mega.privacy.android.domain.usecase.chat

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.ChatRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ClearAllChatPendingChangesUseCaseTest {
    private lateinit var underTest: ClearAllChatPendingChangesUseCase

    private val chatRepository = mock<ChatRepository>()

    @BeforeEach
    fun setUp() {
        reset(chatRepository)
        underTest = ClearAllChatPendingChangesUseCase(chatRepository = chatRepository)
    }

    @Test
    fun `test that invoke clears all chat pending changes in the repository`() = runTest {
        underTest()

        verify(chatRepository).clearAllChatPendingChanges()
    }
}
