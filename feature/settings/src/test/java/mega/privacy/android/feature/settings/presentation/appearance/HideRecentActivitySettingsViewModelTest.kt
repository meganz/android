package mega.privacy.android.feature.settings.presentation.appearance

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.core.test.extension.CoroutineMainDispatcherExtension
import mega.privacy.android.domain.usecase.setting.MonitorHideRecentActivityUseCase
import mega.privacy.android.domain.usecase.setting.SetHideRecentActivityUseCase
import mega.privacy.android.feature.settings.presentation.appearance.model.HideRecentActivitySettingsUiState
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@ExtendWith(CoroutineMainDispatcherExtension::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class HideRecentActivitySettingsViewModelTest {
    private lateinit var underTest: HideRecentActivitySettingsViewModel

    private val monitorHideRecentActivityUseCase = mock<MonitorHideRecentActivityUseCase>()
    private val setHideRecentActivityUseCase = mock<SetHideRecentActivityUseCase>()

    @BeforeEach
    fun resetMocks() {
        reset(monitorHideRecentActivityUseCase, setHideRecentActivityUseCase)
    }

    private fun initTestClass(hideRecentActivity: Flow<Boolean> = flowOf(false)) {
        monitorHideRecentActivityUseCase.stub {
            on { invoke() }.thenReturn(hideRecentActivity)
        }
        underTest = HideRecentActivitySettingsViewModel(
            monitorHideRecentActivityUseCase = monitorHideRecentActivityUseCase,
            setHideRecentActivityUseCase = setHideRecentActivityUseCase,
        )
    }

    @Test
    fun `test that uiState emits Loading when the setting is not available yet`() = runTest {
        initTestClass(hideRecentActivity = MutableSharedFlow())

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(HideRecentActivitySettingsUiState.Loading)
        }
    }

    @ParameterizedTest(name = "when the setting is {0}")
    @ValueSource(booleans = [true, false])
    fun `test that uiState emits Data with the monitored setting`(hide: Boolean) = runTest {
        initTestClass(hideRecentActivity = flowOf(hide))

        underTest.uiState.test {
            assertThat(awaitLatestItem())
                .isEqualTo(HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = hide))
        }
    }

    @Test
    fun `test that uiState emits each change of the setting`() = runTest {
        val hideRecentActivity = MutableSharedFlow<Boolean>()
        initTestClass(hideRecentActivity = hideRecentActivity)

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(HideRecentActivitySettingsUiState.Loading)
            hideRecentActivity.emit(false)
            assertThat(awaitItem())
                .isEqualTo(HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = false))
            hideRecentActivity.emit(true)
            assertThat(awaitItem())
                .isEqualTo(HideRecentActivitySettingsUiState.Data(isRecentActivityHidden = true))
        }
    }

    @Test
    fun `test that uiState stays Loading when the monitor fails`() = runTest {
        initTestClass(hideRecentActivity = flow { throw RuntimeException() })

        underTest.uiState.test {
            assertThat(awaitItem()).isEqualTo(HideRecentActivitySettingsUiState.Loading)
            expectNoEvents()
        }
    }

    @ParameterizedTest(name = "with {0}")
    @ValueSource(booleans = [true, false])
    fun `test that setHideRecentActivity calls the use case`(hide: Boolean) = runTest {
        initTestClass()

        underTest.setHideRecentActivity(hide)

        verify(setHideRecentActivityUseCase).invoke(hide)
    }

    @Test
    fun `test that setHideRecentActivity does not throw when the use case fails`() = runTest {
        initTestClass()
        whenever(setHideRecentActivityUseCase(true)).thenThrow(RuntimeException())

        underTest.setHideRecentActivity(true)

        verify(setHideRecentActivityUseCase).invoke(true)
    }

    private suspend fun ReceiveTurbine<HideRecentActivitySettingsUiState>.awaitLatestItem(): HideRecentActivitySettingsUiState {
        var item = awaitItem()
        while (item is HideRecentActivitySettingsUiState.Loading) {
            item = awaitItem()
        }
        return item
    }
}
