package mega.privacy.android.domain.usecase.network

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IsOfflineModeEnabledUseCaseTest {

    private val monitorOfflineModeUseCase = mock<MonitorOfflineModeUseCase>()
    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()

    private val underTest = IsOfflineModeEnabledUseCase(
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
    fun `test that invoke returns true only when offline and the feature is enabled`(
        isOffline: Boolean,
        isFeatureEnabled: Boolean,
        expected: Boolean,
    ) = runTest {
        whenever(monitorOfflineModeUseCase()).thenReturn(flowOf(isOffline))
        whenever(getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1))
            .thenReturn(isFeatureEnabled)

        assertThat(underTest()).isEqualTo(expected)
    }

    @ParameterizedTest(name = "offline: {0}")
    @CsvSource("true", "false")
    fun `test that the feature flag is read only while the app is offline`(isOffline: Boolean) =
        runTest {
            whenever(monitorOfflineModeUseCase()).thenReturn(flowOf(isOffline))
            whenever(getFeatureFlagValueUseCase(ApiFeatures.OfflineModePhase1)).thenReturn(true)

            underTest()

            if (isOffline) {
                verify(getFeatureFlagValueUseCase)(ApiFeatures.OfflineModePhase1)
            } else {
                verifyNoInteractions(getFeatureFlagValueUseCase)
            }
        }
}
