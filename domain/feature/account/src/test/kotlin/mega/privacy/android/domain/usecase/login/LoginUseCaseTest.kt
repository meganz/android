package mega.privacy.android.domain.usecase.login

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.login.LoginStatus
import mega.privacy.android.domain.exception.ChatNotInitializedErrorStatus
import mega.privacy.android.domain.exception.ChatNotInitializedUnknownStatus
import mega.privacy.android.domain.exception.LoginLoggedOutFromOtherLocation
import mega.privacy.android.domain.exception.LoginRequireValidation
import mega.privacy.android.domain.repository.security.LoginRepository
import mega.privacy.android.domain.usecase.setting.ResetChatSettingsUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LoginUseCaseTest {

    private lateinit var underTest: LoginUseCase

    private val loginRepository = mock<LoginRepository>()
    private val chatLogoutUseCase = mock<ChatLogoutUseCase> {
        on { invoke(true) }.thenReturn(Unit)
    }
    private val resetChatSettingsUseCase = mock<ResetChatSettingsUseCase>()
    private val saveAccountCredentialsUseCase = mock<SaveAccountCredentialsUseCase>()
    private val chatAnonymousLogoutUseCase = mock<ChatAnonymousLogoutUseCase>()
    private val loginMutex = mock<Mutex>()

    private val email = "test@email.com"
    private val password = "testPassword"

    @BeforeEach
    fun setUp() {
        underTest = LoginUseCase(
            loginRepository = loginRepository,
            chatLogoutUseCase = chatLogoutUseCase,
            resetChatSettingsUseCase = resetChatSettingsUseCase,
            saveAccountCredentialsUseCase = saveAccountCredentialsUseCase,
            chatAnonymousLogoutUseCase = chatAnonymousLogoutUseCase,
            loginMutex = loginMutex
        )
    }

    @AfterEach
    fun tearDown() {
        // Resetting the mocks after each test
        reset(
            loginRepository,
            chatLogoutUseCase,
            resetChatSettingsUseCase,
            saveAccountCredentialsUseCase,
            chatAnonymousLogoutUseCase,
            loginMutex
        )
    }

    @Test
    fun `test that login invokes chatLogout if chat initialization fails with ErrorStatus and finish with success`() =
        runTest {
            whenever(loginRepository.initMegaChat()).thenThrow(ChatNotInitializedErrorStatus())
            whenever(loginRepository.login(email, password))
                .thenReturn(flowOf(LoginStatus.LoginSucceed))

            underTest.invoke(email, password, disableChatApi = true).test {
                assertThat(awaitItem()).isEqualTo(LoginStatus.LoginSucceed)
                cancelAndIgnoreRemainingEvents()
            }

            verify(chatAnonymousLogoutUseCase).invoke()
            verify(loginRepository).initMegaChat()
            verify(chatLogoutUseCase).invoke(disableChatApi = true)
            verify(saveAccountCredentialsUseCase).invoke()
            val inOrder = inOrder(loginMutex)
            inOrder.verify(loginMutex).lock()
            inOrder.verify(loginMutex).unlock()
        }

    @Test
    fun `test that login returns LoginCannotStart if chat initialization fails with UnknownStatus`() =
        runTest {
            whenever(loginRepository.initMegaChat()).thenThrow(ChatNotInitializedUnknownStatus())

            underTest.invoke(email, password, disableChatApi = true).test {
                assertThat(awaitItem()).isEqualTo(LoginStatus.LoginCannotStart)
                assertThat(awaitError()).isInstanceOf(ChatNotInitializedUnknownStatus::class.java)
                cancelAndIgnoreRemainingEvents()
            }

            verify(chatAnonymousLogoutUseCase).invoke()
            verify(loginRepository).initMegaChat()
            val inOrder = inOrder(loginMutex)
            inOrder.verify(loginMutex).lock()
            inOrder.verify(loginMutex).unlock()
        }

    @Test
    fun `test that login invokes chatLogout and resetChatSettings if throws RequireValidation`() =
        runTest {
            whenever(loginRepository.login(email, password))
                .thenReturn(flow { throw LoginRequireValidation() })

            underTest.invoke(email, password, disableChatApi = true).test {
                assertThat(awaitError()).isInstanceOf(LoginRequireValidation::class.java)
            }

            verify(chatAnonymousLogoutUseCase).invoke()
            verify(loginRepository).initMegaChat()
            verify(chatLogoutUseCase).invoke(disableChatApi = true)
            verify(resetChatSettingsUseCase).invoke()
            val inOrder = inOrder(loginMutex)
            inOrder.verify(loginMutex).lock()
            inOrder.verify(loginMutex).unlock()
        }

    @Test
    fun `test that login does not invoke chatLogout and resetChatSettings if throws LoggedOutFromOtherLocation`() =
        runTest {
            whenever(loginRepository.login(email, password))
                .thenReturn(flow { throw LoginLoggedOutFromOtherLocation() })

            underTest.invoke(email, password, disableChatApi = true).test {
                assertThat(awaitError()).isInstanceOf(LoginLoggedOutFromOtherLocation::class.java)
            }

            verify(chatAnonymousLogoutUseCase).invoke()
            verify(loginRepository).initMegaChat()
            verifyNoInteractions(chatLogoutUseCase)
            verifyNoInteractions(resetChatSettingsUseCase)
            val inOrder = inOrder(loginMutex)
            inOrder.verify(loginMutex).lock()
            inOrder.verify(loginMutex).unlock()
        }

    @Test
    fun `test that login success without error and invokes saveAccountCredentials`() = runTest {
        whenever(loginRepository.login(email, password))
            .thenReturn(flowOf(LoginStatus.LoginSucceed))

        underTest.invoke(email, password, disableChatApi = true).test {
            assertThat(awaitItem()).isEqualTo(LoginStatus.LoginSucceed)
            cancelAndIgnoreRemainingEvents()
        }

        verify(chatAnonymousLogoutUseCase).invoke()
        verify(loginRepository).initMegaChat()
        verify(saveAccountCredentialsUseCase).invoke()
        val inOrder = inOrder(loginMutex)
        inOrder.verify(loginMutex).lock()
        inOrder.verify(loginMutex).unlock()
    }

    @Test
    fun `test that invoke keeps the login mutex locked when the collector is cancelled while waiting for it`() =
        runTest {
            val heldLoginMutex = Mutex().apply { lock() }
            val useCase = LoginUseCase(
                loginRepository = loginRepository,
                chatLogoutUseCase = chatLogoutUseCase,
                resetChatSettingsUseCase = resetChatSettingsUseCase,
                saveAccountCredentialsUseCase = saveAccountCredentialsUseCase,
                chatAnonymousLogoutUseCase = chatAnonymousLogoutUseCase,
                loginMutex = heldLoginMutex,
            )

            val waitingJob = launch { useCase(email, password, disableChatApi = true).collect {} }
            advanceUntilIdle()
            waitingJob.cancel()
            advanceUntilIdle()

            assertThat(heldLoginMutex.isLocked).isTrue()
        }
}
