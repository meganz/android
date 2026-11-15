package mega.privacy.android.domain.usecase.call

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.repository.SystemCallRepository
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IsSystemCallIntegrationEnabledUseCaseTest {
    private lateinit var underTest: IsSystemCallIntegrationEnabledUseCase

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val monitorSystemCallIntegrationSettingUseCase =
        mock<MonitorSystemCallIntegrationSettingUseCase>()
    private val systemCallRepository = mock<SystemCallRepository>()

    @BeforeAll
    fun setUp() {
        underTest = IsSystemCallIntegrationEnabledUseCase(
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            monitorSystemCallIntegrationSettingUseCase = monitorSystemCallIntegrationSettingUseCase,
            systemCallRepository = systemCallRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(
            getFeatureFlagValueUseCase,
            monitorSystemCallIntegrationSettingUseCase,
            systemCallRepository,
        )
    }

    @ParameterizedTest(name = "flag: {0}, setting: {1}, supported: {2}, expected: {3}")
    @MethodSource("provideParameters")
    fun `test that invoke returns true only when the flag and the setting are on and the device is supported`(
        isFlagEnabled: Boolean,
        isSettingEnabled: Boolean,
        isSupported: Boolean,
        expected: Boolean,
    ) = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SystemCallIntegration))
            .thenReturn(isFlagEnabled)
        whenever(monitorSystemCallIntegrationSettingUseCase()).thenReturn(flowOf(isSettingEnabled))
        whenever(systemCallRepository.isSupported()).thenReturn(isSupported)

        assertThat(underTest()).isEqualTo(expected)
    }

    @Test
    fun `test that invoke does not check the device support when the flag is off`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SystemCallIntegration)).thenReturn(false)
        whenever(monitorSystemCallIntegrationSettingUseCase()).thenReturn(flowOf(true))

        underTest()

        verifyNoInteractions(systemCallRepository)
    }

    @Test
    fun `test that invoke does not check the device support when the setting is off`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SystemCallIntegration)).thenReturn(true)
        whenever(monitorSystemCallIntegrationSettingUseCase()).thenReturn(flowOf(false))

        underTest()

        verifyNoInteractions(systemCallRepository)
    }

    @Test
    fun `test that invoke checks the device support when the flag and the setting are on`() =
        runTest {
            whenever(getFeatureFlagValueUseCase(ApiFeatures.SystemCallIntegration))
                .thenReturn(true)
            whenever(monitorSystemCallIntegrationSettingUseCase()).thenReturn(flowOf(true))

            underTest()

            verify(systemCallRepository).isSupported()
        }

    private fun provideParameters(): Stream<Arguments> = Stream.of(
        Arguments.of(true, true, true, true),
        Arguments.of(false, true, true, false),
        Arguments.of(true, false, true, false),
        Arguments.of(true, true, false, false),
        Arguments.of(false, false, false, false),
    )
}
