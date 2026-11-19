package mega.privacy.android.domain.usecase.network

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.Feature
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MonitorIsAvailableOfflineUseCaseTest {

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val offlineFeature = mock<Feature>()

    private val underTest = MonitorIsAvailableOfflineUseCase(
        getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
    )

    @BeforeEach
    fun resetMocks() {
        reset(getFeatureFlagValueUseCase)
    }

    @Test
    fun `test that invoke emits true without reading the flag when available offline is true`() =
        runTest {
            underTest(availableOffline = true, offlineFeature = offlineFeature).test {
                assertThat(awaitItem()).isTrue()
                awaitComplete()
            }
            verifyNoInteractions(getFeatureFlagValueUseCase)
        }

    @Test
    fun `test that invoke emits false when there is no offline feature`() = runTest {
        underTest(availableOffline = false, offlineFeature = null).test {
            assertThat(awaitItem()).isFalse()
            awaitComplete()
        }
        verifyNoInteractions(getFeatureFlagValueUseCase)
    }

    @ParameterizedTest(name = "flag enabled: {0}")
    @ValueSource(booleans = [true, false])
    fun `test that invoke emits the flag value when the offline feature is set`(
        isFlagEnabled: Boolean,
    ) = runTest {
        whenever(getFeatureFlagValueUseCase(offlineFeature)).thenReturn(isFlagEnabled)

        underTest(availableOffline = false, offlineFeature = offlineFeature).test {
            assertThat(awaitItem()).isEqualTo(isFlagEnabled)
            awaitComplete()
        }
    }

    @Test
    fun `test that invoke emits false when reading the flag fails`() = runTest {
        whenever(getFeatureFlagValueUseCase(any())).thenThrow(RuntimeException("flag unavailable"))

        underTest(availableOffline = false, offlineFeature = offlineFeature).test {
            assertThat(awaitItem()).isFalse()
            awaitComplete()
        }
    }
}
