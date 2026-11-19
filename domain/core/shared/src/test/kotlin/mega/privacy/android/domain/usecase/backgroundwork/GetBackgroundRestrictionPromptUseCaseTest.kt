package mega.privacy.android.domain.usecase.backgroundwork

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.entity.backgroundwork.BackgroundRestriction
import mega.privacy.android.domain.entity.environment.AppStandbyBucket
import mega.privacy.android.domain.entity.environment.BackgroundExecutionState
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.BackgroundWorkRunTimingRepository
import mega.privacy.android.domain.repository.EnvironmentRepository
import mega.privacy.android.domain.usecase.camerauploads.IsCameraUploadsEnabledUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GetBackgroundRestrictionPromptUseCaseTest {

    private lateinit var underTest: GetBackgroundRestrictionPromptUseCase

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val isCameraUploadsEnabledUseCase = mock<IsCameraUploadsEnabledUseCase>()
    private val backgroundWorkRunTimingRepository = mock<BackgroundWorkRunTimingRepository>()
    private val environmentRepository = mock<EnvironmentRepository>()

    @BeforeAll
    fun setUp() {
        underTest = GetBackgroundRestrictionPromptUseCase(
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            isCameraUploadsEnabledUseCase = isCameraUploadsEnabledUseCase,
            backgroundWorkRunTimingRepository = backgroundWorkRunTimingRepository,
            environmentRepository = environmentRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            getFeatureFlagValueUseCase,
            isCameraUploadsEnabledUseCase,
            backgroundWorkRunTimingRepository,
            environmentRepository,
        )
    }

    @Test
    fun `test that invoke returns null and reads nothing else when the flag is off`() = runTest {
        stubConditions(isFlagEnabled = false)

        assertThat(underTest()).isNull()
        verifyNoInteractions(
            isCameraUploadsEnabledUseCase,
            backgroundWorkRunTimingRepository,
            environmentRepository,
        )
    }

    @Test
    fun `test that invoke returns null when camera uploads is disabled`() = runTest {
        stubConditions(isCameraUploadsEnabled = false)

        assertThat(underTest()).isNull()
    }

    @Test
    fun `test that invoke returns null when the long-late count is 2`() = runTest {
        stubConditions(longLateCount = 2)

        assertThat(underTest()).isNull()
    }

    @Test
    fun `test that invoke returns the restriction when the long-late count is 3`() = runTest {
        stubConditions(longLateCount = 3)

        assertThat(underTest()).isEqualTo(BackgroundRestriction.BatteryOptimised)
    }

    @Test
    fun `test that invoke returns null when the prompt was dismissed 29 days ago`() = runTest {
        stubConditions(dismissedAgo = 29.days)

        assertThat(underTest()).isNull()
    }

    @Test
    fun `test that invoke returns null when the prompt was dismissed exactly 30 days ago`() =
        runTest {
            stubConditions(dismissedAgo = 30.days)

            assertThat(underTest()).isNull()
        }

    @Test
    fun `test that invoke returns the restriction when the prompt was dismissed 31 days ago`() =
        runTest {
            stubConditions(dismissedAgo = 31.days)

            assertThat(underTest()).isEqualTo(BackgroundRestriction.BatteryOptimised)
        }

    @Test
    fun `test that invoke returns the restriction when the prompt was dismissed just over 30 days ago`() =
        runTest {
            stubConditions(dismissedAgo = 30.days + 1.milliseconds)

            assertThat(underTest()).isEqualTo(BackgroundRestriction.BatteryOptimised)
        }

    @Test
    fun `test that invoke returns null when the prompt was dismissed now`() = runTest {
        stubConditions(dismissedAgo = Duration.ZERO)

        assertThat(underTest()).isNull()
    }

    @ParameterizedTest(name = "dismissed {0} after now")
    @ValueSource(longs = [1L, 365L * 24 * 60 * 60 * 1000])
    fun `test that invoke returns the restriction when the dismissal time is after now`(
        millisAfterNow: Long,
    ) = runTest {
        stubConditions(dismissedAgo = (-millisAfterNow).milliseconds)

        assertThat(underTest()).isEqualTo(BackgroundRestriction.BatteryOptimised)
    }

    @Test
    fun `test that invoke returns null when the app is exempt`() = runTest {
        stubConditions(isIgnoringBatteryOptimizations = true, isBackgroundRestricted = false)

        assertThat(underTest()).isNull()
    }

    @Test
    fun `test that invoke returns background restricted when background activity is restricted`() =
        runTest {
            stubConditions(isIgnoringBatteryOptimizations = false, isBackgroundRestricted = true)

            assertThat(underTest()).isEqualTo(BackgroundRestriction.BackgroundRestricted)
        }

    @Test
    fun `test that invoke returns background restricted when restricted and ignoring battery optimisations`() =
        runTest {
            stubConditions(isIgnoringBatteryOptimizations = true, isBackgroundRestricted = true)

            assertThat(underTest()).isEqualTo(BackgroundRestriction.BackgroundRestricted)
        }

    @Test
    fun `test that invoke returns battery optimised when the app is battery optimised`() =
        runTest {
            stubConditions(isIgnoringBatteryOptimizations = false, isBackgroundRestricted = false)

            assertThat(underTest()).isEqualTo(BackgroundRestriction.BatteryOptimised)
        }

    private suspend fun stubConditions(
        isFlagEnabled: Boolean = true,
        isCameraUploadsEnabled: Boolean = true,
        longLateCount: Int = 3,
        dismissedAgo: Duration? = null,
        isIgnoringBatteryOptimizations: Boolean = false,
        isBackgroundRestricted: Boolean = false,
    ) {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.BackgroundRestrictionPrompt))
            .thenReturn(isFlagEnabled)
        whenever(isCameraUploadsEnabledUseCase()).thenReturn(isCameraUploadsEnabled)
        whenever(environmentRepository.now).thenReturn(NOW)
        whenever(backgroundWorkRunTimingRepository.getLongLateCount(NOW)).thenReturn(longLateCount)
        whenever(backgroundWorkRunTimingRepository.monitorPromptDismissedAt())
            .thenReturn(flowOf(dismissedAgo?.let { NOW - it.inWholeMilliseconds }))
        whenever(environmentRepository.getBackgroundExecutionState()).thenReturn(
            BackgroundExecutionState(
                isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                isBackgroundRestricted = isBackgroundRestricted,
                standbyBucket = AppStandbyBucket.Rare,
                isPowerSaveMode = false,
                isDeviceIdleMode = false,
            )
        )
    }
}

private const val NOW = 1_800_000_000_000L
