package mega.privacy.android.feature.settings.presentation.filemanagement

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.entity.user.UserChanges
import mega.privacy.android.domain.usecase.MonitorUserUpdates
import mega.privacy.android.domain.usecase.file.GetFileVersionsOption
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.setting.EnableFileVersionsOption
import mega.privacy.android.feature.settings.presentation.filemanagement.model.FileVersioningSettingsUiState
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
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FileVersioningSettingsViewModelTest {

    private lateinit var underTest: FileVersioningSettingsViewModel
    private lateinit var applicationScope: CoroutineScope

    private val getFileVersionsOption = mock<GetFileVersionsOption>()
    private val enableFileVersionsOption = mock<EnableFileVersionsOption>()
    private val monitorUserUpdates = mock<MonitorUserUpdates>()
    private val monitorConnectivityUseCase = mock<MonitorConnectivityUseCase>()

    @BeforeEach
    fun setUp() {
        applicationScope = CoroutineScope(UnconfinedTestDispatcher())
        stubFileVersionsDisabled(false)
        monitorUserUpdates.stub { on { invoke() } doReturn emptyFlow() }
        monitorConnectivityUseCase.stub { on { invoke() } doReturn flowOf(true) }
        underTest = FileVersioningSettingsViewModel(
            getFileVersionsOption = getFileVersionsOption,
            enableFileVersionsOption = enableFileVersionsOption,
            monitorUserUpdates = monitorUserUpdates,
            monitorConnectivityUseCase = monitorConnectivityUseCase,
            applicationScope = applicationScope,
        )
    }

    @AfterEach
    fun tearDown() {
        applicationScope.cancel()
        reset(
            getFileVersionsOption,
            enableFileVersionsOption,
            monitorUserUpdates,
            monitorConnectivityUseCase,
        )
    }

    private fun stubFileVersionsDisabled(isDisabled: Boolean) {
        getFileVersionsOption.stub {
            onBlocking { invoke(forceRefresh = true) } doReturn isDisabled
        }
    }

    @Test
    fun `test that uiState emits Loading when the connectivity is not available yet`() = runTest {
        monitorConnectivityUseCase.stub { on { invoke() } doReturn MutableSharedFlow() }

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(FileVersioningSettingsUiState.Loading)
        }
    }

    @ParameterizedTest(name = "when file versions disabled is {0}")
    @ValueSource(booleans = [true, false])
    fun `test that uiState emits Data with the inverse of the file versions option`(
        isDisabled: Boolean,
    ) = runTest {
        stubFileVersionsDisabled(isDisabled)

        underTest.uiState.test {
            assertThat(awaitData().isFileVersioningEnabled).isEqualTo(!isDisabled)
        }
    }

    @ParameterizedTest(name = "when the connectivity is {0}")
    @ValueSource(booleans = [true, false])
    fun `test that uiState emits Data with the monitored connectivity`(isConnected: Boolean) =
        runTest {
            monitorConnectivityUseCase.stub { on { invoke() } doReturn flowOf(isConnected) }

            underTest.uiState.test {
                assertThat(awaitData().isConnected).isEqualTo(isConnected)
            }
        }

    @Test
    fun `test that uiState is connected when the connectivity monitor fails`() = runTest {
        monitorConnectivityUseCase.stub {
            on { invoke() } doReturn flow { throw RuntimeException() }
        }

        underTest.uiState.test {
            assertThat(awaitData().isConnected).isTrue()
        }
    }

    @Test
    fun `test that uiState stays Loading when the file versions option fails`() = runTest {
        getFileVersionsOption.stub {
            onBlocking { invoke(forceRefresh = true) } doThrow RuntimeException()
        }

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(FileVersioningSettingsUiState.Loading)
            expectNoEvents()
        }
    }

    @Test
    fun `test that uiState gets the file versions option again when the versions setting of the user changes`() =
        runTest {
            val userUpdates = MutableSharedFlow<UserChanges>()
            monitorUserUpdates.stub { on { invoke() } doReturn userUpdates }

            underTest.uiState.test {
                assertThat(awaitData().isFileVersioningEnabled).isTrue()

                stubFileVersionsDisabled(true)
                userUpdates.emit(UserChanges.DisableVersions)

                assertThat(awaitData().isFileVersioningEnabled).isFalse()
            }
            verify(getFileVersionsOption, times(2)).invoke(forceRefresh = true)
        }

    @Test
    fun `test that uiState does not get the file versions option again when another setting of the user changes`() =
        runTest {
            val userUpdates = MutableSharedFlow<UserChanges>()
            monitorUserUpdates.stub { on { invoke() } doReturn userUpdates }

            underTest.uiState.test {
                awaitData()

                userUpdates.emit(UserChanges.Firstname)

                expectNoEvents()
            }
            verify(getFileVersionsOption).invoke(forceRefresh = true)
        }

    @ParameterizedTest(name = "with {0}")
    @ValueSource(booleans = [true, false])
    fun `test that setFileVersioningEnabled calls the use case`(enabled: Boolean) = runTest {
        underTest.setFileVersioningEnabled(enabled)

        verify(enableFileVersionsOption).invoke(enabled)
    }

    @Test
    fun `test that uiState emits the new value when setFileVersioningEnabled succeeds`() =
        runTest {
            underTest.uiState.test {
                assertThat(awaitData().isFileVersioningEnabled).isTrue()

                underTest.setFileVersioningEnabled(false)

                assertThat(awaitData().isFileVersioningEnabled).isFalse()
            }
        }

    @Test
    fun `test that uiState keeps the value when setFileVersioningEnabled fails`() = runTest {
        enableFileVersionsOption.stub { onBlocking { invoke(false) } doThrow RuntimeException() }

        underTest.uiState.test {
            assertThat(awaitData().isFileVersioningEnabled).isTrue()

            underTest.setFileVersioningEnabled(false)

            expectNoEvents()
        }
    }

    private suspend fun ReceiveTurbine<FileVersioningSettingsUiState>.awaitData(): FileVersioningSettingsUiState.Data {
        var item = awaitItem()
        while (item !is FileVersioningSettingsUiState.Data) {
            item = awaitItem()
        }
        return item
    }
}
