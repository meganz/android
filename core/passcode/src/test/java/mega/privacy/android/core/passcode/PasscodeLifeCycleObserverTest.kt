package mega.privacy.android.core.passcode

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import mega.privacy.android.domain.usecase.passcode.ClearAppPausedTimeUseCase
import mega.privacy.android.domain.usecase.passcode.SetAppPausedTimeUseCase
import mega.privacy.android.domain.usecase.passcode.UpdatePasscodeStateUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.verifyNoInteractions
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PasscodeLifeCycleObserverTest {

    private lateinit var underTest: PasscodeLifeCycleObserver

    private val setAppPausedTimeUseCase = mock<SetAppPausedTimeUseCase>()
    private val updatePasscodeStateUseCase = mock<UpdatePasscodeStateUseCase>()
    private val clearAppPausedTimeUseCase = mock<ClearAppPausedTimeUseCase>()
    private val testScope = TestScope(UnconfinedTestDispatcher())

    private val eventData = PasscodeProcessLifeCycleEventData(isConfigurationChanged = false)

    @BeforeEach
    fun setUp() {
        underTest = PasscodeLifeCycleObserver(
            setAppPausedTimeUseCase = { setAppPausedTimeUseCase },
            updatePasscodeStateUseCase = { updatePasscodeStateUseCase },
            clearAppPausedTimeUseCase = { clearAppPausedTimeUseCase },
            scope = { testScope },
        )
    }

    @Test
    fun `test that onSkippedStart clears the paused time without evaluating the lock`() {
        underTest.onSkippedStart()

        verifyBlocking(clearAppPausedTimeUseCase) { invoke() }
        verifyNoInteractions(updatePasscodeStateUseCase)
    }

    @Test
    fun `test that onStart passes isColdStart true on the first start`() {
        underTest.onStart(eventData)

        verifyBlocking(updatePasscodeStateUseCase) {
            invoke(currentTime = any(), isColdStart = eq(true))
        }
    }

    @Test
    fun `test that onStart passes isColdStart false on later starts`() {
        underTest.onStart(eventData)
        underTest.onStart(eventData)

        val isColdStart = argumentCaptor<Boolean>()
        verifyBlocking(updatePasscodeStateUseCase, times(2)) {
            invoke(currentTime = any(), isColdStart = isColdStart.capture())
        }
        assertThat(isColdStart.allValues).containsExactly(true, false).inOrder()
    }

    @Test
    fun `test that onStop does not change the cold start state`() {
        underTest.onStop(eventData)
        underTest.onStart(eventData)

        verifyBlocking(setAppPausedTimeUseCase) {
            invoke(currentTime = any(), isConfigurationChanged = eq(false))
        }
        verifyBlocking(updatePasscodeStateUseCase) {
            invoke(currentTime = any(), isColdStart = eq(true))
        }
    }

    @Test
    fun `test that onStop does not throw when the store write fails`() {
        setAppPausedTimeUseCase.stub {
            onBlocking { invoke(any(), any()) } doAnswer { throw diskFullException() }
        }

        underTest.onStop(eventData)

        assertThat(testScope.isActive).isTrue()
    }

    @Test
    fun `test that onStart does not throw when the store write fails`() {
        updatePasscodeStateUseCase.stub {
            onBlocking { invoke(any(), any()) } doAnswer { throw diskFullException() }
        }

        underTest.onStart(eventData)

        assertThat(testScope.isActive).isTrue()
    }

    private fun diskFullException() = IOException("write failed: ENOSPC (No space left on device)")
}
