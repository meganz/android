package mega.privacy.android.domain.usecase.call

import com.google.common.truth.Truth.assertThat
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
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class IsSystemCallIntegrationAvailableUseCaseTest {
    private lateinit var underTest: IsSystemCallIntegrationAvailableUseCase

    private val getFeatureFlagValueUseCase = mock<GetFeatureFlagValueUseCase>()
    private val systemCallRepository = mock<SystemCallRepository>()

    @BeforeAll
    fun setUp() {
        underTest = IsSystemCallIntegrationAvailableUseCase(
            getFeatureFlagValueUseCase = getFeatureFlagValueUseCase,
            systemCallRepository = systemCallRepository,
        )
    }

    @BeforeEach
    fun resetMocks() {
        reset(getFeatureFlagValueUseCase, systemCallRepository)
    }

    @ParameterizedTest(name = "flag: {0}, supported: {1}, expected: {2}")
    @MethodSource("provideParameters")
    fun `test that invoke returns true only when the flag is on and the device is supported`(
        isFlagEnabled: Boolean,
        isSupported: Boolean,
        expected: Boolean,
    ) = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SystemCallIntegration))
            .thenReturn(isFlagEnabled)
        whenever(systemCallRepository.isSupported()).thenReturn(isSupported)

        assertThat(underTest()).isEqualTo(expected)
    }

    @Test
    fun `test that invoke does not check the device support when the flag is off`() = runTest {
        whenever(getFeatureFlagValueUseCase(ApiFeatures.SystemCallIntegration)).thenReturn(false)

        underTest()

        verifyNoInteractions(systemCallRepository)
    }

    private fun provideParameters(): Stream<Arguments> = Stream.of(
        Arguments.of(true, true, true),
        Arguments.of(false, true, false),
        Arguments.of(true, false, false),
        Arguments.of(false, false, false),
    )
}
