package mega.privacy.android.app.sslverification

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import mega.privacy.android.app.sslverification.model.SSLDialogState
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.SecureConnectionState
import mega.privacy.android.domain.usecase.apiserver.ResetConnectionUseCase
import mega.privacy.android.domain.usecase.domainmigration.GetDomainNameUseCase
import mega.privacy.android.domain.usecase.network.AcknowledgeSecureConnectionFailureUseCase
import mega.privacy.android.domain.usecase.network.MonitorSecureConnectionStateUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SSLErrorViewModelTest {
    private lateinit var underTest: SSLErrorViewModel

    private val getDomainNameUseCase = mock<GetDomainNameUseCase>()
    private val resetConnectionUseCase = mock<ResetConnectionUseCase>()
    private val monitorSecureConnectionStateUseCase = mock<MonitorSecureConnectionStateUseCase>()
    private val acknowledgeSecureConnectionFailureUseCase =
        mock<AcknowledgeSecureConnectionFailureUseCase>()

    private val secureConnectionState =
        MutableStateFlow<SecureConnectionState>(SecureConnectionState.FailedUnacknowledged)

    @BeforeEach
    fun resetMocks() {
        reset(
            getDomainNameUseCase,
            resetConnectionUseCase,
            monitorSecureConnectionStateUseCase,
            acknowledgeSecureConnectionFailureUseCase,
        )
        secureConnectionState.value = SecureConnectionState.FailedUnacknowledged
        monitorSecureConnectionStateUseCase.stub {
            on { invoke() }.thenReturn(secureConnectionState)
        }
        getDomainNameUseCase.stub {
            on { invoke() }.thenReturn("example.com")
        }
    }

    private fun initUnderTest(scope: CoroutineScope) {
        underTest = SSLErrorViewModel(
            getDomainNameUseCase = getDomainNameUseCase,
            resetConnectionUseCase = resetConnectionUseCase,
            monitorSecureConnectionStateUseCase = monitorSecureConnectionStateUseCase,
            acknowledgeSecureConnectionFailureUseCase = acknowledgeSecureConnectionFailureUseCase,
            applicationScope = scope,
        )
    }

    @Test
    fun `test that state is Ready when the failure is unacknowledged`() = runTest {
        initUnderTest(this)

        underTest.state.test {
            assertThat(awaitItem()).isEqualTo(SSLDialogState.Ready(webUrl = "https://example.com/"))
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("provideNotUnacknowledgedStates")
    fun `test that state is Hidden when the failure is not unacknowledged`(
        state: SecureConnectionState,
    ) = runTest {
        secureConnectionState.value = state
        initUnderTest(this)

        underTest.state.test {
            assertThat(awaitItem()).isEqualTo(SSLDialogState.Hidden)
        }
    }

    @Test
    fun `test that state changes to Hidden when the failure is acknowledged in another screen`() =
        runTest {
            initUnderTest(this)

            underTest.state.test {
                assertThat(awaitItem()).isInstanceOf(SSLDialogState.Ready::class.java)
                secureConnectionState.value = SecureConnectionState.FailedAcknowledged
                assertThat(awaitItem()).isEqualTo(SSLDialogState.Hidden)
            }
        }

    @Test
    fun `test that onRetry calls reset connection use case`() = runTest {
        initUnderTest(this)

        underTest.onRetry()
        advanceUntilIdle()

        verify(resetConnectionUseCase).invoke()
    }

    @Test
    fun `test that onDialogClosed acknowledges the secure connection failure`() = runTest {
        initUnderTest(this)

        underTest.onDialogClosed()
        advanceUntilIdle()

        verify(acknowledgeSecureConnectionFailureUseCase).invoke()
        verifyNoInteractions(resetConnectionUseCase)
    }

    private fun provideNotUnacknowledgedStates() = listOf(
        SecureConnectionState.Verified,
        SecureConnectionState.FailedAcknowledged,
    )
}
