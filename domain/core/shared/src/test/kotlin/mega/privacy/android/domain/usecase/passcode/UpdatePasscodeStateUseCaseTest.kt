package mega.privacy.android.domain.usecase.passcode

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.passcode.PasscodeTimeout
import mega.privacy.android.domain.repository.security.PasscodeRepository
import mega.privacy.android.domain.testutils.hotFlow
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
internal class UpdatePasscodeStateUseCaseTest {
    private lateinit var underTest: UpdatePasscodeStateUseCase

    private val passcodeRepository = mock<PasscodeRepository>()

    @BeforeEach
    internal fun setUp() {
        underTest = UpdatePasscodeStateUseCase(
            passcodeRepository = passcodeRepository,
        )
    }

    @Test
    internal fun `test that state is set to locked if passcode timeout is immediate and last paused is not null`() =
        runTest {
            Mockito.clearInvocations(passcodeRepository)

            passcodeRepository.stub {
                on { monitorPasscodeTimeOut() }.thenReturn(hotFlow(PasscodeTimeout.Immediate))
                on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(true))
                on { monitorConfigurationChangedStatus() }.thenReturn(hotFlow(false))
                on { getLastPausedTime() }.thenReturn(33L)
            }

            underTest(currentTime = 34L, isColdStart = false)

