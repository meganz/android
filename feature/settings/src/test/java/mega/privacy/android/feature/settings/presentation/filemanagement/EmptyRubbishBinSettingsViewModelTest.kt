package mega.privacy.android.feature.settings.presentation.filemanagement

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.account.AccountDetail
import mega.privacy.android.domain.entity.account.AccountStorageDetail
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.CleanRubbishBinUseCase
import mega.privacy.android.feature.settings.presentation.filemanagement.model.EmptyRubbishBinSettingsUiState
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.resources.R as sharedR
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EmptyRubbishBinSettingsViewModelTest {

    private lateinit var underTest: EmptyRubbishBinSettingsViewModel
    private lateinit var applicationScope: CoroutineScope

    private val monitorAccountDetailUseCase = mock<MonitorAccountDetailUseCase>()
    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()
    private val cleanRubbishBinUseCase = mock<CleanRubbishBinUseCase>()
    private val snackbarEventQueue = mock<SnackbarEventQueue>()

    @BeforeEach
    fun setUp() {
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        monitorAccountDetailUseCase.stub {
            on { invoke() } doReturn flowOf(accountDetail(usedRubbish = USED_RUBBISH))
        }
        monitorConnectivityUseCase.stub {
            on { invoke() } doReturn flowOf(true)
        }
        underTest = EmptyRubbishBinSettingsViewModel(
            monitorAccountDetailUseCase = monitorAccountDetailUseCase,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            cleanRubbishBinUseCase = cleanRubbishBinUseCase,
            snackbarEventQueue = snackbarEventQueue,
            applicationScope = applicationScope,
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
        reset(
            monitorAccountDetailUseCase,
            monitorConnectivityUseCase,
            cleanRubbishBinUseCase,
            snackbarEventQueue,
        )
    }

    @Test
    fun `test that uiState has no size and is not connected when nothing is monitored yet`() =
        runTest {
            monitorAccountDetailUseCase.stub { on { invoke() } doReturn MutableSharedFlow() }
            monitorConnectivityUseCase.stub { on { invoke() } doReturn MutableSharedFlow() }

            underTest.uiState.test {
                assertThat(awaitItem()).isEqualTo(
                    EmptyRubbishBinSettingsUiState(usedRubbishInBytes = null, isConnected = false)
                )
            }
        }

    @Test
    fun `test that uiState has the size of the Rubbish bin from the account detail`() = runTest {
        underTest.uiState.test {
            assertThat(expectMostRecentItem().usedRubbishInBytes).isEqualTo(USED_RUBBISH)
        }
    }

    @Test
    fun `test that uiState has no size when the account detail has no storage detail`() =
        runTest {
            monitorAccountDetailUseCase.stub { on { invoke() } doReturn flowOf(AccountDetail()) }

            underTest.uiState.test {
                assertThat(expectMostRecentItem().usedRubbishInBytes).isNull()
            }
        }

    @Test
    fun `test that uiState has no size when the account detail monitor fails`() = runTest {
        monitorAccountDetailUseCase.stub {
            on { invoke() } doReturn flow { throw RuntimeException() }
        }

        underTest.uiState.test {
            assertThat(expectMostRecentItem().usedRubbishInBytes).isNull()
        }
    }

    @ParameterizedTest(name = "when the connectivity is {0}")
    @ValueSource(booleans = [true, false])
    fun `test that uiState has the monitored connectivity`(isConnected: Boolean) = runTest {
        monitorConnectivityUseCase.stub { on { invoke() } doReturn flowOf(isConnected) }

        underTest.uiState.test {
            assertThat(expectMostRecentItem().isConnected).isEqualTo(isConnected)
        }
    }

    @Test
    fun `test that uiState is connected when the connectivity monitor fails`() = runTest {
        monitorConnectivityUseCase.stub {
            on { invoke() } doReturn flow { throw RuntimeException() }
        }

        underTest.uiState.test {
            assertThat(expectMostRecentItem().isConnected).isTrue()
        }
    }

    @Test
    fun `test that emptyRubbishBin calls the use case`() = runTest {
        underTest.emptyRubbishBin()

        verify(cleanRubbishBinUseCase).invoke()
    }

    @Test
    fun `test that emptyRubbishBin queues the success message when the use case succeeds`() =
        runTest {
            underTest.emptyRubbishBin()

            verify(snackbarEventQueue).queueMessage(sharedR.string.empty_rubbish_bin_success_message)
        }

    @Test
    fun `test that emptyRubbishBin queues the error message when the use case fails`() =
        runTest {
            cleanRubbishBinUseCase.stub { onBlocking { invoke() } doThrow RuntimeException() }

            underTest.emptyRubbishBin()

            verify(snackbarEventQueue).queueMessage(sharedR.string.empty_rubbish_bin_error_message)
        }

    @Test
    fun `test that uiState has a size of zero when emptyRubbishBin succeeds`() = runTest {
        underTest.uiState.test {
            assertThat(expectMostRecentItem().usedRubbishInBytes).isEqualTo(USED_RUBBISH)

            underTest.emptyRubbishBin()

            assertThat(awaitItem().usedRubbishInBytes).isEqualTo(0L)
        }
    }

    @Test
    fun `test that uiState keeps the size when emptyRubbishBin fails`() = runTest {
        cleanRubbishBinUseCase.stub { onBlocking { invoke() } doThrow RuntimeException() }

        underTest.uiState.test {
            assertThat(expectMostRecentItem().usedRubbishInBytes).isEqualTo(USED_RUBBISH)

            underTest.emptyRubbishBin()

            expectNoEvents()
        }
    }

    private fun accountDetail(usedRubbish: Long) = AccountDetail(
        storageDetail = AccountStorageDetail(
            usedCloudDrive = 0L,
            usedRubbish = usedRubbish,
            usedIncoming = 0L,
            totalStorage = 0L,
            usedStorage = 0L,
        )
    )

    companion object {
        private const val USED_RUBBISH = 1_288_490_189L
    }
}
