package mega.privacy.android.feature.passcode.check

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.feature.passcode.check.model.PasscodeCheckState
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.core.test.extension.asHotFlow
import mega.privacy.android.core.test.extension.withCoroutineExceptions
import mega.privacy.android.domain.usecase.passcode.MonitorEvaluatedPasscodeLockStateUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub

class PasscodeCheckViewModelTest {
    private lateinit var underTest: PasscodeCheckViewModel

    private val monitorEvaluatedPasscodeLockStateUseCase = mock<MonitorEvaluatedPasscodeLockStateUseCase>()

    @BeforeEach
    internal fun setUp() {
        initViewModel()
    }

    private fun initViewModel() {
        underTest = PasscodeCheckViewModel(
            monitorEvaluatedPasscodeLockStateUseCase = monitorEvaluatedPasscodeLockStateUseCase,
        )
    }

    @Test
    internal fun `test that initial state is loading`() = runTest {
        monitorEvaluatedPasscodeLockStateUseCase.stub {
            on { invoke() }.thenReturn(flow { awaitCancellation() })
        }

        underTest.state.test {
            assertThat(awaitItem()).isEqualTo(PasscodeCheckState.Loading)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    internal fun `test that true locked state returns locked ui state`() = runTest {
        monitorEvaluatedPasscodeLockStateUseCase.stub {
            on { invoke() }.thenReturn(true.asHotFlow())
        }
        initViewModel()
        underTest.state.filterNot { it is PasscodeCheckState.Loading }.test {
            assertThat(awaitItem()).isEqualTo(PasscodeCheckState.Locked)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    internal fun `test that false locked state returns unlocked ui state`() = runTest {
        monitorEvaluatedPasscodeLockStateUseCase.stub {
            on { invoke() }.thenReturn(false.asHotFlow())
        }
        initViewModel()
        underTest.state.filterNot { it is PasscodeCheckState.Loading }.test {
            assertThat(awaitItem()).isEqualTo(PasscodeCheckState.UnLocked)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    internal fun `test that exceptions thrown by monitor passcode use case are not propagated`() =
        withCoroutineExceptions {
            runTest {
                monitorEvaluatedPasscodeLockStateUseCase.stub {
                    on { invoke() }.thenAnswer { throw Exception("Broken use case") }
                }

                underTest.state.test {
                    assertThat(awaitItem()).isEqualTo(PasscodeCheckState.Loading)
                    assertThat(cancelAndConsumeRemainingEvents()).isEmpty()
                }
            }
        }

    companion object {
        @JvmField
        @RegisterExtension
        val extension = CoroutineMainDispatcherExtension(StandardTestDispatcher())
    }
}
