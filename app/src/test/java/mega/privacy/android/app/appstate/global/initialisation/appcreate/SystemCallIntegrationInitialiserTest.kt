package mega.privacy.android.app.appstate.global.initialisation.appcreate

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.call.HandleSystemCallActionsUseCase
import mega.privacy.android.domain.usecase.call.HoldChatCallsDuringCellularCallUseCase
import mega.privacy.android.domain.usecase.call.SyncSystemCallRegistrationUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SystemCallIntegrationInitialiserTest {

    private val handleSystemCallActionsUseCase = mock<HandleSystemCallActionsUseCase>()
    private val syncSystemCallRegistrationUseCase = mock<SyncSystemCallRegistrationUseCase>()
    private val holdChatCallsDuringCellularCallUseCase =
        mock<HoldChatCallsDuringCellularCallUseCase>()

    private lateinit var actions: MutableSharedFlow<Unit>
    private var actionFailures = 0
    private var applicationScope: TestScope? = null

    @BeforeEach
    fun resetMocks() {
        reset(
            handleSystemCallActionsUseCase,
            syncSystemCallRegistrationUseCase,
            holdChatCallsDuringCellularCallUseCase,
        )
        actions = MutableSharedFlow()
        actionFailures = 0
        handleSystemCallActionsUseCase.stub {
            onBlocking { invoke() } doSuspendableAnswer {
                if (actionFailures > 0) {
                    actionFailures--
                    throw RuntimeException("actions failed")
                }
                actions.collect {}
            }
        }
    }

    @AfterEach
    fun cancelApplicationScope() {
        applicationScope?.cancel()
        applicationScope = null
    }

    @Test
    fun `test that invoke subscribes to the system call actions before the registration starts`() =
        runTest {
            val scope = createApplicationScope()
            val underTest = createUnderTest(scope)

            underTest()

            assertThat(actions.subscriptionCount.value).isEqualTo(1)
            verifyNoInteractions(syncSystemCallRegistrationUseCase)

            scope.runCurrent()

            verify(syncSystemCallRegistrationUseCase).invoke()
        }

    @Test
    fun `test that invoke starts the registration when the actions collection fails`() =
        runTest {
            val scope = createApplicationScope()
            actionFailures = 1
            val underTest = createUnderTest(scope)

            underTest()
            scope.runCurrent()

            verify(syncSystemCallRegistrationUseCase).invoke()
        }

    @Test
    fun `test that invoke starts the actions collection again after the restart delay when it fails`() =
        runTest {
            val scope = createApplicationScope()
            actionFailures = 1
            val underTest = createUnderTest(scope)

            underTest()
            scope.runCurrent()
            assertThat(actions.subscriptionCount.value).isEqualTo(0)

            scope.advanceTimeBy(SystemCallIntegrationInitialiser.RESTART_DELAY)
            scope.runCurrent()

            assertThat(actions.subscriptionCount.value).isEqualTo(1)
        }

    @Test
    fun `test that invoke starts the registration again after the restart delay when it fails`() =
        runTest {
            val scope = createApplicationScope()
            var registrationCount = 0
            syncSystemCallRegistrationUseCase.stub {
                onBlocking { invoke() } doSuspendableAnswer {
                    registrationCount++
                    if (registrationCount == 1) throw RuntimeException("registration failed")
                }
            }
            val underTest = createUnderTest(scope)

            underTest()
            scope.runCurrent()
            verify(syncSystemCallRegistrationUseCase).invoke()

            scope.advanceTimeBy(SystemCallIntegrationInitialiser.RESTART_DELAY)
            scope.runCurrent()

            verify(syncSystemCallRegistrationUseCase, times(2)).invoke()
        }

    @Test
    fun `test that invoke starts the cellular call state collection`() = runTest {
        val scope = createApplicationScope()
        val underTest = createUnderTest(scope)

        underTest()
        scope.runCurrent()

        verify(holdChatCallsDuringCellularCallUseCase).invoke()
    }

    @Test
    fun `test that invoke starts the cellular call state collection again after the restart delay when it fails`() =
        runTest {
            val scope = createApplicationScope()
            var collectionCount = 0
            holdChatCallsDuringCellularCallUseCase.stub {
                onBlocking { invoke() } doSuspendableAnswer {
                    collectionCount++
                    if (collectionCount == 1) throw RuntimeException("collection failed")
                }
            }
            val underTest = createUnderTest(scope)

            underTest()
            scope.runCurrent()
            verify(holdChatCallsDuringCellularCallUseCase).invoke()

            scope.advanceTimeBy(SystemCallIntegrationInitialiser.RESTART_DELAY)
            scope.runCurrent()

            verify(holdChatCallsDuringCellularCallUseCase, times(2)).invoke()
        }

    private fun TestScope.createApplicationScope() =
        TestScope(StandardTestDispatcher(testScheduler)).also { applicationScope = it }

    private fun createUnderTest(scope: TestScope) = SystemCallIntegrationInitialiser(
        handleSystemCallActionsUseCase = { handleSystemCallActionsUseCase },
        syncSystemCallRegistrationUseCase = { syncSystemCallRegistrationUseCase },
        holdChatCallsDuringCellularCallUseCase = { holdChatCallsDuringCellularCallUseCase },
        applicationScope = scope,
    )
}
