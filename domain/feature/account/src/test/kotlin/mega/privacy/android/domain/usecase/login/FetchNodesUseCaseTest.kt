package mega.privacy.android.domain.usecase.login

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.Progress
import mega.privacy.android.domain.entity.login.FetchNodesUpdate
import mega.privacy.android.domain.exception.login.FetchNodesBlockedAccount
import mega.privacy.android.domain.exception.login.FetchNodesErrorAccess
import mega.privacy.android.domain.exception.login.FetchNodesUnknownStatus
import mega.privacy.android.domain.repository.security.LoginRepository
import mega.privacy.android.domain.usecase.RootNodeExistsUseCase
import mega.privacy.android.domain.usecase.setting.ResetChatSettingsUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@ExperimentalCoroutinesApi
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FetchNodesUseCaseTest {

    private lateinit var underTest: FetchNodesUseCase

    private val loginRepository = mock<LoginRepository>()
    private val resetChatSettingsUseCase = mock<ResetChatSettingsUseCase>()
    private val loginMutex = mock<Mutex>()
    private val rootNodeExistsUseCase = mock<RootNodeExistsUseCase>()

    @BeforeEach
    fun setUp() {
        rootNodeExistsUseCase.stub {
            on { invoke() }.thenReturn(false)
        }
        underTest = FetchNodesUseCase(
            loginRepository = loginRepository,
            resetChatSettingsUseCase = resetChatSettingsUseCase,
            rootNodeExistsUseCase = rootNodeExistsUseCase,
            loginMutex = loginMutex
        )
    }

    @AfterEach
    fun tearDown() {
        // Resetting the mocks after each test
        reset(
            loginRepository,
            resetChatSettingsUseCase,
            loginMutex,
            rootNodeExistsUseCase,
        )
    }

    @Test
    fun `test that fetch nodes invokes resetChatSettings if throws FetchNodesErrorAccess`() =
        runTest {
            whenever(loginRepository.fetchNodesFlow()).thenReturn(flow {
                throw FetchNodesErrorAccess(
                    mock()
                )
            })

            underTest.invoke().test {
                assertThat(awaitError()).isInstanceOf(FetchNodesErrorAccess::class.java)
            }

            verify(resetChatSettingsUseCase).invoke()
            val inOrder = inOrder(loginMutex)
            inOrder.verify(loginMutex).lock()
            inOrder.verify(loginMutex).unlock()
        }

    @Test
    fun `test that fetch nodes invokes resetChatSettings if throws FetchNodesUnknownStatus`() =
        runTest {
            val exception = RuntimeException("resetChatSettings failed")
            whenever(loginRepository.fetchNodesFlow()).thenReturn(flow {
                throw FetchNodesUnknownStatus(
                    mock()
                )
            })
            whenever(resetChatSettingsUseCase()).thenThrow(exception)

            underTest.invoke().test {
                assertThat(awaitError()).isInstanceOf(exception::class.java)
            }

            verify(resetChatSettingsUseCase).invoke()
            val inOrder = inOrder(loginMutex)
            inOrder.verify(loginMutex).lock()
            inOrder.verify(loginMutex).unlock()
        }

    @Test
    fun `test that fetch nodes never invokes resetChatSettings if throws FetchNodesBlockedAccount`() =
        runTest {
            whenever(loginRepository.fetchNodesFlow()).thenReturn(flow {
                throw FetchNodesBlockedAccount()
            })

            underTest.invoke().test {
                assertThat(awaitError()).isInstanceOf(FetchNodesBlockedAccount::class.java)
                cancelAndIgnoreRemainingEvents()
            }

            verifyNoInteractions(resetChatSettingsUseCase)
            val inOrder = inOrder(loginMutex)
            inOrder.verify(loginMutex).lock()
            inOrder.verify(loginMutex).unlock()
        }

    @Test
    fun `test that fetch nodes success without error`() = runTest {
        val expectedUpdate = FetchNodesUpdate(mock(), mock())
        whenever(loginRepository.fetchNodesFlow()).thenReturn(flowOf(expectedUpdate))

        underTest.invoke().test {
            assertThat(awaitItem()).isEqualTo(expectedUpdate)
            cancelAndIgnoreRemainingEvents()
        }

        val inOrder = inOrder(loginMutex)
        inOrder.verify(loginMutex).lock()
        inOrder.verify(loginMutex).unlock()
    }

    @Test
    fun `test that invoke emits finished progress without fetching nodes when root node already exists`() =
        runTest {
            rootNodeExistsUseCase.stub {
                on { invoke() }.thenReturn(true)
            }

            underTest.invoke().test {
                assertThat(awaitItem()).isEqualTo(FetchNodesUpdate(progress = Progress(1F)))
                awaitComplete()
            }

            verify(loginRepository, never()).fetchNodesFlow()
            val inOrder = inOrder(loginMutex, rootNodeExistsUseCase)
            inOrder.verify(loginMutex).lock()
            inOrder.verify(rootNodeExistsUseCase).invoke()
            inOrder.verify(loginMutex).unlock()
        }

    @Test
    fun `test that invoke fetches nodes when root node exists and the session is refreshed`() =
        runTest {
            val expectedUpdate = FetchNodesUpdate(mock(), mock())
            rootNodeExistsUseCase.stub {
                on { invoke() }.thenReturn(true)
            }
            whenever(loginRepository.fetchNodesFlow()).thenReturn(flowOf(expectedUpdate))

            underTest.invoke(isRefreshSession = true).test {
                assertThat(awaitItem()).isEqualTo(expectedUpdate)
                cancelAndIgnoreRemainingEvents()
            }

            verify(loginRepository).fetchNodesFlow()
        }

    @Test
    fun `test that invoke fetches nodes when root node does not exist`() = runTest {
        val expectedUpdate = FetchNodesUpdate(mock(), mock())
        whenever(loginRepository.fetchNodesFlow()).thenReturn(flowOf(expectedUpdate))

        underTest.invoke().test {
            assertThat(awaitItem()).isEqualTo(expectedUpdate)
            cancelAndIgnoreRemainingEvents()
        }

        verify(loginRepository).fetchNodesFlow()
    }

    @Test
    fun `test that invoke keeps the login mutex locked when the collector is cancelled while waiting for it`() =
        runTest {
            val heldLoginMutex = Mutex().apply { lock() }
            val useCase = createUseCase(heldLoginMutex)

            val waitingJob = launch { useCase().collect {} }
            advanceUntilIdle()
            waitingJob.cancel()
            advanceUntilIdle()

            assertThat(heldLoginMutex.isLocked).isTrue()
            verify(loginRepository, never()).fetchNodesFlow()
        }

    @Test
    fun `test that invoke does not unlock the login mutex again on close when it was unlocked at full progress`() =
        runTest {
            val realLoginMutex = Mutex()
            val finishedUpdate = FetchNodesUpdate(progress = Progress(1F))
            whenever(loginRepository.fetchNodesFlow()).thenReturn(flow {
                emit(finishedUpdate)
                awaitCancellation()
            })
            val useCase = createUseCase(realLoginMutex)

            useCase().test {
                assertThat(awaitItem()).isEqualTo(finishedUpdate)
                assertThat(realLoginMutex.isLocked).isFalse()
                realLoginMutex.lock()
                cancelAndIgnoreRemainingEvents()
            }

            assertThat(realLoginMutex.isLocked).isTrue()
        }

    @Test
    fun `test that invoke unlocks the login mutex once when nodes are fetched`() = runTest {
        whenever(loginRepository.fetchNodesFlow()).thenReturn(
            flowOf(FetchNodesUpdate(progress = Progress(1F)))
        )

        underTest.invoke().test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        verify(loginMutex, times(1)).unlock()
    }

    private fun createUseCase(mutex: Mutex) = FetchNodesUseCase(
        loginRepository = loginRepository,
        resetChatSettingsUseCase = resetChatSettingsUseCase,
        rootNodeExistsUseCase = rootNodeExistsUseCase,
        loginMutex = mutex,
    )
}