            verify(passcodeRepository).setLocked(true)
        }

    @Test
    internal fun `test that nothing is set if the passcode is not enabled`() = runTest {
        Mockito.clearInvocations(passcodeRepository)
        passcodeRepository.stub {
            on { monitorPasscodeTimeOut() }.thenReturn(hotFlow(PasscodeTimeout.Immediate))
            on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(false))
            on { monitorConfigurationChangedStatus() }.thenReturn(hotFlow(false))
        }

        underTest(currentTime = 12L, isColdStart = true)

        verify(passcodeRepository, never()).setLocked(any())
    }

    @Test
    internal fun `test that state is set to locked if timeout is longer than elapsed time`() =
        runTest {
            Mockito.clearInvocations(passcodeRepository)
            val timeout = 800L
            val lastLockedTime = 1L
            val resumedTime = lastLockedTime + timeout

            passcodeRepository.stub {
                on { monitorPasscodeTimeOut() }.thenReturn(hotFlow(PasscodeTimeout.TimeSpan(timeout)))
                on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(true))
                on { getLastPausedTime() }.thenReturn(lastLockedTime)
                on { monitorConfigurationChangedStatus() }.thenReturn(hotFlow(false))
            }

            underTest.invoke(currentTime = resumedTime, isColdStart = false)

            verify(passcodeRepository).setLocked(true)
        }

    @Test
    internal fun `test that nothing is set if timeout is shorter than elapsed time`() = runTest {
        Mockito.clearInvocations(passcodeRepository)
        val timeout = 800L
        val lastLockedTime = 1L
        val resumedTime = lastLockedTime + timeout - 1

        passcodeRepository.stub {
            on { monitorPasscodeTimeOut() }.thenReturn(hotFlow(PasscodeTimeout.TimeSpan(timeout)))
            on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(true))
            on { getLastPausedTime() }.thenReturn(lastLockedTime)
            on { monitorConfigurationChangedStatus() }.thenReturn(hotFlow(false))
        }

        underTest.invoke(currentTime = resumedTime, isColdStart = false)

        verify(passcodeRepository, never()).setLocked(any())
    }

    @Test
    internal fun `test that state is not set to locked when last paused time is null and it is not a cold start`() =
        runTest {
            Mockito.clearInvocations(passcodeRepository)
            val timeout = 800L
            val lastLockedTime = null
            val resumedTime = 1L

            passcodeRepository.stub {
                on { monitorPasscodeTimeOut() }.thenReturn(hotFlow(PasscodeTimeout.TimeSpan(timeout)))
                on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(true))
                on { getLastPausedTime() }.thenReturn(lastLockedTime)
                on { monitorConfigurationChangedStatus() }.thenReturn(hotFlow(false))
            }

            underTest.invoke(currentTime = resumedTime, isColdStart = false)

            verify(passcodeRepository, never()).setLocked(true)
        }

    @Test
    internal fun `test that lock state is not set to locked on configuration change regardless of elapsed time`() =
        runTest {
            Mockito.clearInvocations(passcodeRepository)
            val lastLockedTime = 1L
            val resumedTime = lastLockedTime + 100_000L

            passcodeRepository.stub {
                on { monitorPasscodeTimeOut() }.thenReturn(hotFlow(PasscodeTimeout.Immediate))
                on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(true))
                on { getLastPausedTime() }.thenReturn(lastLockedTime)
                on { monitorConfigurationChangedStatus() }.thenReturn(hotFlow(true))
            }

            underTest.invoke(currentTime = resumedTime, isColdStart = false)

            verify(passcodeRepository, never()).setLocked(true)
        }

    @Test
    internal fun `test that state is set to locked when timeout is immediate and the last stop was a configuration change on a cold start`() =
        runTest {
            Mockito.clearInvocations(passcodeRepository)

            passcodeRepository.stub {
                on { monitorPasscodeTimeOut() }.thenReturn(hotFlow(PasscodeTimeout.Immediate))
                on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(true))
                on { getLastPausedTime() }.thenReturn(1L)
                on { monitorConfigurationChangedStatus() }.thenReturn(hotFlow(true))
            }

            underTest.invoke(currentTime = 2L, isColdStart = true)

            verify(passcodeRepository).setLocked(true)
        }

    @Test
    internal fun `test that state is set to locked when last paused time is null on a cold start`() =
        runTest {
            Mockito.clearInvocations(passcodeRepository)

            passcodeRepository.stub {
                on { monitorPasscodeTimeOut() }.thenReturn(hotFlow(PasscodeTimeout.TimeSpan(800L)))
                on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(true))
                on { getLastPausedTime() }.thenReturn(null)
                on { monitorConfigurationChangedStatus() }.thenReturn(hotFlow(false))
            }

            underTest.invoke(currentTime = 1L, isColdStart = true)

            verify(passcodeRepository).setLocked(true)
        }

    @Test
    internal fun `test that state is not set to locked when the elapsed time is shorter than the timeout on a cold start`() =
        runTest {
            Mockito.clearInvocations(passcodeRepository)
            val timeout = 800L
            val lastLockedTime = 1L

            passcodeRepository.stub {
                on { monitorPasscodeTimeOut() }.thenReturn(hotFlow(PasscodeTimeout.TimeSpan(timeout)))
                on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(true))
                on { getLastPausedTime() }.thenReturn(lastLockedTime)
                on { monitorConfigurationChangedStatus() }.thenReturn(hotFlow(false))
            }

            underTest.invoke(currentTime = lastLockedTime + timeout - 1, isColdStart = true)

            verify(passcodeRepository, never()).setLocked(any())
        }

    @Test
    internal fun `test that invoke sets the lock state evaluated after it sets the state to locked`() =
        runTest {
            passcodeRepository.stub {
                on { monitorPasscodeTimeOut() }.thenReturn(hotFlow(PasscodeTimeout.Immediate))
                on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(true))
                on { monitorConfigurationChangedStatus() }.thenReturn(hotFlow(false))
            }

            underTest(currentTime = 12L, isColdStart = true)

            inOrder(passcodeRepository) {
                verify(passcodeRepository).setLocked(true)
                verify(passcodeRepository).setLockStateEvaluated()
            }
        }

    @Test
    internal fun `test that invoke sets the lock state evaluated when the passcode is not enabled`() =
        runTest {
            passcodeRepository.stub {
                on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(false))
            }

            underTest(currentTime = 12L, isColdStart = true)

            verify(passcodeRepository).setLockStateEvaluated()
        }

    @Test
    internal fun `test that invoke sets the lock state evaluated when the update fails`() =
        runTest {
            passcodeRepository.stub {
                on { monitorPasscodeTimeOut() }.thenReturn(hotFlow(PasscodeTimeout.Immediate))
                on { monitorIsPasscodeEnabled() }.thenReturn(hotFlow(true))
                on { monitorConfigurationChangedStatus() }.thenReturn(hotFlow(false))
                onBlocking { setLastPausedTime(null) }.thenAnswer { throw IOException() }
            }

            assertThrows<IOException> {
                underTest(currentTime = 12L, isColdStart = true)
            }

            verify(passcodeRepository).setLockStateEvaluated()
        }
}
