package mega.privacy.android.domain.usecase.network

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorOfflineModeEnabledUseCaseTest {

    private val monitorOfflineModeUseCase = mock<MonitorOfflineModeUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    private val underTest = MonitorOfflineModeEnabledUseCase(
        monitorOfflineModeUseCase = monitorOfflineModeUseCase,
        getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
    )

    @BeforeEach
    fun resetMocks() {
        reset(monitorOfflineModeUseCase, getFeatureFlagValueUseCase)
    }

    @ParameterizedTest(name = "offline: {0}, feature enabled: {1} -> {2}")
    @CsvSource(
        "false, false, false",
        "false, true, false",
        "true, false, false",
        "true, true, true",
    )
    fun `test that invoke emits true only when offline and the feature is enabled`(
        isOffline: Boolean,
        isFeatureEnabled: Boolean,
        expected: Boolean,
    ) = runTest {
        whenever(monitorOfflineModeUseCase()).thenReturn(flowOf(isOffline))
        whenever(getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1))
            .thenReturn(isFeatureEnabled)

        underTest().test {
            assertThat(awaitItem()).isEqualTo(expected)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `test that the connection is not monitored when the feature is disabled`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1)).thenReturn(false)

        underTest().test {
            assertThat(awaitItem()).isFalse()
            awaitComplete()
        }
        verifyNoInteractions(monitorOfflineModeUseCase)
    }

    @Test
    fun `test that the feature is treated as disabled when reading the flag fails`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1))
            .thenThrow(RuntimeException("flag unavailable"))

        underTest().test {
            assertThat(awaitItem()).isFalse()
            awaitComplete()
        }
    }

    @Test
    fun `test that a repeated connection state is emitted once`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1)).thenReturn(true)
        whenever(monitorOfflineModeUseCase()).thenReturn(flowOf(true, true, false, false, true))

        underTest().test {
            assertThat(awaitItem()).isTrue()
            assertThat(awaitItem()).isFalse()
            assertThat(awaitItem()).isTrue()
            awaitComplete()
        }
    }
}
