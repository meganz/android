package mega.privacy.android.feature.chat.settings.calls

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import mega.privacy.android.domain.entity.CallsSoundEnabledState
import mega.privacy.android.domain.usecase.call.IsSystemCallIntegrationAvailableUseCase
import mega.privacy.android.domain.usecase.call.MonitorCallSoundEnabledUseCase
import mega.privacy.android.domain.usecase.call.MonitorSystemCallIntegrationSettingUseCase
import mega.privacy.android.domain.usecase.call.SetCallsSoundEnabledStateUseCase
import mega.privacy.android.domain.usecase.call.SetSystemCallIntegrationSettingUseCase
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever


@OptIn(ExperimentalCoroutinesApi::class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CallSettingsViewModelTest {
    private lateinit var underTest: CallSettingsViewModel
    private val testDispatcher = UnconfinedTestDispatcher()

    private val monitorCallSoundEnabledUseCase = mock<MonitorCallSoundEnabledUseCase>()
    private val setCallsSoundEnabledStateUseCase = mock<SetCallsSoundEnabledStateUseCase>()
    private val isSystemCallIntegrationAvailableUseCase =
        mock<IsSystemCallIntegrationAvailableUseCase>()
    private val monitorSystemCallIntegrationSettingUseCase =
        mock<MonitorSystemCallIntegrationSettingUseCase>()
    private val setSystemCallIntegrationSettingUseCase =
        mock<SetSystemCallIntegrationSettingUseCase>()

    @BeforeAll
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }


    private fun initialiseUnderTest() {
        underTest = CallSettingsViewModel(
            monitorCallSoundEnabledUseCase = monitorCallSoundEnabledUseCase,
            setCallSoundEnabledUseCase = setCallsSoundEnabledStateUseCase,
            isSystemCallIntegrationAvailableUseCase = isSystemCallIntegrationAvailableUseCase,
            monitorSystemCallIntegrationSettingUseCase = monitorSystemCallIntegrationSettingUseCase,
            setSystemCallIntegrationSettingUseCase = setSystemCallIntegrationSettingUseCase,
        )
    }

    @BeforeEach
    fun cleanUp() {
        reset(
            monitorCallSoundEnabledUseCase,
            setCallsSoundEnabledStateUseCase,
            isSystemCallIntegrationAvailableUseCase,
            monitorSystemCallIntegrationSettingUseCase,
            setSystemCallIntegrationSettingUseCase,
        )
    }

    @AfterAll
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `test that ui state is updated on start`() = runTest {
        monitorCallSoundEnabledUseCase.stub {
            on { invoke() } doReturn flow {
                emit(CallsSoundEnabledState.Enabled)
                awaitCancellation()
            }
        }
        initialiseUnderTest()
        underTest.uiState.test {
            assertThat(awaitItem().isSoundNotificationActive).isTrue()
        }
    }

    @Test
    fun `test that set call sounds use case is called with enabled if set sound notification is called with true`() =
        runTest {
            initialiseUnderTest()
            underTest.setSoundNotification(true)

            verify(setCallsSoundEnabledStateUseCase).invoke(CallsSoundEnabledState.Enabled)
        }

    @Test
    fun `test that set call sounds use case is called with disabled if set sound notification is called with false`() =
        runTest {
            initialiseUnderTest()
            underTest.setSoundNotification(false)

            verify(setCallsSoundEnabledStateUseCase).invoke(CallsSoundEnabledState.Disabled)
        }

    @Test
    fun `test that isSystemCallIntegrationEnabled is null when the system call integration is not available`() =
        runTest {
            whenever(isSystemCallIntegrationAvailableUseCase()).thenReturn(false)
            whenever(monitorSystemCallIntegrationSettingUseCase()).thenReturn(flowOf(true))
            initialiseUnderTest()

            underTest.uiState.test {
                assertThat(awaitItem().isSystemCallIntegrationEnabled).isNull()
            }
            verify(monitorSystemCallIntegrationSettingUseCase, never()).invoke()
        }

    @Test
    fun `test that isSystemCallIntegrationEnabled is null when the availability check fails`() =
        runTest {
            whenever(isSystemCallIntegrationAvailableUseCase()).thenThrow(RuntimeException())
            initialiseUnderTest()

            underTest.uiState.test {
                assertThat(awaitItem().isSystemCallIntegrationEnabled).isNull()
            }
        }

    @Test
    fun `test that isSystemCallIntegrationEnabled reflects the setting when the system call integration is available`() =
        runTest {
            whenever(isSystemCallIntegrationAvailableUseCase()).thenReturn(true)
            whenever(monitorSystemCallIntegrationSettingUseCase()).thenReturn(flowOf(false))
            initialiseUnderTest()

            underTest.uiState.test {
                assertThat(awaitItem().isSystemCallIntegrationEnabled).isFalse()
            }
        }

    @Test
    fun `test that setSystemCallIntegration calls the set use case with the new value`() =
        runTest {
            initialiseUnderTest()
            underTest.setSystemCallIntegration(false)

            verify(setSystemCallIntegrationSettingUseCase).invoke(false)
        }
}
