package mega.privacy.android.app.sslverification.banner

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.sslverification.banner.model.SecureConnectionBannerUiState
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.usecase.apiserver.ResetConnectionUseCase
import mega.privacy.android.domain.usecase.network.MonitorSecureConnectionStateUseCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

@ExtendWith(CoroutineMainDispatcherExtension::class)
class SecureConnectionBannerViewModelTest {
    private lateinit var underTest: SecureConnectionBannerViewModel

    private val monitorSecureConnectionStateUseCase = mock<MonitorSecureConnectionStateUseCase>()
    private val resetConnectionUseCase = mock<ResetConnectionUseCase>()

    private val secureConnectionState =
        MutableStateFlow<SecureConnectionState>(SecureConnectionState.Verified)

    @BeforeEach
    fun setUp() {
        secureConnectionState.value = SecureConnectionState.Verified
        monitorSecureConnectionStateUseCase.stub {
            on { invoke() } doReturn secureConnectionState
        }
        underTest = SecureConnectionBannerViewModel(
            monitorSecureConnectionStateUseCase = monitorSecureConnectionStateUseCase,
            resetConnectionUseCase = resetConnectionUseCase,
        )
    }

    @AfterEach
    fun tearDown() {
        reset(
            monitorSecureConnectionStateUseCase,
            resetConnectionUseCase,
        )
    }

    @Test
    fun `test that uiState is Hidden when the secure connection is verified`() = runTest {
        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(SecureConnectionBannerUiState.Hidden)
        }
    }

    @Test
    fun `test that uiState is Hidden when the failure is not acknowledged yet`() = runTest {
        secureConnectionState.value = SecureConnectionState.FailedUnacknowledged

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(SecureConnectionBannerUiState.Hidden)
        }
    }

    @Test
    fun `test that uiState is Visible when the failure is acknowledged`() = runTest {
        secureConnectionState.value = SecureConnectionState.FailedAcknowledged

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(SecureConnectionBannerUiState.Visible)
        }
    }

    @Test
    fun `test that uiState changes to Hidden when the secure connection is verified again`() =
        runTest {
            secureConnectionState.value = SecureConnectionState.FailedAcknowledged

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(SecureConnectionBannerUiState.Visible)
                secureConnectionState.value = SecureConnectionState.Verified
                assertThat(awaitItem()).isEqualTo(SecureConnectionBannerUiState.Hidden)
            }
        }

    @Test
    fun `test that onRetry calls resetConnectionUseCase`() = runTest {
        underTest.onRetry()
        advanceUntilIdle()

        verify(resetConnectionUseCase).invoke()
    }

    @Test
    fun `test that onRetry ignores taps when a reset is running`() = runTest {
        val resetCompletion = CompletableDeferred<Unit>()
        resetConnectionUseCase.stub {
            onBlocking { invoke() } doSuspendableAnswer { resetCompletion.await() }
        }

        underTest.onRetry()
        advanceUntilIdle()
        underTest.onRetry()
        advanceUntilIdle()

        verify(resetConnectionUseCase, times(1)).invoke()
        resetCompletion.complete(Unit)
    }

    @Test
    fun `test that onRetry calls resetConnectionUseCase again when the previous reset is complete`() =
        runTest {
            underTest.onRetry()
            advanceUntilIdle()
            underTest.onRetry()
            advanceUntilIdle()

            verify(resetConnectionUseCase, times(2)).invoke()
        }

    @Test
    fun `test that onRetry calls resetConnectionUseCase again when the previous reset failed`() =
        runTest {
            resetConnectionUseCase.stub {
                onBlocking { invoke() } doThrow RuntimeException("reset failed")
            }

            underTest.onRetry()
            advanceUntilIdle()
            underTest.onRetry()
            advanceUntilIdle()

            verify(resetConnectionUseCase, times(2)).invoke()
        }
}
