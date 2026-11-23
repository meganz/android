package mega.privacy.android.domain.usecase.logout

import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.chat.ClearAllChatPendingChangesUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ClearChatPendingChangesLogoutTaskTest {
    private lateinit var underTest: ClearChatPendingChangesLogoutTask

    private val clearAllChatPendingChangesUseCase = mock<ClearAllChatPendingChangesUseCase>()

    @BeforeEach
    fun setUp() {
        reset(clearAllChatPendingChangesUseCase)
        underTest = ClearChatPendingChangesLogoutTask(
            clearAllChatPendingChangesUseCase = clearAllChatPendingChangesUseCase,
        )
    }

    @Test
    fun `test that onLogoutSuccess clears all chat pending changes`() = runTest {
        underTest.onLogoutSuccess()

        verify(clearAllChatPendingChangesUseCase).invoke()
    }

    @Test
    fun `test that onLogoutFailed does not clear the chat pending changes`() = runTest {
        underTest.onLogoutFailed(RuntimeException())

        verifyNoInteractions(clearAllChatPendingChangesUseCase)
    }
}
