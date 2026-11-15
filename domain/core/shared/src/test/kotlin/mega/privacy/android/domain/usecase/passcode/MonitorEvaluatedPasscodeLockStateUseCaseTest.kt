package mega.privacy.android.domain.usecase.passcode

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.repository.security.PasscodeRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorEvaluatedPasscodeLockStateUseCaseTest {
    private lateinit var underTest: MonitorEvaluatedPasscodeLockStateUseCase

    private val passcodeRepository = mock<PasscodeRepository>()

    @BeforeEach
    fun setUp() {
        reset(passcodeRepository)
        underTest = MonitorEvaluatedPasscodeLockStateUseCase(passcodeRepository = passcodeRepository)
    }

    @ParameterizedTest(name = "locked: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke emits the evaluated lock state`(locked: Boolean) = runTest {
        passcodeRepository.stub { on { monitorEvaluatedLockState() }.thenReturn(flowOf(locked)) }

        underTest().test {
            assertThat(awaitItem()).isEqualTo(locked)
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke emits false when the evaluated lock state is null`() = runTest {
        passcodeRepository.stub { on { monitorEvaluatedLockState() }.thenReturn(flowOf(null)) }

        underTest().test {
            assertThat(awaitItem()).isFalse()
            awaitComplete()
        }
    }
}
