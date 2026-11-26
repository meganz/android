package mega.privacy.android.app.globalmanagement

import android.content.Context
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.usecase.login.LocalLogoutAppUseCase
import mega.privacy.android.domain.usecase.login.LocalLogoutUseCase
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ChatLogoutHandlerTest {

    private val localLogoutAppUseCase = mock<LocalLogoutAppUseCase>()
    private val localLogoutUseCase = mock<LocalLogoutUseCase>()
    private val context = mock<Context>()
    private val activityLifecycleHandler = mock<ActivityLifecycleHandler>()

    @Test
    fun `test that handleChatLogout does not throw when the local logout fails`() = runTest {
        whenever(localLogoutAppUseCase()).thenThrow(IllegalStateException("Clean-up failed"))
        whenever(localLogoutUseCase(disableChatApi = true))
            .thenThrow(IllegalStateException("Clean-up failed"))
        val underTest = ChatLogoutHandler(
            mainDispatcher = UnconfinedTestDispatcher(testScheduler),
            sharingScope = this,
            localLogoutAppUseCase = localLogoutAppUseCase,
            context = context,
            activityLifecycleHandler = activityLifecycleHandler,
            localLogoutUseCase = localLogoutUseCase,
        )

        underTest.handleChatLogout(isLoggingIn = false)
        advanceUntilIdle()

        verify(localLogoutUseCase).invoke(disableChatApi = true)
    }
}
